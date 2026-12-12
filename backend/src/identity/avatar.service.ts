import { Injectable, Logger } from '@nestjs/common';
import { AppException } from '../common/errors/app.exception.js';
import { assertPhoto, UploadedPhoto } from '../common/uploads/photo.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { avatarPath } from './avatar.js';
import { toProfile, UserProfile } from './profile.service.js';

/**
 * Profile pictures (FR-16, change log D-08 / A-18), stored in PostgreSQL like the venue photos.
 * The picture and `avatar_url` always change together or not at all.
 */
@Injectable()
export class AvatarService {
  private readonly logger = new Logger(AvatarService.name);

  constructor(private readonly prisma: PrismaService) {}

  /** Adds or replaces the caller's own picture. */
  async save(
    userId: string,
    file: UploadedPhoto | undefined,
  ): Promise<UserProfile> {
    const row = { ...assertPhoto(file), createdAt: new Date() };
    // The user is updated first: an unknown user then fails as 404 before a picture is stored.
    const [user] = await this.prisma.$transaction([
      this.prisma.user.update({
        where: { id: userId },
        data: { avatarUrl: avatarPath(userId, row.createdAt) },
      }),
      this.prisma.userAvatar.upsert({
        where: { userId },
        create: { userId, ...row },
        update: row,
      }),
    ]);
    return toProfile(user);
  }

  /** Back to the first letter of the name. Removing a picture that is not there is fine (idempotent). */
  async remove(userId: string): Promise<void> {
    await this.prisma.$transaction([
      this.prisma.userAvatar.deleteMany({ where: { userId } }),
      this.prisma.user.update({
        where: { id: userId },
        data: { avatarUrl: null },
      }),
    ]);
  }

  /** FR-24: a moderator removes an offensive picture. The log keeps who did it. */
  async removeAsModerator(userId: string, moderatorId: string): Promise<void> {
    await this.remove(userId);
    this.logger.log(
      `Moderator ${moderatorId} removed the picture of user ${userId}`,
    );
  }

  async get(userId: string) {
    const avatar = await this.prisma.userAvatar.findUnique({
      where: { userId },
    });
    if (!avatar) throw AppException.notFound('Avatar');
    return avatar;
  }
}
