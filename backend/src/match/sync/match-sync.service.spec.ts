import { MatchStatus } from '@prisma/client';
import type { ConfigService } from '@nestjs/config';
import type { PrismaService } from '../../prisma/prisma.service.js';
import { ProviderError } from './football-provider.js';
import type { FootballProvider } from './football-provider.js';
import {
  MAX_BACKFILL_PER_RUN,
  MatchSyncService,
} from './match-sync.service.js';

/** Backfill only: the selection query, the per-call limit and how a provider error stops it. */
describe('MatchSyncService.syncMissingDetails (backfill)', () => {
  const refs = ['101', '102', '103'];
  let prisma: {
    match: {
      findMany: ReturnType<typeof vi.fn>;
      count: ReturnType<typeof vi.fn>;
    };
  };
  let service: MatchSyncService;
  let fetchDetails: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    prisma = {
      match: {
        findMany: vi
          .fn()
          .mockResolvedValue(refs.map((providerRef) => ({ providerRef }))),
        count: vi.fn().mockResolvedValue(0),
      },
    };
    service = new MatchSyncService(
      prisma as unknown as PrismaService,
      {} as ConfigService,
      {} as FootballProvider,
    );
    service.backfillDelayMs = 0;
    // The real method talks to the provider and the database; here it only records the calls.
    fetchDetails = vi.fn().mockResolvedValue({ found: true });
    (
      service as unknown as { fetchAndStoreDetails: typeof fetchDetails }
    ).fetchAndStoreDetails = fetchDetails;
  });

  it('selects finished, never-detailed, non-seed matches, newest first, at most one batch', async () => {
    await service.syncMissingDetails();

    expect(prisma.match.findMany).toHaveBeenCalledWith({
      where: {
        NOT: { providerRef: { startsWith: 'seed-' } },
        status: MatchStatus.FINISHED,
        detailsSyncedAt: null,
      },
      orderBy: { kickoffAt: 'desc' },
      take: MAX_BACKFILL_PER_RUN,
      select: { providerRef: true },
    });
  });

  it('fetches every match of the batch and reports what is left', async () => {
    prisma.match.count.mockResolvedValue(7);

    const result = await service.syncMissingDetails();

    expect(fetchDetails.mock.calls.map(([ref]) => ref)).toEqual(refs);
    expect(result).toEqual({ synced: 3, remaining: 7, stoppedBy: null });
  });

  it('stops at the first provider error (quota or rate limit) and says why', async () => {
    fetchDetails
      .mockResolvedValueOnce({ found: true })
      .mockRejectedValueOnce(
        new ProviderError('API-Football: request limit reached'),
      );
    prisma.match.count.mockResolvedValue(2);

    const result = await service.syncMissingDetails();

    expect(fetchDetails).toHaveBeenCalledTimes(2); // the third match is not tried
    expect(result).toEqual({
      synced: 1,
      remaining: 2,
      stoppedBy: 'API-Football: request limit reached',
    });
  });

  it('does not hide a bug: other errors are thrown', async () => {
    fetchDetails.mockRejectedValueOnce(new TypeError('boom'));

    await expect(service.syncMissingDetails()).rejects.toThrow('boom');
  });
});
