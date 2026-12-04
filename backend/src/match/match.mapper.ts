import { EventType, MatchStatus, Prisma } from '@prisma/client';

/**
 * Pure functions that turn database rows into API responses.
 * No database access here, so they are easy to unit test (match.mapper.spec.ts).
 */

const TEAM_SELECT = {
  id: true,
  name: true,
  crestUrl: true,
} satisfies Prisma.TeamSelect;

/** Columns needed for one entry of the fixtures list (contract C-02). */
export const MATCH_SUMMARY_SELECT = {
  id: true,
  kickoffAt: true,
  status: true,
  homeScore: true,
  awayScore: true,
  lastSyncedAt: true,
  phase: true,
  elapsed: true,
  elapsedExtra: true,
  homePenalties: true,
  awayPenalties: true,
  competition: { select: { id: true, name: true, logoUrl: true } },
  homeTeam: { select: TEAM_SELECT },
  awayTeam: { select: TEAM_SELECT },
} satisfies Prisma.MatchSelect;

export type MatchSummaryRow = Prisma.MatchGetPayload<{
  select: typeof MATCH_SUMMARY_SELECT;
}>;

/**
 * FR-05: a score that has not been supplied is null, never 0–0.
 * Both values are needed; half a score is treated as not supplied.
 */
export function toScore(home: number | null, away: number | null) {
  return home === null || away === null ? null : { home, away };
}

/**
 * The live clock of the match card (change log D-05): "67'" or "45+2'". Only while the match
 * is LIVE and the provider supplied a minute; otherwise null (a finished match shows "FT").
 */
export function toLiveMinute(
  status: MatchStatus,
  elapsed: number | null,
  extra: number | null,
) {
  return status === MatchStatus.LIVE && elapsed !== null
    ? { elapsed, extra }
    : null;
}

export function toMatchSummary(m: MatchSummaryRow) {
  return {
    id: m.id,
    competition: m.competition,
    homeTeam: m.homeTeam,
    awayTeam: m.awayTeam,
    kickoffAt: m.kickoffAt,
    status: m.status,
    score: toScore(m.homeScore, m.awayScore),
    // D-05: finer state (HALF_TIME, FULL_TIME, AFTER_PENALTIES...), null before kick-off
    phase: m.phase,
    liveMinute: toLiveMinute(m.status, m.elapsed, m.elapsedExtra),
    penalties: toScore(m.homePenalties, m.awayPenalties),
    lastSyncedAt: m.lastSyncedAt,
  };
}

const GOAL_TYPES: ReadonlySet<EventType> = new Set([
  EventType.GOAL,
  EventType.PENALTY_GOAL,
  EventType.OWN_GOAL,
]);

export interface GoalEventRow {
  teamId: string;
  minute: number;
  extraMinute: number | null;
  type: EventType;
  playerName: string | null;
}

export interface GoalLine {
  playerName: string | null;
  minute: number;
  extraMinute: number | null;
  type: EventType;
}

/**
 * The scorers under each team in the match header ("Lamine Yamal 23'"), change log D-05.
 * An own goal is listed under the team it counts for. Providers file it either under that
 * team or under the scorer's own team, so the reading that agrees with the score is used;
 * when neither or both agree (e.g. a goal later cancelled by VAR), the event's team is kept.
 */
export function goalsBySide(
  events: GoalEventRow[],
  homeTeamId: string,
  score: { home: number; away: number } | null,
) {
  const goals = events
    .filter((e) => GOAL_TYPES.has(e.type))
    .sort(
      (a, b) =>
        a.minute - b.minute || (a.extraMinute ?? 0) - (b.extraMinute ?? 0),
    );
  const place = (ownGoalCountsForFiledTeam: boolean) => {
    const sides = { home: [] as GoalLine[], away: [] as GoalLine[] };
    for (const g of goals) {
      const filedHome = g.teamId === homeTeamId;
      const countsHome =
        g.type === EventType.OWN_GOAL && !ownGoalCountsForFiledTeam
          ? !filedHome
          : filedHome;
      sides[countsHome ? 'home' : 'away'].push({
        playerName: g.playerName,
        minute: g.minute,
        extraMinute: g.extraMinute,
        type: g.type,
      });
    }
    return sides;
  };
  const matches = (s: ReturnType<typeof place>) =>
    score !== null &&
    s.home.length === score.home &&
    s.away.length === score.away;
  const asFiled = place(true);
  if (matches(asFiled)) return asFiled;
  const flipped = place(false);
  return matches(flipped) ? flipped : asFiled;
}

export interface MeetingRow {
  homeTeamId: string;
  homeScore: number;
  awayScore: number;
}

/**
 * H2H tab summary (change log D-05), seen from the match being viewed: how many of the
 * earlier meetings its home team won, how many were drawn, how many its away team won,
 * wherever they were played. A shoot-out does not change the result: it counts as a draw.
 */
export function summarizeMeetings(rows: MeetingRow[], homeTeamId: string) {
  let homeWins = 0;
  let draws = 0;
  let awayWins = 0;
  for (const r of rows) {
    if (r.homeScore === r.awayScore) draws++;
    else if (r.homeScore > r.awayScore === (r.homeTeamId === homeTeamId))
      homeWins++;
    else awayWins++;
  }
  return { played: rows.length, homeWins, draws, awayWins };
}

/** Statistics exist only once a match has started (C-03: otherwise "available": false). */
export function hasStarted(status: MatchStatus): boolean {
  return status === MatchStatus.LIVE || status === MatchStatus.FINISHED;
}

/** Display order on the statistics screen; types not listed here follow in alphabetical order. */
const STAT_ORDER = [
  'POSSESSION',
  'SHOTS',
  'SHOTS_ON_TARGET',
  'CORNERS',
  'FOULS',
  'OFFSIDES',
  'YELLOW_CARDS',
  'RED_CARDS',
];

function statRank(type: string): number {
  const i = STAT_ORDER.indexOf(type);
  return i === -1 ? STAT_ORDER.length : i;
}

export interface StatRow {
  teamId: string;
  statType: string;
  value: Prisma.Decimal;
}

export interface StatLine {
  type: string;
  home: number | null;
  away: number | null;
}

/**
 * One line per statistic type with both teams side by side (FR-06, C-03).
 * Rows hold one team's value; a value with no row was not supplied and becomes null (never 0).
 * A type supplied for neither team has no rows, so it is simply absent.
 */
export function buildStatLines(
  rows: StatRow[],
  homeTeamId: string,
  awayTeamId: string,
): StatLine[] {
  const byType = new Map<string, StatLine>();
  for (const row of rows) {
    const line = byType.get(row.statType) ?? {
      type: row.statType,
      home: null,
      away: null,
    };
    if (row.teamId === homeTeamId) line.home = row.value.toNumber();
    else if (row.teamId === awayTeamId) line.away = row.value.toNumber();
    byType.set(row.statType, line);
  }
  return [...byType.values()].sort(
    (a, b) =>
      statRank(a.type) - statRank(b.type) || a.type.localeCompare(b.type),
  );
}

/** Which side of the match a team played on, so the app can place events and lineups. */
export function sideOf(teamId: string, homeTeamId: string): 'HOME' | 'AWAY' {
  return teamId === homeTeamId ? 'HOME' : 'AWAY';
}

export interface LineupPlayerRow {
  playerName: string;
  shirtNumber: number | null;
  position: string | null;
  isStarter: boolean;
  photoUrl: string | null;
  grid: string | null;
}

/** Goalkeeper, defenders, midfielders, forwards (API-Football codes G, D, M, F). */
const POSITION_ORDER = ['G', 'D', 'M', 'F'];

function positionRank(position: string | null): number {
  const i = position ? POSITION_ORDER.indexOf(position) : -1;
  return i === -1 ? POSITION_ORDER.length : i;
}

/**
 * FR-08: the lineup distinguishes starters from substitutes.
 * Each group is ordered by position (G, D, M, F), then shirt number; unknown values go last.
 */
export function splitLineup(players: LineupPlayerRow[]) {
  const sorted = [...players].sort(
    (a, b) =>
      positionRank(a.position) - positionRank(b.position) ||
      (a.shirtNumber ?? Number.MAX_SAFE_INTEGER) -
        (b.shirtNumber ?? Number.MAX_SAFE_INTEGER),
  );
  const toDto = (p: LineupPlayerRow) => ({
    playerName: p.playerName,
    shirtNumber: p.shirtNumber,
    position: p.position,
    // D-05: for the pitch graphic; grid is "row:column" for starters, null for substitutes
    photoUrl: p.photoUrl,
    grid: p.grid,
  });
  return {
    starters: sorted.filter((p) => p.isStarter).map(toDto),
    substitutes: sorted.filter((p) => !p.isStarter).map(toDto),
  };
}
