import { Prisma, PublishStatus } from '@prisma/client';
import {
  partyVisibility,
  pickNextScreening,
  toRating,
  toRatingCounts,
} from './venue.mapper.js';

describe('toRating (C-04)', () => {
  it('converts the stored decimal to a number', () => {
    expect(toRating(new Prisma.Decimal('4.5'))).toBe(4.5);
  });

  it('stays null when the venue has no visible reviews (never 0)', () => {
    expect(toRating(null)).toBeNull();
  });
});

describe('toRatingCounts (FR-14, A-14)', () => {
  it('lists 5 to 1 stars and fills ratings nobody gave with 0', () => {
    expect(
      toRatingCounts([
        { rating: 1, count: 1 },
        { rating: 4, count: 3 },
      ]),
    ).toEqual([
      { rating: 5, count: 0 },
      { rating: 4, count: 3 },
      { rating: 3, count: 0 },
      { rating: 2, count: 0 },
      { rating: 1, count: 1 },
    ]);
  });

  it('is all zeros for a venue without visible reviews', () => {
    expect(toRatingCounts([]).every((r) => r.count === 0)).toBe(true);
  });
});

describe('pickNextScreening (FR-10, C-04)', () => {
  const soon = {
    id: 'p1',
    matchId: 'm1',
    startsAt: new Date('2026-12-04T19:30:00Z'),
  };
  const later = {
    id: 'p2',
    matchId: 'm2',
    startsAt: new Date('2026-12-07T19:30:00Z'),
  };

  it('returns the soonest upcoming party when no match is selected', () => {
    expect(pickNextScreening([soon, later])).toEqual({
      watchPartyId: 'p1',
      matchId: 'm1',
      startsAt: soon.startsAt,
    });
  });

  it('returns the party for the selected match when the venue screens it', () => {
    expect(pickNextScreening([soon, later], 'm2')?.watchPartyId).toBe('p2');
  });

  it('falls back to the soonest party when the selected match is not screened here', () => {
    expect(pickNextScreening([soon, later], 'other')?.watchPartyId).toBe('p1');
  });

  it('is null when nothing is scheduled', () => {
    expect(pickNextScreening([], 'm1')).toBeNull();
  });
});

describe('partyVisibility (FR-12, FR-26)', () => {
  const { PUBLISHED, DRAFT, WITHDRAWN } = PublishStatus;

  it('shows a published party at a published venue to everyone', () => {
    expect(partyVisibility(PUBLISHED, PUBLISHED, false)).toBe('visible');
    expect(partyVisibility(PUBLISHED, PUBLISHED, true)).toBe('visible');
  });

  it('never shows a draft party', () => {
    expect(partyVisibility(DRAFT, PUBLISHED, true)).toBe('hidden');
  });

  it('shows a withdrawn party as cancelled only to users who had registered', () => {
    expect(partyVisibility(WITHDRAWN, PUBLISHED, true)).toBe('cancelled');
    expect(partyVisibility(WITHDRAWN, PUBLISHED, false)).toBe('hidden');
  });

  it('treats a party at a withdrawn venue like a withdrawn party', () => {
    expect(partyVisibility(PUBLISHED, WITHDRAWN, true)).toBe('cancelled');
    expect(partyVisibility(PUBLISHED, WITHDRAWN, false)).toBe('hidden');
  });
});
