import {
  ModerationAction,
  ReportReason,
  ReportStatus,
  UgcStatus,
} from '@prisma/client';
import {
  QueueRow,
  reportStatusFor,
  targetOf,
  toQueueItem,
} from './moderation.mapper.js';

describe('reportStatusFor (C-09)', () => {
  it('maps HIDE to ACTIONED and DISMISS to DISMISSED', () => {
    expect(reportStatusFor(ModerationAction.HIDE)).toBe(ReportStatus.ACTIONED);
    expect(reportStatusFor(ModerationAction.DISMISS)).toBe(
      ReportStatus.DISMISSED,
    );
  });
});

describe('targetOf', () => {
  it('returns the comment or the review the report points at', () => {
    expect(targetOf({ commentId: 'c1', reviewId: null })).toEqual({
      type: 'COMMENT',
      id: 'c1',
    });
    expect(targetOf({ commentId: null, reviewId: 'r1' })).toEqual({
      type: 'REVIEW',
      id: 'r1',
    });
  });
});

describe('toQueueItem (FR-24: the queue shows the content, reason and status)', () => {
  const base: QueueRow = {
    id: 'rp1',
    reason: ReportReason.ABUSE,
    note: 'Insults another user.',
    status: ReportStatus.PENDING,
    createdAt: new Date('2026-11-29T22:20:41Z'),
    reporter: { id: 'u2', displayName: 'BlaugranaVN', avatarUrl: null },
    comment: null,
    review: null,
    decision: null,
  };

  it('shows a reported comment with its text even if it is already hidden', () => {
    const item = toQueueItem({
      ...base,
      comment: {
        id: 'c1',
        content: 'Offensive text',
        status: UgcStatus.HIDDEN,
        discussionId: 'd1',
        user: { id: 'u3', displayName: 'PenyaHanoi', avatarUrl: null },
      },
    });
    expect(item.target).toEqual({
      type: 'COMMENT',
      id: 'c1',
      status: UgcStatus.HIDDEN,
      content: 'Offensive text',
      rating: null,
      author: { id: 'u3', displayName: 'PenyaHanoi', avatarUrl: null },
      discussionId: 'd1',
      venueId: null,
    });
    expect(item.reason).toBe(ReportReason.ABUSE);
    expect(item.status).toBe(ReportStatus.PENDING);
  });

  it('shows a reported review with its rating and venue', () => {
    const item = toQueueItem({
      ...base,
      review: {
        id: 'r1',
        content: null,
        rating: 1,
        status: UgcStatus.VISIBLE,
        venueId: 'v1',
        user: { id: 'u1', displayName: 'CuleHCM', avatarUrl: null },
      },
    });
    expect(item.target.type).toBe('REVIEW');
    expect(item.target.rating).toBe(1);
    expect(item.target.venueId).toBe('v1');
  });
});
