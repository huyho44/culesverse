import { Injectable } from '@nestjs/common';
import {
  ModerationAction,
  Prisma,
  ReportStatus,
  UgcStatus,
} from '@prisma/client';
import { CommentService } from '../community/comment.service.js';
import { AUTHOR_SELECT } from '../common/author.js';
import { AppException } from '../common/errors/app.exception.js';
import { ErrorCode } from '../common/errors/error-codes.js';
import { decodeCursor, toPage } from '../common/pagination/pagination.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { ReviewService } from '../venue/review.service.js';
import { DecisionDto, ReportQueueQueryDto } from './dto/moderation.dto.js';
import { reportStatusFor, targetOf, toQueueItem } from './moderation.mapper.js';

const QUEUE_SELECT = {
  id: true,
  reason: true,
  note: true,
  status: true,
  createdAt: true,
  reporter: AUTHOR_SELECT,
  comment: {
    select: {
      id: true,
      content: true,
      status: true,
      discussionId: true,
      user: AUTHOR_SELECT,
    },
  },
  review: {
    select: {
      id: true,
      content: true,
      rating: true,
      status: true,
      venueId: true,
      user: AUTHOR_SELECT,
    },
  },
  decision: {
    select: { action: true, note: true, moderatorId: true, decidedAt: true },
  },
} satisfies Prisma.ReportSelect;

type QueueCursor = { c: string; id: string };

/** FR-24, UF-08: the moderator queue and decisions. Only moderators reach this service (RolesGuard). */
@Injectable()
export class ModerationService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly comments: CommentService,
    private readonly reviews: ReviewService,
  ) {}

  /**
   * The queue. PENDING reports are oldest first (first reported, first handled);
   * resolved ones are newest first, as a history.
   */
  async queue(query: ReportQueueQueryDto) {
    const order: Prisma.SortOrder =
      query.status === ReportStatus.PENDING ? 'asc' : 'desc';
    const beyond = order === 'asc' ? 'gt' : 'lt';
    const after = query.cursor ? this.parseCursor(query.cursor) : undefined;

    const rows = await this.prisma.report.findMany({
      where: {
        status: query.status,
        ...(after && {
          OR: [
            { createdAt: { [beyond]: after.createdAt } },
            { createdAt: after.createdAt, id: { [beyond]: after.id } },
          ],
        }),
      },
      orderBy: [{ createdAt: order }, { id: order }],
      take: query.limit + 1,
      select: QUEUE_SELECT,
    });
    const page = toPage(rows, query.limit, (last) => ({
      c: last.createdAt.toISOString(),
      id: last.id,
    }));
    return { items: page.items.map(toQueueItem), nextCursor: page.nextCursor };
  }

  /**
   * Contract C-09. In ONE transaction:
   *  1. claim the report (only a PENDING report can be decided, and only once);
   *  2. resolve the other pending reports on the same target with the same decision;
   *  3. record one decision row per resolved report;
   *  4. for HIDE, ask the owning module to hide the target (a review also gets its venue
   *     rating recalculated).
   * If any step fails, nothing is saved (NFR-06: "stored state remains unchanged").
   */
  async decide(reportId: string, moderatorId: string, dto: DecisionDto) {
    return this.prisma.$transaction(async (tx) => {
      const report = await tx.report.findUnique({
        where: { id: reportId },
        select: { commentId: true, reviewId: true },
      });
      if (!report) throw AppException.notFound('Report');

      const status = reportStatusFor(dto.action);
      if (!(await this.claim(tx, reportId, status))) {
        throw AppException.conflict(
          ErrorCode.REPORT_RESOLVED,
          'This report has already been resolved.',
        );
      }

      const target = targetOf(report);
      const others = await tx.report.findMany({
        where: {
          id: { not: reportId },
          status: ReportStatus.PENDING,
          ...(target.type === 'COMMENT'
            ? { commentId: target.id }
            : { reviewId: target.id }),
        },
        select: { id: true },
      });
      const alsoResolved: string[] = [];
      for (const other of others) {
        if (await this.claim(tx, other.id, status)) alsoResolved.push(other.id);
      }

      const decidedAt = new Date();
      await tx.moderationDecision.createMany({
        data: [reportId, ...alsoResolved].map((id) => ({
          reportId: id,
          moderatorId,
          action: dto.action,
          note: dto.note ?? null,
          decidedAt,
        })),
      });

      const targetStatus =
        dto.action === ModerationAction.HIDE
          ? await this.hideTarget(tx, target)
          : await this.currentStatus(tx, target);

      return {
        reportId,
        status,
        decision: { action: dto.action, moderatorId, decidedAt },
        target: { ...target, status: targetStatus },
        alsoResolvedReportIds: alsoResolved,
      };
    });
  }

  /**
   * Conditional update: succeeds only while the report is still PENDING.
   * Two moderators deciding at the same time: the second one updates 0 rows.
   */
  private async claim(
    tx: Prisma.TransactionClient,
    id: string,
    status: ReportStatus,
  ) {
    const { count } = await tx.report.updateMany({
      where: { id, status: ReportStatus.PENDING },
      data: { status },
    });
    return count === 1;
  }

  private hideTarget(
    tx: Prisma.TransactionClient,
    target: ReturnType<typeof targetOf>,
  ) {
    return target.type === 'COMMENT'
      ? this.comments.hide(tx, target.id)
      : this.reviews.hide(tx, target.id);
  }

  /** DISMISS leaves the content as it is; the response still reports its status. */
  private async currentStatus(
    tx: Prisma.TransactionClient,
    target: ReturnType<typeof targetOf>,
  ): Promise<UgcStatus> {
    const row =
      target.type === 'COMMENT'
        ? await tx.comment.findUniqueOrThrow({
            where: { id: target.id },
            select: { status: true },
          })
        : await tx.venueReview.findUniqueOrThrow({
            where: { id: target.id },
            select: { status: true },
          });
    return row.status;
  }

  private parseCursor(cursor: string): { createdAt: Date; id: string } {
    const c = decodeCursor<QueueCursor>(cursor);
    const createdAt = new Date(String(c.c));
    if (typeof c.id !== 'string' || Number.isNaN(createdAt.getTime())) {
      throw AppException.badRequest('Invalid cursor.', [
        { field: 'cursor', issue: 'INVALID' },
      ]);
    }
    return { createdAt, id: c.id };
  }
}
