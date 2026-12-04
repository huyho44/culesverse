import { MatchStatus } from '@prisma/client';
import type { ConfigService } from '@nestjs/config';
import type { PrismaService } from '../../prisma/prisma.service.js';
import { ProviderError } from './football-provider.js';
import type { FootballProvider } from './football-provider.js';
import { H2H_MEETINGS, HeadToHeadSyncService } from './h2h-sync.service.js';

/** Which opponents the H2H job fetches, and how a provider error stops it (D-05). */
describe('HeadToHeadSyncService.syncHeadToHead', () => {
  const now = new Date('2026-12-05T04:30:00Z');
  const hoursAgo = (h: number) => new Date(now.getTime() - h * 60 * 60 * 1000);
  const barca = (h2hSyncedAt: Date | null = null) => ({
    id: 'barca',
    providerRef: '529',
    h2hSyncedAt,
  });
  const team = (ref: string, h2hSyncedAt: Date | null) => ({
    id: `team-${ref}`,
    providerRef: ref,
    h2hSyncedAt,
  });

  let findMany: ReturnType<typeof vi.fn>;
  let fetchAndStore: ReturnType<typeof vi.fn>;
  let service: HeadToHeadSyncService;

  beforeEach(() => {
    findMany = vi.fn().mockResolvedValue([
      // Atlético: fetched yesterday, but met again (finished) 30 h ago -> due
      {
        status: MatchStatus.FINISHED,
        kickoffAt: hoursAgo(30),
        homeTeam: barca(),
        awayTeam: team('530', hoursAgo(48)),
      },
      // Atlético again, upcoming: the same opponent is counted once
      {
        status: MatchStatus.SCHEDULED,
        kickoffAt: hoursAgo(-72),
        homeTeam: team('530', hoursAgo(48)),
        awayTeam: barca(),
      },
      // Villarreal: never fetched -> due
      {
        status: MatchStatus.SCHEDULED,
        kickoffAt: hoursAgo(-24),
        homeTeam: team('533', null),
        awayTeam: barca(),
      },
      // Sevilla: fetched 2 days ago, no new meeting -> not due
      {
        status: MatchStatus.SCHEDULED,
        kickoffAt: hoursAgo(-200),
        homeTeam: barca(),
        awayTeam: team('536', hoursAgo(48)),
      },
    ]);
    const config = {
      getOrThrow: (key: string) =>
        ({ FOOTBALL_TEAM_ID: 529, FOOTBALL_SEASON: 2026 })[key],
    };
    service = new HeadToHeadSyncService(
      { match: { findMany } } as unknown as PrismaService,
      config as unknown as ConfigService,
      {} as FootballProvider,
    );
    service.requestDelayMs = 0;
    // The real method calls the provider and writes; here it only records the calls.
    fetchAndStore = vi.fn().mockResolvedValue(undefined);
    (
      service as unknown as { fetchAndStore: typeof fetchAndStore }
    ).fetchAndStore = fetchAndStore;
  });

  it("looks only at this season's imported matches of the club", async () => {
    await service.syncHeadToHead(now);
    expect(findMany).toHaveBeenCalledWith(
      expect.objectContaining({
        where: {
          NOT: { providerRef: { startsWith: 'seed-' } },
          competition: { season: '2026' },
          OR: [
            { homeTeam: { providerRef: '529' } },
            { awayTeam: { providerRef: '529' } },
          ],
        },
      }),
    );
  });

  it('fetches only the opponents that are due, each once', async () => {
    const result = await service.syncHeadToHead(now);
    expect(result).toEqual({
      opponents: 3,
      due: 2,
      synced: 2,
      stoppedBy: null,
    });
    expect(fetchAndStore.mock.calls.map(([, o]) => o.ref)).toEqual([
      '530',
      '533',
    ]);
    expect(H2H_MEETINGS).toBe(10);
  });

  it('stops at the first provider error and reports it', async () => {
    fetchAndStore.mockRejectedValueOnce(
      new ProviderError('API-Football: request limit reached'),
    );
    const result = await service.syncHeadToHead(now);
    expect(result).toMatchObject({
      due: 2,
      synced: 0,
      stoppedBy: 'API-Football: request limit reached',
    });
    expect(fetchAndStore).toHaveBeenCalledTimes(1);
  });
});
