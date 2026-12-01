import {
  ModerationAction,
  ReportReason,
  ReportStatus,
  UgcStatus,
} from '@prisma/client';
import type { ReportTargetType } from './dto/moderation.dto.js';

/** Pure helpers for moderation, unit tested in moderation.mapper.spec.ts. */

/** C-09: HIDE resolves a report as ACTIONED, DISMISS as DISMISSED. */
export function reportStatusFor(action: ModerationAction): ReportStatus {
  return action === ModerationAction.HIDE
    ? ReportStatus.ACTIONED
    : ReportStatus.DISMISSED;
}

/** A report targets exactly one comment or review (CHECK reports_one_target). */
export function targetOf(report: {
  commentId: string | null;
  reviewId: string | null;
}): { type: ReportTargetType; id: string } {
  if (report.commentId) return { type: 'COMMENT', id: report.commentId };
  if (report.reviewId) return { type: 'REVIEW', id: report.reviewId };
  throw new Error('Report without a target'); // impossible while the CHECK constraint holds
}

export interface Author {
  id: string;
  displayName: string;
}

export interface QueueRow {
  id: string;
  reason: ReportReason;
  note: string | null;
  status: ReportStatus;
  createdAt: Date;
  reporter: Author;
  comment: {
    id: string;
    content: string;
    status: UgcStatus;
    discussionId: string;
    user: Author;
  } | null;
  review: {
    id: string;
    content: string | null;
    rating: number;
    status: UgcStatus;
    venueId: string;
    user: Author;
  } | null;
  decision: {
    action: ModerationAction;
    note: string | null;
    moderatorId: string;
    decidedAt: Date;
  } | null;
}

/**
 * FR-24: "The report queue shows the reported comment or review, reason, and status."
 * Unlike the public API, moderators see the text even when it is already hidden or deleted,
 * because they have to judge it.
 */
export function toQueueItem(r: QueueRow) {
  const target = r.comment
    ? {
        type: 'COMMENT' as const,
        id: r.comment.id,
        status: r.comment.status,
        content: r.comment.content,
        rating: null,
        author: r.comment.user,
        discussionId: r.comment.discussionId,
        venueId: null,
      }
    : {
        type: 'REVIEW' as const,
        id: r.review!.id,
        status: r.review!.status,
        content: r.review!.content,
        rating: r.review!.rating,
        author: r.review!.user,
        discussionId: null,
        venueId: r.review!.venueId,
      };
  return {
    id: r.id,
    reason: r.reason,
    note: r.note,
    status: r.status,
    createdAt: r.createdAt,
    reporter: r.reporter,
    target,
    decision: r.decision,
  };
}
