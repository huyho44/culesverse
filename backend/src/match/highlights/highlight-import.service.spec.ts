import { PublishStatus } from '@prisma/client';
import type { PrismaService } from '../../prisma/prisma.service.js';
import {
  FEED_RETRY_MS,
  HighlightImportAlreadyRunningError,
  HighlightImportService,
  videoUrlOf,
} from './highlight-import.service.js';

const FEED = `<feed><entry><yt:videoId>malaga_0001</yt:videoId>
  <title>MÁLAGA 0 vs 3 FC BARCELONA | LALIGA 2026/27 MD16 🔵🔴</title>
  <published>2026-12-12T20:00:00+00:00</published></entry>
  <entry><yt:videoId>unknown_001</yt:videoId>
  <title>HIGHLIGHTS | FC BARCELONA 9 vs 0 NOBODY | FRIENDLY</title>
  <published>2026-12-12T20:00:00+00:00</published></entry></feed>`;

const MALAGA = {
  id: 'match-malaga',
  kickoffAt: new Date('2026-12-12T17:30:00Z'),
  homeScore: 0,
  awayScore: 3,
  homeTeam: { name: 'Malaga' },
  awayTeam: { name: 'Barcelona' },
};
/** A match of the archive (its video is listed in highlight-archive.ts). */
const CELTA = {
  id: 'match-celta',
  kickoffAt: new Date('2026-12-05T20:00:00Z'),
  homeScore: 4,
  awayScore: 1,
  homeTeam: { name: 'Barcelona' },
  awayTeam: { name: 'Celta Vigo' },
};

describe('HighlightImportService.importAll', () => {
  const createMany = vi.fn();
  const storedUrls = vi.fn();
  const waiting = vi.fn();
  const fetchMock = vi.fn();
  let service: HighlightImportService;

  beforeEach(() => {
    vi.useFakeTimers();
    vi.stubGlobal('fetch', fetchMock);
    fetchMock
      .mockReset()
      .mockImplementation(() =>
        Promise.resolve(new Response(FEED, { status: 200 })),
      );
    createMany.mockReset().mockResolvedValue({ count: 0 });
    storedUrls.mockReset().mockResolvedValue([]);
    waiting.mockReset().mockResolvedValue(1);
    service = new HighlightImportService({
      match: {
        count: waiting,
        findMany: vi.fn().mockResolvedValue([MALAGA, CELTA]),
      },
      highlight: { findMany: storedUrls, createMany },
      user: { findFirst: vi.fn().mockResolvedValue({ id: 'admin-1' }) },
    } as unknown as PrismaService);
  });

  afterEach(() => {
    vi.useRealTimers();
    vi.unstubAllGlobals();
  });

  const saved = () =>
    createMany.mock.calls.flatMap(
      ([arg]) => (arg as { data: Record<string, unknown>[] }).data,
    );

  it('FR-07: publishes the video of a new match, playable in the app, with its source', async () => {
    const result = await service.importAll();
    expect(result).toMatchObject({ created: 2, feed: 'OK' });
    expect(saved()).toContainEqual({
      matchId: 'match-malaga',
      title: 'Highlights: Malaga 0–3 Barcelona',
      sourceName: 'FC Barcelona on YouTube',
      videoUrl: 'https://www.youtube.com/watch?v=malaga_0001',
      playableInApp: true,
      thumbnailUrl: 'https://i.ytimg.com/vi/malaga_0001/hqdefault.jpg',
      durationSec: null,
      status: PublishStatus.PUBLISHED,
      publishedAt: new Date('2026-12-12T20:00:00Z'),
      createdById: 'admin-1',
    });
  });

  it('gives an earlier match its video from the archive, with the length', async () => {
    await service.importAll();
    expect(saved()).toContainEqual(
      expect.objectContaining({ matchId: 'match-celta', durationSec: 188 }),
    );
  });

  it('reports a highlight that fits no match instead of guessing', async () => {
    const { unmatched } = await service.importAll();
    expect(unmatched).toContain(
      'HIGHLIGHTS | FC BARCELONA 9 vs 0 NOBODY | FRIENDLY',
    );
  });

  it('never adds a stored video again (also when an administrator withdrew it)', async () => {
    storedUrls.mockResolvedValue([{ videoUrl: videoUrlOf('malaga_0001') }]);
    await service.importAll();
    expect(saved().map((h) => h.matchId)).toEqual(['match-celta']);
  });

  it('does not call YouTube when no recent match is waiting for a video', async () => {
    waiting.mockResolvedValue(0);
    expect((await service.importAll()).feed).toBe('SKIPPED');
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it('tries again after a 503', async () => {
    fetchMock.mockResolvedValueOnce(new Response('down', { status: 503 }));
    const run = service.importAll();
    await vi.advanceTimersByTimeAsync(FEED_RETRY_MS);
    expect((await run).feed).toBe('OK');
  });

  it('still imports the archive when YouTube stays down', async () => {
    fetchMock.mockImplementation(() =>
      Promise.resolve(new Response('down', { status: 503 })),
    );
    const run = service.importAll();
    await vi.advanceTimersByTimeAsync(FEED_RETRY_MS * 10);
    expect(await run).toMatchObject({ created: 1, feed: 'FAILED' });
  });

  it('refuses a second run while one is going', async () => {
    const first = service.importAll();
    await expect(service.importAll()).rejects.toThrow(
      HighlightImportAlreadyRunningError,
    );
    await first;
  });
});
