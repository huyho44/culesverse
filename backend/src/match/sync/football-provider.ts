import { EventType, MatchStatus } from '@prisma/client';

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

export interface FootballProvider {
  readonly name: string;
  /** All fixtures of one team in one season. */
  getTeamFixtures(teamRef: string, season: number): Promise<ProviderFixture[]>;
  /** One fixture with its statistics, events and lineups; null if the provider does not know it. */
  getMatchDetails(matchRef: string): Promise<ProviderMatchDetails | null>;
  /** The table of a competition; an empty list means it has no standings (e.g. a cup). */
  getStandings(competitionRef: string): Promise<ProviderStanding[]>;
}

/** The provider could not be reached or refused the request (quota, plan, bad key...). */
export class ProviderError extends Error {
  override readonly name = 'ProviderError';
}
