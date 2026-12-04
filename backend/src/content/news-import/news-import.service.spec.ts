import { PublishStatus } from '@prisma/client';
import type { ConfigService } from '@nestjs/config';
import type { PrismaService } from '../../prisma/prisma.service.js';
import { NEWS_SOURCES } from './news-sources.js';
import {
  NewsImportAlreadyRunningError,
  NewsImportService,
} from './news-import.service.js';

const rss = (link: string, title: string) => `<?xml version="1.0"?>
<rss version="2.0"><channel><item>
  <title>${title}</title><link>${link}</link>
  <description>Summary of ${title}</description>
  <pubDate>Fri, 04 Dec 2026 15:00:00 GMT</pubDate>
  <enclosure url="https://img.example.com/${title}.jpg" type="image/jpeg"/>
</item></channel></rss>`;

const sitemap = `<?xml version="1.0"?>
<urlset xmlns:news="http://www.google.com/schemas/sitemap-news/0.9"><url>
  <loc>https://www.fcbarcelona.com/en/news/1/club</loc>
  <news:news><news:publication_date>2026-12-04T13:00:00Z</news:publication_date>
  <news:title>Club story</news:title></news:news>
</url></urlset>`;

const articlePage = `<meta property="og:image" content="https://www.fcbarcelona.com/p.jpg">
<meta property="og:description" content="From the club.">`;

/** Answers every URL the service fetches with a canned body; the Guardian feed is broken. */
function fakeFetch(url: string): Promise<Response> {
  const body =
    url === NEWS_SOURCES[0].url
      ? sitemap
      : url === 'https://www.fcbarcelona.com/en/news/1/club'
        ? articlePage
        : url.includes('theguardian')
          ? null
          : rss(`${url.replace(/\/$/, '')}/story`, 'Story');
  return Promise.resolve(
    body === null
      ? new Response('down', { status: 503 })
      : new Response(body, { status: 200 }),
  );
}

describe('NewsImportService.importAll', () => {
  let prisma: {
    newsItem: {
      findMany: ReturnType<typeof vi.fn>;
      createMany: ReturnType<typeof vi.fn>;
    };
    user: { findFirst: ReturnType<typeof vi.fn> };
  };
  let autoPublish: boolean;
  let service: NewsImportService;

  beforeEach(() => {
    vi.stubGlobal('fetch', vi.fn(fakeFetch));
    autoPublish = false;
    prisma = {
      newsItem: {
        findMany: vi.fn().mockResolvedValue([]),
        createMany: vi.fn().mockResolvedValue({ count: 0 }),
      },
      user: { findFirst: vi.fn().mockResolvedValue({ id: 'admin-1' }) },
    };
    service = new NewsImportService(
      prisma as unknown as PrismaService,
      { get: () => autoPublish } as unknown as ConfigService,
    );
  });

  afterEach(() => vi.unstubAllGlobals());

  /** Every row passed to createMany, whatever the source. */
  const saved = () =>
    prisma.newsItem.createMany.mock.calls.flatMap(
      ([arg]) => (arg as { data: Record<string, unknown>[] }).data,
    );

  it('NEWS_AUTO_PUBLISH=false: saves new items as DRAFT owned by the first admin, with image, summary and source', async () => {
    const result = await service.importAll();

    expect(result.status).toBe(PublishStatus.DRAFT);
    expect(saved()).toContainEqual({
      title: 'Club story',
      summary: 'From the club.', // read from the article's Open Graph tags
      publisher: 'FC Barcelona',
      sourceUrl: 'https://www.fcbarcelona.com/en/news/1/club',
      thumbnailUrl: 'https://www.fcbarcelona.com/p.jpg',
      isOfficial: true,
      publishedAt: new Date('2026-12-04T13:00:00Z'),
      status: PublishStatus.DRAFT,
      createdById: 'admin-1',
    });
  });

  it('a broken source is reported and the other sources are still imported', async () => {
    const result = await service.importAll();

    const guardian = result.sources.find((s) => s.publisher === 'The Guardian');
    expect(guardian).toMatchObject({
      created: 0,
      error: expect.stringContaining('503'),
    });
    expect(result.created).toBe(3); // club + Sports Mole + Ara
  });

  it('skips links already stored, whatever their status', async () => {
    prisma.newsItem.findMany.mockResolvedValue([
      { sourceUrl: 'https://www.fcbarcelona.com/en/news/1/club' },
    ]);

    const result = await service.importAll();

    expect(result.created).toBe(2);
    expect(saved().map((row) => row.title)).not.toContain('Club story');
  });

  it('NEWS_AUTO_PUBLISH=true (default): publishes at once; the admin who clicked owns the items', async () => {
    autoPublish = true;

    const result = await service.importAll('admin-2');

    expect(result.status).toBe(PublishStatus.PUBLISHED);
    expect(prisma.user.findFirst).not.toHaveBeenCalled();
    expect(saved()).toHaveLength(3);
    for (const row of saved()) {
      expect(row).toMatchObject({
        status: PublishStatus.PUBLISHED,
        createdById: 'admin-2',
      });
    }
  });

  it('refuses a second run while one is going', async () => {
    const first = service.importAll();
    await expect(service.importAll()).rejects.toBeInstanceOf(
      NewsImportAlreadyRunningError,
    );
    await first;
  });
});
