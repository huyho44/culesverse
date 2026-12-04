import { Injectable, Logger } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { PublishStatus, UserRole } from '@prisma/client';
import { PrismaService } from '../../prisma/prisma.service.js';
import {
  FeedItem,
  parseNewsSitemap,
  parseRss,
  readOpenGraph,
} from './feed-parser.js';
import { NEWS_SOURCES, NewsSource } from './news-sources.js';

/** Newest items taken from each source per run (keeps one run short and polite). */
export const MAX_PER_SOURCE = 10;
const FETCH_TIMEOUT_MS = 10_000;
const USER_AGENT = 'CulesVerse/1.1 (FC Barcelona fan app; news reader)';

export class NewsImportAlreadyRunningError extends Error {
  constructor() {
    super('A news import is already running.');
  }
}

export interface SourceResult {
  publisher: string;
  found: number;
  created: number;
  /** Set when this source failed; the other sources are still imported. */
  error?: string;
}

export interface NewsImportResult {
  created: number;
  status: PublishStatus;
  sources: SourceResult[];
}

/**
 * Imports Barça headlines from the feeds in news-sources.ts (FR-01, FR-25).
 * Each new article becomes a news item with title, short summary, image link, publisher,
 * publish time and the link to the original. By default it is published at once, like
 * other sports apps; an administrator can withdraw it from the admin screen
 * (NEWS_AUTO_PUBLISH=false keeps it as a DRAFT until an admin publishes it). An article whose link is already stored is skipped, whatever its
 * status, so a withdrawn item never comes back.
 */
@Injectable()
export class NewsImportService {
  private readonly logger = new Logger(NewsImportService.name);
  private running = false;

  constructor(
    private readonly prisma: PrismaService,
    private readonly config: ConfigService,
  ) {}

  /** @param adminId who started it (admin endpoint); the scheduler passes nothing. */
  async importAll(adminId?: string): Promise<NewsImportResult> {
    if (this.running) throw new NewsImportAlreadyRunningError();
    this.running = true;
    try {
      const authorId = adminId ?? (await this.firstAdminId());
      const status =
        this.config.get<boolean>('NEWS_AUTO_PUBLISH') === true
          ? PublishStatus.PUBLISHED
          : PublishStatus.DRAFT;
      // All sources at once, so a run takes as long as the slowest feed (the app waits at
      // most 8 s, NFR-03). importSource never throws: a broken feed cannot break the others.
      const sources = await Promise.all(
        NEWS_SOURCES.map((source) =>
          this.importSource(source, authorId, status),
        ),
      );
      const created = sources.reduce((sum, s) => sum + s.created, 0);
      this.logger.log(`News import: ${created} new item(s) as ${status}`);
      return { created, status, sources };
    } finally {
      this.running = false;
    }
  }

  private async importSource(
    source: NewsSource,
    authorId: string,
    status: PublishStatus,
  ): Promise<SourceResult> {
    try {
      const body = await this.fetchText(source.url);
      const parse = source.format === 'rss' ? parseRss : parseNewsSitemap;
      const items = newestFirst(parse(body, source)).slice(0, MAX_PER_SOURCE);
      const fresh = await this.notYetStored(items);

      // Article pages are read in parallel too (at most MAX_PER_SOURCE of them).
      const complete = await Promise.all(
        fresh.map((item) => this.withPreview(item)),
      );
      // One INSERT for the whole batch.
      await this.prisma.newsItem.createMany({
        data: complete.map((item) => ({
          title: item.title,
          summary: item.summary,
          publisher: item.publisher,
          sourceUrl: item.sourceUrl,
          thumbnailUrl: item.thumbnailUrl,
          isOfficial: item.isOfficial,
          // The source's own time; if it gave none and we publish now, "now" (FR-01).
          publishedAt:
            item.publishedAt ??
            (status === PublishStatus.PUBLISHED ? new Date() : null),
          status,
          createdById: authorId,
        })),
      });
      return {
        publisher: source.publisher,
        found: items.length,
        created: fresh.length,
      };
    } catch (err) {
      const message = (err as Error).message;
      this.logger.warn(
        `News import from ${source.publisher} failed: ${message}`,
      );
      return {
        publisher: source.publisher,
        found: 0,
        created: 0,
        error: message,
      };
    }
  }

  /** Drops items whose link is already in news_items (any status) or repeated in the batch. */
  private async notYetStored(items: FeedItem[]): Promise<FeedItem[]> {
    if (items.length === 0) return [];
    const known = await this.prisma.newsItem.findMany({
      where: { sourceUrl: { in: items.map((i) => i.sourceUrl) } },
      select: { sourceUrl: true },
    });
    const seen = new Set(known.map((k) => k.sourceUrl));
    return items.filter((i) => {
      if (seen.has(i.sourceUrl)) return false;
      seen.add(i.sourceUrl);
      return true;
    });
  }

  /**
   * A feed without picture or summary (the club's sitemap) gets them from the article's
   * link-preview tags. If that page cannot be read, the item is still saved without them:
   * the app then shows its placeholder (NFR-04).
   */
  private async withPreview(item: FeedItem): Promise<FeedItem> {
    if (item.thumbnailUrl && item.summary) return item;
    try {
      const og = readOpenGraph(await this.fetchText(item.sourceUrl));
      return {
        ...item,
        thumbnailUrl: item.thumbnailUrl ?? og.image,
        summary: item.summary ?? og.description,
      };
    } catch {
      return item;
    }
  }

  private async fetchText(url: string): Promise<string> {
    const res = await fetch(url, {
      headers: { 'User-Agent': USER_AGENT },
      signal: AbortSignal.timeout(FETCH_TIMEOUT_MS),
    });
    if (!res.ok) throw new Error(`HTTP ${res.status} from ${url}`);
    return res.text();
  }

  /** news_items.created_by is required: scheduled imports are credited to the first admin. */
  private async firstAdminId(): Promise<string> {
    const admin = await this.prisma.user.findFirst({
      where: { role: UserRole.ADMIN },
      orderBy: { createdAt: 'asc' },
      select: { id: true },
    });
    if (!admin)
      throw new Error('No administrator account to own imported news.');
    return admin.id;
  }
}

/** Dated items newest first, undated ones last (same order as the public feed). */
function newestFirst(items: FeedItem[]): FeedItem[] {
  const time = (i: FeedItem) => i.publishedAt?.getTime() ?? 0;
  return [...items].sort((a, b) => time(b) - time(a));
}
