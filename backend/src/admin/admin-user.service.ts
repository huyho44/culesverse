import { HttpStatus, Injectable } from '@nestjs/common';
import { Prisma, UserStatus } from '@prisma/client';
import { assertNotEmpty } from '../common/admin/admin-helpers.js';
import { afterCreatedAt, createdAtCursor } from '../common/admin/admin-list.js';
import { AppException } from '../common/errors/app.exception.js';
import { ErrorCode } from '../common/errors/error-codes.js';
import { toPage } from '../common/pagination/pagination.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { AdminUserListQueryDto, UpdateUserDto } from './dto/admin-user.dto.js';

/** What an administrator sees of an account: never the password hash. */
const USER_SELECT = {
  id: true,
  email: true,
  displayName: true,
  avatarUrl: true,
  role: true,
  status: true,
  createdAt: true,
} satisfies Prisma.UserSelect;

/**
 * User accounts (Table 2.1.1: "System Administrators ... manage user accounts"). Administrators
 * only. Nothing is deleted: a suspended account keeps its content and can be reactivated.
 */
@Injectable()
export class AdminUserService {
  constructor(private readonly prisma: PrismaService) {}

  /** GET /admin/users: newest accounts first, filtered by text, role and status. */
  async list(query: AdminUserListQueryDto) {
    const text: Prisma.UserWhereInput = query.q
      ? {
          OR: [
            { displayName: { contains: query.q, mode: 'insensitive' } },
            { email: { contains: query.q, mode: 'insensitive' } },
          ],
        }
      : {};
    const rows = await this.prisma.user.findMany({
      where: {
        AND: [
          text,
          { role: query.role, status: query.status },
          afterCreatedAt(query.cursor),
        ],
      },
      orderBy: [{ createdAt: 'desc' }, { id: 'desc' }],
      take: query.limit + 1,
      select: USER_SELECT,
    });
    return toPage(rows, query.limit, createdAtCursor);
  }

  /**
   * PATCH /admin/users/:id: change the role or suspend. An administrator cannot change their own
   * account, so the application always keeps at least one active administrator. Suspending revokes
   * every refresh token; JwtAuthGuard refuses the access tokens still in circulation.
   */
  async update(actorId: string, id: string, dto: UpdateUserDto) {
    assertNotEmpty(dto);
    if (id === actorId) {
      throw new AppException(
        HttpStatus.CONFLICT,
        ErrorCode.CONFLICT,
        'You cannot change your own role or status.',
      );
    }
    return this.prisma.$transaction(async (tx) => {
      if ((await tx.user.count({ where: { id } })) === 0) {
        throw AppException.notFound('User');
      }
      const user = await tx.user.update({
        where: { id },
        data: { role: dto.role, status: dto.status },
        select: USER_SELECT,
      });
      if (dto.status === UserStatus.SUSPENDED) {
        await tx.refreshToken.updateMany({
          where: { userId: id, revokedAt: null },
          data: { revokedAt: new Date() },
        });
      }
      return user;
    });
  }
}
