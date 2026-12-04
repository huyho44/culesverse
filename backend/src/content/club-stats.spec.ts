import {
  ageOn,
  CompetitionNumbers,
  leadersBy,
  PlayerWithTotals,
  seasonTotals,
} from './club-stats.js';

const row = (n: Partial<CompetitionNumbers>): CompetitionNumbers => ({
  appearances: null,
  starts: null,
  minutes: null,
  goals: null,
  assists: null,
  yellowCards: null,
  redCards: null,
  rating: null,
  ...n,
});

const player = (
  id: string,
  totals: Partial<CompetitionNumbers>,
): PlayerWithTotals => ({
  id,
  name: `Player ${id}`,
  photoUrl: null,
  totals: row(totals),
});

describe('seasonTotals', () => {
  it('adds the competitions and weights the rating by appearances', () => {
    const totals = seasonTotals([
      row({ appearances: 12, goals: 5, minutes: 1000, rating: 7.5 }),
      row({ appearances: 4, goals: 1, minutes: 300, rating: 6.5 }),
    ]);
    expect(totals.appearances).toBe(16);
    expect(totals.goals).toBe(6);
    expect(totals.minutes).toBe(1300);
    expect(totals.rating).toBe(7.25); // (7.5*12 + 6.5*4) / 16
  });

  it('keeps a value nobody supplied as null, never 0 (FR-06)', () => {
    const totals = seasonTotals([
      row({ appearances: 3, goals: null }),
      row({ appearances: 1, goals: null }),
    ]);
    expect(totals.goals).toBeNull();
    expect(totals.rating).toBeNull();
    expect(seasonTotals([]).appearances).toBeNull();
  });

  it('adds only the known values when one competition is missing a number', () => {
    expect(seasonTotals([row({ goals: 2 }), row({ goals: null })]).goals).toBe(
      2,
    );
  });
});

describe('leadersBy', () => {
  const squad = [
    player('a', { goals: 9, appearances: 20, rating: 7.1 }),
    player('b', { goals: 12, appearances: 18, rating: 7.6 }),
    player('c', { goals: 0, appearances: 2, rating: 9.1 }),
    player('d', { goals: null, appearances: 10, rating: 6.8 }),
  ];

  it('ranks real values above 0, highest first', () => {
    expect(leadersBy(squad, 'goals').map((l) => [l.playerId, l.value])).toEqual(
      [
        ['b', 12],
        ['a', 9],
      ],
    );
  });

  it('ignores ratings from too few matches', () => {
    expect(leadersBy(squad, 'rating').map((l) => l.playerId)).toEqual([
      'b',
      'a',
      'd',
    ]);
  });

  it('returns at most the requested number', () => {
    expect(leadersBy(squad, 'appearances', 2)).toHaveLength(2);
  });
});

describe('ageOn', () => {
  const today = new Date('2026-12-05T00:00:00Z');
  it('counts full years', () => {
    expect(ageOn(new Date('2007-07-13T00:00:00Z'), today)).toBe(19);
    expect(ageOn(new Date('2002-12-05T00:00:00Z'), today)).toBe(24); // birthday today
    expect(ageOn(new Date('2002-12-06T00:00:00Z'), today)).toBe(23); // tomorrow
    expect(ageOn(null, today)).toBeNull();
  });
});
