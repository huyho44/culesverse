import { PublishStatus } from '@prisma/client';
import { dateOnly, publishedAtFor } from './admin-helpers.js';

describe('publishedAtFor', () => {
  const now = new Date('2026-12-01T09:00:00Z');
  const earlier = new Date('2026-11-30T18:00:00Z');

  it('stamps "now" the first time an item is published', () => {
    expect(
      publishedAtFor(PublishStatus.PUBLISHED, null, undefined, now),
    ).toEqual(now);
  });

  it('keeps the original time when an item is published again', () => {
    expect(
      publishedAtFor(PublishStatus.PUBLISHED, earlier, undefined, now),
    ).toBeUndefined();
  });

  it('uses the time the administrator supplied', () => {
    expect(publishedAtFor(PublishStatus.PUBLISHED, null, earlier, now)).toEqual(
      earlier,
    );
  });

  it('changes nothing for drafts and withdrawals', () => {
    expect(
      publishedAtFor(PublishStatus.WITHDRAWN, null, undefined, now),
    ).toBeUndefined();
    expect(publishedAtFor(undefined, null, undefined, now)).toBeUndefined();
  });
});

describe('dateOnly', () => {
  it('turns "YYYY-MM-DD" into midnight UTC and keeps null/undefined', () => {
    expect(dateOnly('2026-12-02')).toEqual(new Date('2026-12-02T00:00:00Z'));
    expect(dateOnly(null)).toBeNull();
    expect(dateOnly(undefined)).toBeUndefined();
  });
});
