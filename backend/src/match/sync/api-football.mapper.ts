import { EventType, MatchPhase, MatchStatus } from '@prisma/client';
import type {
  ProviderEvent,
  ProviderFixture,
  ProviderLineup,
  ProviderStanding,
  ProviderStatistic,
  ProviderTeam,
} from './football-provider.js';

/**
 * Pure translation from API-Football v3 JSON to our provider types.
 * Only the fields we use are typed. Unit tested in api-football.mapper.spec.ts.
 */

interface RawTeam {
  id: number;
  name: string;
  logo?: string | null;
}

export interface RawFixture {
  fixture: {
    id: number;
    date: string; // ISO 8601 with offset, e.g. 2024-08-17T19:30:00+00:00
    status: { short: string; elapsed?: number | null; extra?: number | null };
    venue?: { name?: string | null } | null;
  };
  league: { id: number; name: string; season: number; logo?: string | null };
  teams: { home: RawTeam; away: RawTeam };
  goals: { home: number | null; away: number | null };
  score?: { penalty?: { home: number | null; away: number | null } | null };
  events?: RawEvent[];
  lineups?: RawLineup[];
  statistics?: RawTeamStatistics[];
}

interface RawEvent {
  time: { elapsed: number | null; extra: number | null };
  team: { id: number };
  player: { name: string | null } | null;
  assist: { name: string | null } | null;
  type: string;
  detail: string | null;
}

interface RawLineupPlayer {
  player: {
    id?: number | null;
    name: string;
    number: number | null;
    pos: string | null;
    grid?: string | null;
  };
}

interface RawLineup {
  team: { id: number };
  formation: string | null;
  startXI: RawLineupPlayer[] | null;
  substitutes: RawLineupPlayer[] | null;
}

interface RawTeamStatistics {
  team: { id: number };
  statistics: { type: string; value: number | string | null }[];
}

export interface RawStandingRow {
  rank: number;
  team: RawTeam;
  points: number;
  all: {
    played: number;
    win: number;
    draw: number;
    lose: number;
    goals: { for: number; against: number };
  };
}

/** API-Football status codes -> our five statuses. Unknown codes are treated as scheduled. */
const STATUS: Record<string, MatchStatus> = {
  TBD: MatchStatus.SCHEDULED,
  NS: MatchStatus.SCHEDULED,
  '1H': MatchStatus.LIVE,
  HT: MatchStatus.LIVE,
  '2H': MatchStatus.LIVE,
  ET: MatchStatus.LIVE,
  BT: MatchStatus.LIVE,
  P: MatchStatus.LIVE,
  SUSP: MatchStatus.LIVE,
  INT: MatchStatus.LIVE,
  LIVE: MatchStatus.LIVE,
  FT: MatchStatus.FINISHED,
  AET: MatchStatus.FINISHED,
  PEN: MatchStatus.FINISHED,
  PST: MatchStatus.POSTPONED,
  CANC: MatchStatus.CANCELLED,
  ABD: MatchStatus.CANCELLED,
  AWD: MatchStatus.FINISHED,
  WO: MatchStatus.FINISHED,
};

export function mapStatus(short: string): MatchStatus {
  return STATUS[short] ?? MatchStatus.SCHEDULED;
}

/**
 * API-Football status codes -> the finer phase shown on the match card (change log D-05).
 * Codes before kick-off, postponed or cancelled have no phase (null).
 */
const PHASE: Record<string, MatchPhase> = {
  '1H': MatchPhase.FIRST_HALF,
  HT: MatchPhase.HALF_TIME,
  '2H': MatchPhase.SECOND_HALF,
  ET: MatchPhase.EXTRA_TIME,
  BT: MatchPhase.BREAK_TIME,
  P: MatchPhase.PENALTIES,
  SUSP: MatchPhase.SUSPENDED,
  INT: MatchPhase.SUSPENDED,
  LIVE: MatchPhase.SECOND_HALF, // "in progress", half unknown: rare, shown with its minute
  FT: MatchPhase.FULL_TIME,
  AWD: MatchPhase.FULL_TIME,
  WO: MatchPhase.FULL_TIME,
  AET: MatchPhase.AFTER_EXTRA_TIME,
  PEN: MatchPhase.AFTER_PENALTIES,
};

export function mapPhase(short: string): MatchPhase | null {
  return PHASE[short] ?? null;
}

/** Competition ref = "<league id>:<season>": one row per competition per season. */
export function competitionRef(leagueId: number, season: number): string {
  return `${leagueId}:${season}`;
}

/** The provider serves every player's photo at a fixed address built from the player id. */
export function playerPhotoUrl(playerId: number | string): string {
  return `https://media.api-sports.io/football/players/${playerId}.png`;
}

export function parseCompetitionRef(ref: string): {
  league: string;
  season: string;
} {
  const [league, season] = ref.split(':');
  return { league, season };
}

function toTeam(t: RawTeam): ProviderTeam {
  return { ref: String(t.id), name: t.name, crestUrl: t.logo ?? null };
}

export function toFixture(raw: RawFixture): ProviderFixture {
  const status = raw.fixture.status;
  const penalty = raw.score?.penalty;
  const hasPenalties =
    penalty != null && penalty.home !== null && penalty.away !== null;
  return {
    ref: String(raw.fixture.id),
    competition: {
      ref: competitionRef(raw.league.id, raw.league.season),
      name: raw.league.name,
      season: String(raw.league.season),
      logoUrl: raw.league.logo ?? null,
    },
    home: toTeam(raw.teams.home),
    away: toTeam(raw.teams.away),
    kickoffAt: new Date(raw.fixture.date),
    status: mapStatus(raw.fixture.status.short),
    homeScore: raw.goals.home,
    awayScore: raw.goals.away,
    stadium: raw.fixture.venue?.name ?? null,
    phase: mapPhase(status.short),
    elapsed: status.elapsed ?? null,
    elapsedExtra: status.extra ?? null,
    homePenalties: hasPenalties ? penalty.home : null,
    awayPenalties: hasPenalties ? penalty.away : null,
  };
}

/**
 * H2H tab (change log D-05): only meetings played to the end count. A postponed,
 * cancelled or abandoned match (or one with a missing score) is left out.
 */
export function toHeadToHead(raw: RawFixture[]): ProviderFixture[] {
  return raw
    .map(toFixture)
    .filter(
      (f) =>
        f.status === MatchStatus.FINISHED &&
        f.homeScore !== null &&
        f.awayScore !== null,
    );
}

/** Provider labels -> our statistic types. Labels not listed here are not stored. */
const STAT_TYPES: Record<string, string> = {
  'Ball Possession': 'POSSESSION',
  'Total Shots': 'SHOTS',
  'Shots on Goal': 'SHOTS_ON_TARGET',
  'Corner Kicks': 'CORNERS',
  Fouls: 'FOULS',
  Offsides: 'OFFSIDES',
  'Yellow Cards': 'YELLOW_CARDS',
  'Red Cards': 'RED_CARDS',
  'Passes %': 'PASS_ACCURACY',
  expected_goals: 'EXPECTED_GOALS',
};

/** "64%" -> 64, "1.85" -> 1.85, 3 -> 3; null or unreadable -> null (= not supplied). */
export function parseStatValue(value: number | string | null): number | null {
  if (value === null) return null;
  if (typeof value === 'number') return value;
  const n = Number.parseFloat(value.replace('%', '').trim());
  return Number.isFinite(n) ? n : null;
}

/** FR-06: a value that was not supplied gets no row at all, so it is shown as unavailable, never 0. */
export function toStatistics(raw: RawTeamStatistics[]): ProviderStatistic[] {
  return raw.flatMap((teamStats) =>
    teamStats.statistics.flatMap((s) => {
      const statType = STAT_TYPES[s.type];
      const value = parseStatValue(s.value);
      return statType && value !== null
        ? [{ teamRef: String(teamStats.team.id), statType, value }]
        : [];
    }),
  );
}

/** Event type + detail -> our EventType; null for events we do not show (e.g. a missed penalty). */
export function mapEventType(
  type: string,
  detail: string | null,
): EventType | null {
  const d = (detail ?? '').toLowerCase();
  switch (type.toLowerCase()) {
    case 'goal':
      if (d.includes('missed')) return null;
      if (d.includes('own')) return EventType.OWN_GOAL;
      if (d.includes('penalty')) return EventType.PENALTY_GOAL;
      return EventType.GOAL;
    case 'card':
      return d.includes('yellow') && !d.includes('second')
        ? EventType.YELLOW_CARD
        : EventType.RED_CARD; // "Red Card" and "Second Yellow card"
    case 'subst':
      return EventType.SUBSTITUTION;
    case 'var':
      return EventType.VAR;
    default:
      return null;
  }
}

export function toEvents(raw: RawEvent[]): ProviderEvent[] {
  return raw.flatMap((e) => {
    const type = mapEventType(e.type, e.detail);
    if (!type || e.time.elapsed === null) return [];
    // For a substitution API-Football puts the player coming off in "player", the one coming on in "assist".
    const detail =
      type === EventType.SUBSTITUTION && e.assist?.name
        ? `On: ${e.assist.name}`
        : e.assist?.name
          ? `Assist: ${e.assist.name}`
          : e.detail;
    return [
      {
        teamRef: String(e.team.id),
        minute: e.time.elapsed,
        extraMinute: e.time.extra,
        type,
        playerName: e.player?.name ?? null,
        detail: detail ?? null,
      },
    ];
  });
}

export function toLineups(raw: RawLineup[]): ProviderLineup[] {
  const players = (list: RawLineupPlayer[] | null, isStarter: boolean) =>
    (list ?? []).map(({ player }) => ({
      playerName: player.name,
      shirtNumber: player.number,
      position: player.pos,
      isStarter,
      playerRef: player.id ? String(player.id) : null,
      photoUrl: player.id ? playerPhotoUrl(player.id) : null,
      // Substitutes have no place on the pitch; the provider sends null for them.
      grid: isStarter ? (player.grid ?? null) : null,
    }));
  return raw.map((l) => ({
    teamRef: String(l.team.id),
    formation: l.formation,
    players: [...players(l.startXI, true), ...players(l.substitutes, false)],
  }));
}

/** The first group of the table (league competitions and the UCL league phase have one group). */
export function toStandings(
  groups: RawStandingRow[][] | undefined,
): ProviderStanding[] {
  return (groups?.[0] ?? []).map((r) => ({
    team: toTeam(r.team),
    position: r.rank,
    played: r.all.played,
    won: r.all.win,
    drawn: r.all.draw,
    lost: r.all.lose,
    goalsFor: r.all.goals.for,
    goalsAgainst: r.all.goals.against,
    points: r.points,
  }));
}
