import { Prisma, PublishStatus } from '@prisma/client';

/** Pure helpers for the venue module, unit tested in venue.mapper.spec.ts. */

/** avg_rating is DECIMAL(2,1) in the database; the API sends a number, or null with no visible reviews (C-04). */
export function toRating(value: Prisma.Decimal | null): number | null {
  return value === null ? null : value.toNumber();
}

export interface RatingCount {
  rating: number;
  count: number;
}

/**
 * Visible reviews per star for the venue page (change log A-14), always five rows, 5 stars first.
 * GROUP BY returns no row for a rating nobody gave, so the missing ones are filled with 0.
 */
export function toRatingCounts(groups: RatingCount[]): RatingCount[] {
  return [5, 4, 3, 2, 1].map((rating) => ({
    rating,
    count: groups.find((g) => g.rating === rating)?.count ?? 0,
  }));
}

export interface Screening {
  id: string;
  matchId: string;
  startsAt: Date;
}

/**
 * C-04 "nextScreening": the venue's next upcoming watch party.
 * When the user selected a match and the venue screens it, that party is shown instead,
 * because it is the one the user is looking for.
 * `upcoming` must already be filtered (published, not started) and sorted by startsAt.
 */
export function pickNextScreening(
  upcoming: Screening[],
  selectedMatchId?: string,
) {
  const chosen =
    (selectedMatchId && upcoming.find((p) => p.matchId === selectedMatchId)) ||
    upcoming[0];
  return chosen
    ? {
        watchPartyId: chosen.id,
        matchId: chosen.matchId,
        startsAt: chosen.startsAt,
      }
    : null;
}

/**
 * Who may open a watch party's detail page (FR-12, FR-26):
 * - published party at a published venue: everyone ("visible");
 * - withdrawn party, or its venue was withdrawn: only users who had registered, who see it
 *   marked as cancelled ("cancelled"); for everyone else it no longer exists ("hidden");
 * - draft party: nobody ("hidden").
 */
export function partyVisibility(
  partyStatus: PublishStatus,
  venueStatus: PublishStatus,
  callerIsRegistered: boolean,
): 'visible' | 'cancelled' | 'hidden' {
  if (partyStatus === PublishStatus.DRAFT) return 'hidden';
  const withdrawn =
    partyStatus === PublishStatus.WITHDRAWN ||
    venueStatus !== PublishStatus.PUBLISHED;
  if (!withdrawn) return 'visible';
  return callerIsRegistered ? 'cancelled' : 'hidden';
}
