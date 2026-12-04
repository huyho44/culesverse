import {
  EventType,
  MatchPhase,
  MatchStatus,
  PlayerPosition,
  TransferDirection,
} from '@prisma/client';

/**
 * The boundary between the match sync job and a football data provider.
 * The sync service only knows this interface, so API-Football can be replaced
 * (e.g. by a football-data.org adapter) by binding another class to FOOTBALL_PROVIDER,
 * without touching the sync logic. All values are already normalised to our model:
 * a value the provider did not supply is null or absent, never 0 (FR-05, FR-06).
 */
export const FOOTBALL_PROVIDER = Symbol('FOOTBALL_PROVIDER');

export interface ProviderTeam {
  /** The provider's id, stored in teams.provider_ref so a re-import updates instead of duplicating. */
  ref: string;
  name: string;
  crestUrl: string | null;
}

export interface ProviderCompetition {
  /** Opaque to the sync service; identifies one competition in one season. */
  ref: string;
  name: string;
  season: string;
  logoUrl: string | null;
}

export interface ProviderFixture {
  ref: string;
  competition: ProviderCompetition;
  home: ProviderTeam;
  away: ProviderTeam;
  kickoffAt: Date;
  status: MatchStatus;
  homeScore: number | null;
  awayScore: number | null;
  stadium: string | null;
  /** Live clock (change log D-05): null before kick-off or when not supplied. */
  phase: MatchPhase | null;
  /** Minutes played, and stoppage-time minutes on top ("45+2" = 45 and 2). */
  elapsed: number | null;
  elapsedExtra: number | null;
  /** Shoot-out score; null unless the match went to penalties. */
  homePenalties: number | null;
  awayPenalties: number | null;
}

export interface ProviderStatistic {
  teamRef: string;
  /** Our own type names (POSSESSION, SHOTS, ...), not the provider's labels. */
  statType: string;
  value: number;
}

export interface ProviderEvent {
  teamRef: string;
  minute: number;
  extraMinute: number | null;
  type: EventType;
  playerName: string | null;
  detail: string | null;
}

export interface ProviderLineup {
  teamRef: string;
  formation: string | null;
  players: {
    playerName: string;
    shirtNumber: number | null;
    position: string | null;
    isStarter: boolean;
    /** The provider's player id, a photo, and a starter's place as "row:column" (D-05). */
    playerRef: string | null;
    photoUrl: string | null;
    grid: string | null;
  }[];
}

export interface ProviderMatchDetails {
  /** The fixture itself, so a live score and status can be refreshed in the same request. */
  fixture: ProviderFixture;
  statistics: ProviderStatistic[];
  events: ProviderEvent[];
  lineups: ProviderLineup[];
}

export interface ProviderStanding {
  team: ProviderTeam;
  position: number;
  played: number;
  won: number;
  drawn: number;
  lost: number;
  goalsFor: number;
  goalsAgainst: number;
  points: number;
}

// ---------- Club information (change log D-04): profile, coach, squad, player stats, transfers ----------

export interface ProviderClubProfile {
  name: string;
  foundedYear: number | null;
  logoUrl: string | null;
  stadium: {
    name: string | null;
    city: string | null;
    capacity: number | null;
    imageUrl: string | null;
  } | null;
}

export interface ProviderCoach {
  name: string;
  photoUrl: string | null;
  nationality: string | null;
  birthDate: Date | null;
  /** Start of the coach's current spell at the club. */
  since: Date | null;
}

/** One player of the current first-team squad list. */
export interface ProviderSquadPlayer {
  ref: string;
  name: string;
  shirtNumber: number | null;
  position: PlayerPosition | null;
  photoUrl: string | null;
}

/** A player's numbers for the club in one competition of one season. */
export interface ProviderCompetitionStat {
  competitionRef: string;
  competitionName: string;
  competitionLogoUrl: string | null;
  appearances: number | null;
  starts: number | null;
  minutes: number | null;
  goals: number | null;
  assists: number | null;
  yellowCards: number | null;
  redCards: number | null;
  rating: number | null;
}

/** A player's profile plus their per-competition numbers for the club in one season. */
export interface ProviderPlayerSeason {
  player: {
    ref: string;
    name: string;
    fullName: string | null;
    nationality: string | null;
    birthDate: Date | null;
    birthPlace: string | null;
    heightCm: number | null;
    weightKg: number | null;
    photoUrl: string | null;
    injured: boolean;
    position: PlayerPosition | null;
  };
  stats: ProviderCompetitionStat[];
}

export interface ProviderTransfer {
  /** Stable across syncs: the same move always gets the same key. */
  key: string;
  playerRef: string;
  playerName: string;
  playerPhotoUrl: string | null;
  date: Date;
  type: string | null;
  direction: TransferDirection;
  /** The club the player came from (IN) or went to (OUT); any part may be unknown. */
  otherTeam: {
    ref: string | null;
    name: string | null;
    crestUrl: string | null;
  };
}

export interface FootballProvider {
  readonly name: string;
  /** All fixtures of one team in one season. */
  getTeamFixtures(teamRef: string, season: number): Promise<ProviderFixture[]>;
  /** One fixture with its statistics, events and lineups; null if the provider does not know it. */
  getMatchDetails(matchRef: string): Promise<ProviderMatchDetails | null>;
  /** The table of a competition; an empty list means it has no standings (e.g. a cup). */
  getStandings(competitionRef: string): Promise<ProviderStanding[]>;
  /** Name, founding year, crest and stadium; null if the provider does not know the team. */
  getClubProfile(teamRef: string): Promise<ProviderClubProfile | null>;
  /** The current head coach; null if none is listed. */
  getHeadCoach(teamRef: string): Promise<ProviderCoach | null>;
  /** The current first-team squad list. */
  getSquad(teamRef: string): Promise<ProviderSquadPlayer[]>;
  /** Every player with numbers for the team in that season (several provider pages). */
  getPlayerSeasons(
    teamRef: string,
    season: number,
  ): Promise<ProviderPlayerSeason[]>;
  /** All known transfers in and out of the team. */
  getTransfers(teamRef: string): Promise<ProviderTransfer[]>;
  /**
   * The last [last] finished meetings of two teams, any season and competition (H2H tab,
   * change log D-05). Matches not played to the end are left out.
   */
  getHeadToHead(
    teamRef: string,
    otherTeamRef: string,
    last: number,
  ): Promise<ProviderFixture[]>;
}

/** The provider could not be reached or refused the request (quota, plan, bad key...). */
export class ProviderError extends Error {
  override readonly name = 'ProviderError';
}
