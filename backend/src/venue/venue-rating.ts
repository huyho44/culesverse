import { Prisma, UgcStatus } from '@prisma/client';

/**
 * avg_rating is DECIMAL(2,1): one decimal place, rounded half up (4.25 -> 4.3).
 * Decimal instead of Math.round(x * 10): in floating point 4.35 * 10 is 43.4999...,
 * which would round down to 4.3.
 * null when there is no visible review, never 0 (C-04).
 */
export function roundRating(average: number | null): number | null {
  return average === null
    ? null
    : new Prisma.Decimal(average)
        .toDecimalPlaces(1, Prisma.Decimal.ROUND_HALF_UP)
        .toNumber();
}

/**
 * Locks the venue row until the transaction ends (SELECT ... FOR UPDATE).
 * Two reviews written at the same time for the same venue then run one after the other,
 * so each recalculation sees the other's review and the counters stay correct.
 */
export async function lockVenue(tx: Prisma.TransactionClient, venueId: string) {
  await tx.$queryRaw`SELECT id FROM venues WHERE id = ${venueId}::uuid FOR UPDATE`;
}

/**
 * Recalculates avg_rating and review_count from VISIBLE reviews only (Section 5.1.3).
 * Call it inside the transaction that changed a review, after lockVenue().
 * Reused by moderation (Phase 6) when a review is hidden.
 */
export async function recalculateVenueRating(
  tx: Prisma.TransactionClient,
  venueId: string,
) {
  const stats = await tx.venueReview.aggregate({
    where: { venueId, status: UgcStatus.VISIBLE },
    _avg: { rating: true },
    _count: { _all: true },
  });
  return tx.venue.update({
    where: { id: venueId },
    data: {
      avgRating: roundRating(stats._avg.rating),
      reviewCount: stats._count._all,
    },
    select: { avgRating: true, reviewCount: true },
  });
}
