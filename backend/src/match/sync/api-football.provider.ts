import { Injectable, Logger } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import {
  parseCompetitionRef,
  RawFixture,
  RawStandingRow,
  toEvents,
  toFixture,
  toLineups,
  toStandings,
  toStatistics,
} from './api-football.mapper.js';
import {
  FootballProvider,
  ProviderError,
  ProviderFixture,
  ProviderMatchDetails,
  ProviderStanding,
} from './football-provider.js';

/** Every API-Football v3 response has this envelope. */
interface Envelope<T> {
  errors: string[] | Record<string, string>;
  response: T[];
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

  private async get<T>(
    path: string,
    params: Record<string, string>,
  ): Promise<T[]> {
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
    return body.response;
  }
}
