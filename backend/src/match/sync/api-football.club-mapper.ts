import { PlayerPosition, TransferDirection } from '@prisma/client';
import { competitionRef } from './api-football.mapper.js';
import type {
  ProviderClubProfile,
  ProviderCoach,
  ProviderCompetitionStat,
  ProviderPlayerSeason,
  ProviderSquadPlayer,
  ProviderTransfer,
} from './football-provider.js';

/**
 * Pure translation from API-Football v3 club data (/teams, /coachs, /players/squads,
 * /players, /transfers) to our provider types. Only the fields we use are typed.
 * Unit tested in api-football.club-mapper.spec.ts with trimmed real responses.
 */

/** In transfers the provider sometimes leaves the other club's id, name or logo empty. */
interface RawTeamRef {
  id: number | null;
  name: string | null;
  logo?: string | null;
}

/** GET /teams?id=529 */
export interface RawTeamInfo {
  team: {
    id: number;
    name: string;
    founded: number | null;
    logo: string | null;
  };
  venue: {
    name: string | null;
    city: string | null;
    capacity: number | null;
    image: string | null;
  } | null;
}

/** GET /coachs?team=529 (one item per coach who ever worked there) */
export interface RawCoach {
  name: string;
  nationality: string | null;
  photo: string | null;
  birth: { date: string | null } | null;
  career: { team: { id: number }; start: string | null; end: string | null }[];
}

/** GET /players/squads?team=529 */
export interface RawSquad {
  players: {
    id: number;
    name: string;
    number: number | null;
    position: string | null;
    photo: string | null;
  }[];
}

/** GET /players?team=529&season=2026 (paged, 20 per page) */
export interface RawPlayerStats {
  player: {
    id: number;
    name: string;
    firstname: string | null;
    lastname: string | null;
    birth: { date: string | null; place: string | null } | null;
    nationality: string | null;
    height: string | null;
    weight: string | null;
    injured: boolean | null;
    photo: string | null;
  };
  statistics: {
    team: { id: number };
    league: { id: number; name: string; logo: string | null; season: number };
    games: {
      appearences: number | null; // sic: the provider's spelling
      lineups: number | null;
      minutes: number | null;
      position: string | null;
      rating: string | null;
    };
    goals: { total: number | null; assists: number | null };
    cards: { yellow: number | null; red: number | null };
  }[];
}

/** GET /transfers?team=529 (one item per player, with all their moves) */
export interface RawTransferEntry {
  player: { id: number; name: string };
  transfers: {
    date: string | null;
    type: string | null;
    teams: { in: RawTeamRef; out: RawTeamRef };
  }[];
}

export function toClubProfile(raw: RawTeamInfo): ProviderClubProfile {
  return {
    name: raw.team.name,
    foundedYear: raw.team.founded ?? null,
    logoUrl: raw.team.logo ?? null,
    stadium: raw.venue
      ? {
          name: raw.venue.name ?? null,
          city: raw.venue.city ?? null,
          capacity: raw.venue.capacity ?? null,
          imageUrl: raw.venue.image ?? null,
        }
      : null,
  };
}

/** "2024-05-01" -> that day at 00:00 UTC; anything else -> null. */
export function parseDay(value: string | null | undefined): Date | null {
  if (!value || !/^\d{4}-\d{2}-\d{2}$/.test(value)) return null;
  const d = new Date(`${value}T00:00:00Z`);
  return Number.isNaN(d.getTime()) ? null : d;
}

/**
 * The provider lists every coach the club ever had, and sometimes more than one with an
 * open spell (assistants, youth coaches). The head coach is the one whose open spell at
 * this team started last.
 */
export function pickHeadCoach(
  raw: RawCoach[],
  teamId: number,
): ProviderCoach | null {
  let best: { coach: RawCoach; start: Date | null } | null = null;
  for (const coach of raw) {
    const spell = coach.career.find((c) => c.team.id === teamId && !c.end);
    if (!spell) continue;
    const start = parseDay(spell.start);
    const bestTime = best?.start?.getTime() ?? -1;
    if (!best || (start?.getTime() ?? -1) > bestTime) best = { coach, start };
  }
  if (!best) return null;
  return {
    name: best.coach.name,
    photoUrl: best.coach.photo ?? null,
    nationality: best.coach.nationality ?? null,
    birthDate: parseDay(best.coach.birth?.date),
    since: best.start,
  };
}

const POSITIONS: Record<string, PlayerPosition> = {
  Goalkeeper: PlayerPosition.GOALKEEPER,
  Defender: PlayerPosition.DEFENDER,
  Midfielder: PlayerPosition.MIDFIELDER,
  Attacker: PlayerPosition.ATTACKER,
};

export function mapPosition(
  value: string | null | undefined,
): PlayerPosition | null {
  return (value && POSITIONS[value]) || null;
}

export function toSquad(raw: RawSquad | undefined): ProviderSquadPlayer[] {
  return (raw?.players ?? []).map((p) => ({
    ref: String(p.id),
    name: p.name,
    shirtNumber: p.number ?? null,
    position: mapPosition(p.position),
    photoUrl: p.photo ?? null,
  }));
}

/** "190" or "189 cm" -> 190 / 189; empty or unreadable -> null. */
export function parseMeasure(value: string | null | undefined): number | null {
  const n = Number.parseInt(value ?? '', 10);
  return Number.isFinite(n) && n > 0 ? n : null;
}

/**
 * "7.08" -> 7.08. The provider sends "0" for a competition with no rated match and a few
 * odd values below 1; a rating only means something between 1 and 10, the rest is null.
 */
export function parseRating(value: string | null | undefined): number | null {
  const n = Number.parseFloat(value ?? '');
  if (!Number.isFinite(n) || n < 1 || n > 10) return null;
  return Math.round(n * 100) / 100;
}

/** Only the numbers for this team: a player who moved mid-season also has rows for their other club. */
export function toPlayerSeason(
  raw: RawPlayerStats,
  teamId: number,
): ProviderPlayerSeason {
  const p = raw.player;
  const ours = raw.statistics.filter((s) => s.team.id === teamId);
  const fullName = [p.firstname, p.lastname].filter(Boolean).join(' ');
  return {
    player: {
      ref: String(p.id),
      name: p.name,
      fullName: fullName || null,
      nationality: p.nationality ?? null,
      birthDate: parseDay(p.birth?.date),
      birthPlace: p.birth?.place ?? null,
      heightCm: parseMeasure(p.height),
      weightKg: parseMeasure(p.weight),
      photoUrl: p.photo ?? null,
      injured: p.injured === true,
      position: mapPosition(ours.find((s) => s.games.position)?.games.position),
    },
    stats: ours.map((s): ProviderCompetitionStat => ({
      competitionRef: competitionRef(s.league.id, s.league.season),
      competitionName: s.league.name,
      competitionLogoUrl: s.league.logo ?? null,
      appearances: s.games.appearences ?? null,
      starts: s.games.lineups ?? null,
      minutes: s.games.minutes ?? null,
      goals: s.goals.total ?? null,
      assists: s.goals.assists ?? null,
      yellowCards: s.cards.yellow ?? null,
      redCards: s.cards.red ?? null,
      rating: parseRating(s.games.rating),
    })),
  };
}

/** Values the provider uses for "we do not know". */
const UNKNOWN_TYPES = new Set(['', 'N/A', '-', '€ N/A', 'null']);

/** "€ 20M" stays, "6M €" -> "€ 6M", "€ Free" -> "Free", "N/A" / "-" -> null. */
export function cleanTransferType(
  value: string | null | undefined,
): string | null {
  const t = (value ?? '').trim();
  if (UNKNOWN_TYPES.has(t)) return null;
  if (t === '€ Free') return 'Free';
  const trailingEuro = /^(\S+)\s*€$/.exec(t);
  return trailingEuro ? `€ ${trailingEuro[1]}` : t;
}

export function playerPhotoUrl(playerId: number | string): string {
  return `https://media.api-sports.io/football/players/${playerId}.png`;
}

/** The provider often lists the same move twice, a day or two apart. */
export const SAME_MOVE_WITHIN_DAYS = 7;

/**
 * One move = one row, seen from our club: IN when it is the receiving team, OUT when it
 * is the selling one. Moves that are not about our club, or go from it to itself, are
 * skipped, and so are moves without a readable date. The same player moving the same way
 * with the same club within SAME_MOVE_WITHIN_DAYS is one move: the earliest is kept (so a
 * repeat added later by the provider maps to the row already stored), with a known type
 * if one of the copies has it.
 */
export function toTransfers(
  raw: RawTransferEntry[],
  teamId: number,
): ProviderTransfer[] {
  const moves = new Map<string, ProviderTransfer>();
  for (const entry of raw) {
    for (const move of entry.transfers) {
      const date = parseDay(move.date);
      const toUs = move.teams.in.id === teamId;
      const fromUs = move.teams.out.id === teamId;
      if (!date || toUs === fromUs) continue;
      const other = toUs ? move.teams.out : move.teams.in;
      // A club without id is identified by its name, so two such moves stay apart.
      const side = (t: RawTeamRef) => t.id ?? t.name ?? '?';
      const key = [
        entry.player.id,
        move.date,
        side(move.teams.out),
        side(move.teams.in),
      ].join('|');
      moves.set(key, {
        key,
        playerRef: String(entry.player.id),
        playerName: entry.player.name,
        playerPhotoUrl: playerPhotoUrl(entry.player.id),
        date,
        type: cleanTransferType(move.type),
        direction: toUs ? TransferDirection.IN : TransferDirection.OUT,
        otherTeam: {
          ref: other.id === null ? null : String(other.id),
          name: other.name ?? null,
          crestUrl: other.logo ?? null,
        },
      });
    }
  }
  return withoutRepeats([...moves.values()]);
}

function withoutRepeats(moves: ProviderTransfer[]): ProviderTransfer[] {
  const maxGap = SAME_MOVE_WITHIN_DAYS * 24 * 60 * 60 * 1000;
  const sameMove = (t: ProviderTransfer) =>
    [t.playerRef, t.direction, t.otherTeam.ref ?? t.otherTeam.name].join('|');
  const lastKept = new Map<string, ProviderTransfer>();
  const kept: ProviderTransfer[] = [];
  for (const move of [...moves].sort(
    (a, b) => a.date.getTime() - b.date.getTime(),
  )) {
    const earlier = lastKept.get(sameMove(move));
    if (earlier && move.date.getTime() - earlier.date.getTime() <= maxGap) {
      earlier.type ??= move.type;
      continue;
    }
    lastKept.set(sameMove(move), move);
    kept.push(move);
  }
  return kept;
}
