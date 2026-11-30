import { Injectable } from '@nestjs/common';
import { User } from '@prisma/client';
import { AppException } from '../common/errors/app.exception.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { UpdateProfileDto } from './dto/update-profile.dto.js';

/** What the API returns about the signed-in user. Never includes passwordHash. */
export interface UserProfile {
  id: string;
  email: string;
  displayName: string;
  avatarUrl: string | null;
  city: string | null;
  role: User['role'];
  createdAt: Date;
}

export function toProfile(user: User): UserProfile {
  return {
    id: user.id,
    email: user.email,
    displayName: user.displayName,
    avatarUrl: user.avatarUrl,
    city: user.city,
    role: user.role,
    createdAt: user.createdAt,
  };
}

/** FR-16: a user can view and change only their own profile (NFR-06). */
@Injectable()
export class ProfileService {
  constructor(private readonly prisma: PrismaService) {}

  async get(userId: string): Promise<UserProfile> {
    const user = await this.prisma.user.findUnique({ where: { id: userId } });
    if (!user) throw AppException.notFound('User');
    return toProfile(user);
  }

  async update(userId: string, dto: UpdateProfileDto): Promise<UserProfile> {
    // The id comes from the verified token, never from the request body.
    const user = await this.prisma.user.update({ where: { id: userId }, data: dto });
    return toProfile(user);
  }
}
