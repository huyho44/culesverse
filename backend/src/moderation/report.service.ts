import { Injectable } from '@nestjs/common';
import { ReportStatus } from '@prisma/client';
import { CommentService } from '../community/comment.service.js';
import { AppException } from '../common/errors/app.exception.js';
import { ErrorCode } from '../common/errors/error-codes.js';
import { isUniqueViolation } from '../common/errors/prisma-errors.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { ReviewService } from '../venue/review.service.js';
import { CreateReportDto } from './dto/moderation.dto.js';

const alreadyReported = () =>
  AppException.conflict(
    ErrorCode.ALREADY_REPORTED,
    'You have already reported this content.',
  );

/** FR-23, contract C-08: a signed-in user reports a visible comment or review. */
@Injectable()
export class ReportService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly comments: CommentService,
    private readonly reviews: ReviewService,
  ) {}

  async create(reporterId: string, dto: CreateReportDto) {
    // "The target must be visible to the reporter" – asked to the module that owns it.
    const reportable =
      dto.targetType === 'COMMENT'
        ? await this.comments.isReportable(dto.targetId)
        : await this.reviews.isReportable(dto.targetId);
    if (!reportable) {
      throw AppException.notFound(
        dto.targetType === 'COMMENT' ? 'Comment' : 'Review',
      );
    }

    const target =
      dto.targetType === 'COMMENT'
        ? { commentId: dto.targetId }
        : { reviewId: dto.targetId };

    // A clear 409 for the usual case; the partial unique indexes
    // (uq_report_comment / uq_report_review) still catch two requests at the same time.
    const earlier = await this.prisma.report.findFirst({
      where: { reporterId, ...target },
      select: { id: true },
    });
    if (earlier) throw alreadyReported();

    try {
      return await this.prisma.report.create({
        data: {
          reporterId,
          ...target,
          reason: dto.reason,
          note: dto.note ?? null,
          status: ReportStatus.PENDING, // enters the moderator queue
        },
        select: { id: true, status: true, createdAt: true },
      });
    } catch (err) {
      if (isUniqueViolation(err)) throw alreadyReported();
      throw err;
    }
  }
}
