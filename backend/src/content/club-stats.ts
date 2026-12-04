import { PlayerPosition } from '@prisma/client';

/**
 * Pure calculations for the Club tab (change log A-11): a player's season totals over all
 * competitions, the season leaders and ages. Unit tested in club-stats.spec.ts.
 * Rule of the whole app (FR-06): a number the provider did not supply stays null, so a
 * total is null when no competition has a value, and a null never counts as 0 in a ranking.
 */

/** One competition row as read from player_season_stats (rating already a number). */
export interface CompetitionNumbers {
  appearances: number | null;
  starts: number | null;
  minutes: number | null;
  goals: number | null;
  assists: number | null;
  yellowCards: number | null;
  redCards: number | null;
  rating: number | null;
}

export type SeasonTotals = CompetitionNumbers;

/** Squad order on screen: goalkeepers first, unknown positions last. */
export const POSITION_ORDER: (PlayerPosition | null)[] = [
  PlayerPosition.GOALKEEPER,
  PlayerPosition.DEFENDER,
  PlayerPosition.MIDFIELDER,
  PlayerPosition.ATTACKER,
  null,
];

/** A ranking only means something with enough matches behind it. */
export const MIN_APPEARANCES_FOR_RATING = 5;
export const LEADERS_PER_METRIC = 5;

function sum(values: (number | null)[]): number | null {
  const known = values.filter((v): v is number => v !== null);
  return known.length === 0 ? null : known.reduce((a, b) => a + b, 0);
}

/**
 * Totals over all competitions. The rating is the average of the competition ratings
 * weighted by appearances (a rating from 30 league matches weighs more than one from 2
 * cup matches), rounded to 2 decimals.
 */
export function seasonTotals(rows: CompetitionNumbers[]): SeasonTotals {
  const rated = rows.filter(
    (r) => r.rating !== null && (r.appearances ?? 0) > 0,
  );
  const weight = rated.reduce((n, r) => n + (r.appearances ?? 0), 0);
  const rating =
    weight === 0
      ? null
      : Math.round(
          (rated.reduce((n, r) => n + r.rating! * r.appearances!, 0) / weight) *
            100,
        ) / 100;
  return {
    appearances: sum(rows.map((r) => r.appearances)),
    starts: sum(rows.map((r) => r.starts)),
    minutes: sum(rows.map((r) => r.minutes)),
    goals: sum(rows.map((r) => r.goals)),
    assists: sum(rows.map((r) => r.assists)),
    yellowCards: sum(rows.map((r) => r.yellowCards)),
    redCards: sum(rows.map((r) => r.redCards)),
    rating,
  };
}

export type LeaderMetric =
  'goals' | 'assists' | 'appearances' | 'minutes' | 'rating';
export const LEADER_METRICS: LeaderMetric[] = [
  'goals',
  'assists',
  'appearances',
  'minutes',
  'rating',
];

export interface PlayerWithTotals {
  id: string;
  name: string;
  photoUrl: string | null;
  totals: SeasonTotals;
}

export interface Leader {
  playerId: string;
  name: string;
  photoUrl: string | null;
  value: number;
}

/**
 * The top players for one metric, highest first (ties: by name, so the order is stable).
 * Only real values above 0 count; for the rating only players with
 * MIN_APPEARANCES_FOR_RATING appearances or more.
 */
export function leadersBy(
  players: PlayerWithTotals[],
  metric: LeaderMetric,
  size = LEADERS_PER_METRIC,
): Leader[] {
  return players
    .filter((p) => {
      const value = p.totals[metric];
      if (value === null || value <= 0) return false;
      return (
        metric !== 'rating' ||
        (p.totals.appearances ?? 0) >= MIN_APPEARANCES_FOR_RATING
      );
    })
    .map((p) => ({
      playerId: p.id,
      name: p.name,
      photoUrl: p.photoUrl,
      value: p.totals[metric]!,
    }))
    .sort((a, b) => b.value - a.value || a.name.localeCompare(b.name))
    .slice(0, size);
}

/** Full years between the birth date and today (both at midnight UTC); null if unknown. */
export function ageOn(birthDate: Date | null, today: Date): number | null {
  if (!birthDate) return null;
  let age = today.getUTCFullYear() - birthDate.getUTCFullYear();
  const beforeBirthday =
    today.getUTCMonth() < birthDate.getUTCMonth() ||
    (today.getUTCMonth() === birthDate.getUTCMonth() &&
      today.getUTCDate() < birthDate.getUTCDate());
  if (beforeBirthday) age--;
  return age;
}
