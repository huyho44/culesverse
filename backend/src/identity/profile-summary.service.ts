import { Injectable } from '@nestjs/common';
import { PublishStatus, ReportStatus, UserRole } from '@prisma/client';
import type { AuthUser } from '../common/auth/auth-user.js';
import { myPartyWhere, myReviewWhere } from '../common/my-activity.js';
import { PrismaService } from '../prisma/prisma.service.js';

/**
 * The numbers on the Profile tab (change log A-19). The first two equal the length of
 * GET /me/watch-parties (both periods) and GET /me/reviews.
 */
@Injectable()
export class ProfileSummaryService {
  constructor(private readonly prisma: PrismaService) {}

  async get({ id, role }: AuthUser) {
    const [
      watchPartyCount,
      reviewCount,
      quizCount,
      pendingReports,
      newsDrafts,
    ] = await Promise.all([
      this.prisma.attendance.count({ where: myPartyWhere(id) }),
      this.prisma.venueReview.count({ where: myReviewWhere(id) }),
      this.prisma.quizAttempt.count({ where: { userId: id } }),
      // Work waiting for the caller's role; null for a role that cannot do that work (NFR-06).
      role === UserRole.MODERATOR
        ? this.prisma.report.count({
            where: { status: ReportStatus.PENDING },
          })
        : null,
      role === UserRole.ADMIN
        ? this.prisma.newsItem.count({
            where: { status: PublishStatus.DRAFT },
          })
        : null,
    ]);
    return {
      watchPartyCount,
      reviewCount,
      quizCount,
      pendingReports,
      newsDrafts,
    };
  }
}
