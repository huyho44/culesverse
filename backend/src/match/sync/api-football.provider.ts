import { Injectable, Logger } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import {
  pickHeadCoach,
  RawCoach,
  RawPlayerStats,
  RawSquad,
  RawTeamInfo,
  RawTransferEntry,
  toClubProfile,
  toPlayerSeason,
  toSquad,
  toTransfers,
} from './api-football.club-mapper.js';
import {
  parseCompetitionRef,
  RawFixture,
  RawStandingRow,
  toEvents,
  toFixture,
  toHeadToHead,
  toLineups,
  toStandings,
  toStatistics,
} from './api-football.mapper.js';
import {
  FootballProvider,
  ProviderClubProfile,
  ProviderCoach,
  ProviderError,
  ProviderFixture,
  ProviderMatchDetails,
  ProviderPlayerSeason,
  ProviderSquadPlayer,
  ProviderStanding,
  ProviderTransfer,
} from './football-provider.js';

/** Safety stop for paged endpoints (the squad's players fit in 2-3 pages of 20). */
const MAX_PAGES = 10;

/** Every API-Football v3 response has this envelope. */
interface Envelope<T> {
  errors: string[] | Record<string, string>;
  response: T[];
  paging?: { current: number; total: number };
}

/**
 * FootballProvider backed by API-Football v3 (https://v3.football.api-sports.io).
 * Only the backend calls it, with the key from the environment (NFR-05: provider secrets
 * stay on the server). Pro plan: 7,500 requests per day, 300 per minute, current season
 * included (the free plan: 100 per day, 10 per minute, seasons 2022-2024 only).
 */
@Injectable()
export class ApiFootballProvider implements FootballProvider {
  readonly name = 'API-Football';
  private readonly logger = new Logger(ApiFootballProvider.name);

  constructor(private readonly config: ConfigService) {}

  /** 1 request: GET /fixtures?team=529&season=2026 */
  async getTeamFixtures(
    teamRef: string,
    season: number,
  ): Promise<ProviderFixture[]> {
    const rows = await this.get<RawFixture>('/fixtures', {
      team: teamRef,
      season: String(season),
    });
    return rows.map(toFixture);
  }

  /** 1 request: GET /fixtures?id=... returns the fixture WITH events, lineups and statistics. */
  async getMatchDetails(
    matchRef: string,
  ): Promise<ProviderMatchDetails | null> {
    const [raw] = await this.get<RawFixture>('/fixtures', { id: matchRef });
    if (!raw) return null;
    return {
      fixture: toFixture(raw),
      statistics: toStatistics(raw.statistics ?? []),
      events: toEvents(raw.events ?? []),
      lineups: toLineups(raw.lineups ?? []),
    };
  }

  /** 1 request: GET /standings?league=140&season=2026 */
  async getStandings(competitionRef: string): Promise<ProviderStanding[]> {
    const { league, season } = parseCompetitionRef(competitionRef);
    const [raw] = await this.get<{
      league: { standings?: RawStandingRow[][] };
    }>('/standings', { league, season });
    return toStandings(raw?.league.standings);
  }

  /** 1 request: GET /teams?id=529 */
  async getClubProfile(teamRef: string): Promise<ProviderClubProfile | null> {
    const [raw] = await this.get<RawTeamInfo>('/teams', { id: teamRef });
    return raw ? toClubProfile(raw) : null;
  }

  /** 1 request: GET /coachs?team=529 (sic: the provider's spelling) */
  async getHeadCoach(teamRef: string): Promise<ProviderCoach | null> {
    const rows = await this.get<RawCoach>('/coachs', { team: teamRef });
    return pickHeadCoach(rows, Number(teamRef));
  }

  /** 1 request: GET /players/squads?team=529 */
  async getSquad(teamRef: string): Promise<ProviderSquadPlayer[]> {
    const [raw] = await this.get<RawSquad>('/players/squads', {
      team: teamRef,
    });
    return toSquad(raw);
  }

  /** 1 request per page of 20 players: GET /players?team=529&season=2026&page=N */
  async getPlayerSeasons(
    teamRef: string,
    season: number,
  ): Promise<ProviderPlayerSeason[]> {
    const rows: RawPlayerStats[] = [];
    for (let page = 1; page <= MAX_PAGES; page++) {
      const body = await this.request<RawPlayerStats>('/players', {
        team: teamRef,
        season: String(season),
        page: String(page),
      });
      rows.push(...body.response);
      if (page >= (body.paging?.total ?? 1)) break;
    }
    return rows.map((r) => toPlayerSeason(r, Number(teamRef)));
  }

  /** 1 request: GET /transfers?team=529 (the club's whole transfer history, ~750 moves) */
  async getTransfers(teamRef: string): Promise<ProviderTransfer[]> {
    const rows = await this.get<RawTransferEntry>('/transfers', {
      team: teamRef,
    });
    return toTransfers(rows, Number(teamRef));
  }

  /** 1 request: GET /fixtures/headtohead?h2h=529-530&last=10 (any season, newest first) */
  async getHeadToHead(
    teamRef: string,
    otherTeamRef: string,
    last: number,
  ): Promise<ProviderFixture[]> {
    const rows = await this.get<RawFixture>('/fixtures/headtohead', {
      h2h: `${teamRef}-${otherTeamRef}`,
      last: String(last),
    });
    return toHeadToHead(rows);
  }

  private async get<T>(
    path: string,
    params: Record<string, string>,
  ): Promise<T[]> {
    return (await this.request<T>(path, params)).response;
  }

  /** One provider call; returns the whole envelope (paged endpoints need "paging"). */
  private async request<T>(
    path: string,
    params: Record<string, string>,
  ): Promise<Envelope<T>> {
    const key = this.config.get<string>('FOOTBALL_API_KEY');
    if (!key) throw new ProviderError('FOOTBALL_API_KEY is not set.');

    const url = new URL(
      path,
      this.config.getOrThrow<string>('FOOTBALL_API_BASE_URL'),
    );
    for (const [name, value] of Object.entries(params))
      url.searchParams.set(name, value);

    let res: Response;
    try {
      res = await fetch(url, {
        headers: { 'x-apisports-key': key },
        signal: AbortSignal.timeout(10_000), // never wait forever on the provider
      });
    } catch (err) {
      throw new ProviderError(
        `${this.name} unreachable: ${(err as Error).message}`,
      );
    }
    if (!res.ok)
      throw new ProviderError(`${this.name} answered HTTP ${res.status}.`);

    const body = (await res.json()) as Envelope<T>;
    // Plan limits, quota and bad parameters come back as HTTP 200 with an "errors" object.
    const errors = Array.isArray(body.errors)
      ? body.errors
      : Object.values(body.errors ?? {});
    if (errors.length > 0)
      throw new ProviderError(`${this.name}: ${errors.join('; ')}`);

    this.logger.log(
      `GET ${path} ${url.searchParams} -> ${body.response.length} item(s), ` +
        `${res.headers.get('x-ratelimit-requests-remaining') ?? '?'} requests left today`,
    );
    return body;
  }
}
