import { Injectable } from '@nestjs/common';
import { Prisma, PublishStatus } from '@prisma/client';
import {
  fieldsOf,
  assertNotEmpty,
  missingReference,
  publishedAtFor,
} from '../common/admin/admin-helpers.js';
import { decodeAdminCursor } from '../common/admin/admin-list.js';
import { AppException } from '../common/errors/app.exception.js';
import { toPage } from '../common/pagination/pagination.js';
import { PrismaService } from '../prisma/prisma.service.js';
import {
  AdminHighlightListQueryDto,
  CreateHighlightDto,
  UpdateHighlightDto,
} from './dto/admin-highlight.dto.js';

/** FR-25: highlights are the match content an administrator manages. */
@Injectable()
export class AdminHighlightService {
  constructor(private readonly prisma: PrismaService) {}

  /**
   * GET /admin/highlights?matchId=&status=: highlights have no createdAt, so the order is
   * publishedAt DESC with never-published ones (null) first, then id.
   * Cursor: { p: ISO string | null, id }.
   */
  async list(query: AdminHighlightListQueryDto) {
    const after = query.cursor
      ? decodeAdminCursor<{ p: string | null; id: string }>(
          query.cursor,
          (c) =>
            typeof c.id === 'string' &&
            (c.p === null || !Number.isNaN(new Date(String(c.p)).getTime())),
        )
      : undefined;
    const afterWhere: Prisma.HighlightWhereInput = !after
      ? {}
      : after.p === null
        ? // still inside the unpublished group: the rest of it, then every published one
          {
            OR: [
              { publishedAt: null, id: { lt: after.id } },
              { publishedAt: { not: null } },
            ],
          }
        : {
            OR: [
              { publishedAt: { lt: new Date(after.p) } },
              { publishedAt: new Date(after.p), id: { lt: after.id } },
            ],
          };

    const rows = await this.prisma.highlight.findMany({
      where: { status: query.status, matchId: query.matchId, ...afterWhere },
      orderBy: [
        { publishedAt: { sort: 'desc', nulls: 'first' } },
        { id: 'desc' },
      ],
      take: query.limit + 1,
      include: {
        match: {
          select: {
            id: true,
            kickoffAt: true,
            homeTeam: { select: { name: true } },
            awayTeam: { select: { name: true } },
          },
        },
      },
    });
    return toPage(rows, query.limit, (last) => ({
      p: last.publishedAt ? last.publishedAt.toISOString() : null,
      id: last.id,
    }));
  }

  async create(adminId: string, dto: CreateHighlightDto) {
    await this.ensureMatch(dto.matchId);
    return this.prisma.highlight.create({
      data: {
        ...fieldsOf(dto),
        status: PublishStatus.DRAFT,
        createdById: adminId,
      },
    });
  }

  async update(id: string, dto: UpdateHighlightDto) {
    assertNotEmpty(dto);
    const current = await this.prisma.highlight.findUnique({
      where: { id },
      select: { publishedAt: true },
    });
    if (!current) throw AppException.notFound('Highlight');
    if (dto.matchId) await this.ensureMatch(dto.matchId);

    return this.prisma.highlight.update({
      where: { id },
      data: {
        ...fieldsOf(dto),
        // the first time it is published, publishedAt is set (used to order highlights)
        publishedAt: publishedAtFor(dto.status, current.publishedAt, undefined),
      },
    });
  }

  /** 400 with field "matchId", not a foreign-key error (FR-25 "rejected with a validation message"). */
  private async ensureMatch(matchId: string) {
    const count = await this.prisma.match.count({ where: { id: matchId } });
    if (count === 0) throw missingReference('matchId', 'match');
  }
}
