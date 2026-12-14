import { Injectable } from '@nestjs/common';
import { Prisma, PublishStatus } from '@prisma/client';
import { AppException } from '../common/errors/app.exception.js';
import {
  decodeCursor,
  Page,
  PaginationQueryDto,
  toPage,
} from '../common/pagination/pagination.js';
import { PrismaService } from '../prisma/prisma.service.js';

/** Fields shown in the feed (no body: the list stays small on mobile data). */
const NEWS_LIST_SELECT = {
  id: true,
  title: true,
  summary: true,
  publisher: true,
  sourceUrl: true,
  publishedAt: true,
  isOfficial: true,
  thumbnailUrl: true,
} satisfies Prisma.NewsItemSelect;

/** The TypeScript type Prisma returns for that select. */
type NewsListItem = Prisma.NewsItemGetPayload<{
  select: typeof NEWS_LIST_SELECT;
}>;

/** What is inside a news cursor: the last item's publishedAt (ISO string, or null) and id. */
type NewsCursor = { p: string | null; id: string };

/**
 * What fans can see: published, and not scheduled for later. An administrator schedules an
 * article by publishing it with a publishedAt in the future; it appears when that time comes,
 * with no job to run. An undated article (publishedAt null) is visible at once.
 */
export function visibleNow(now: Date): Prisma.NewsItemWhereInput {
  return {
    status: PublishStatus.PUBLISHED,
    OR: [{ publishedAt: null }, { publishedAt: { lte: now } }],
  };
}

/**
 * FR-01: published news, newest first.
 * publisher and publishedAt may be null (Section 5.1.2); such items are still listed,
 * after the dated ones, and the app shows "unavailable" for the missing value (NFR-04).
 */
@Injectable()
export class NewsService {
  constructor(private readonly prisma: PrismaService) {}

  async list(query: PaginationQueryDto): Promise<Page<NewsListItem>> {
    const after = query.cursor ? this.parseCursor(query.cursor) : undefined;

    const rows = await this.prisma.newsItem.findMany({
      where: {
        ...visibleNow(new Date()),
        ...(after && { AND: [{ OR: this.afterCursor(after) }] }),
      },
      orderBy: [
        { publishedAt: { sort: 'desc', nulls: 'last' } },
        { id: 'desc' },
      ],
      take: query.limit + 1,
      select: NEWS_LIST_SELECT,
    });

    return toPage(rows, query.limit, (last) => ({
      p: last.publishedAt ? last.publishedAt.toISOString() : null,
      id: last.id,
    }));
  }

  /** FR-01: opening an item shows its summary or body, publisher, date and source link. */
  async get(id: string) {
    const item = await this.prisma.newsItem.findFirst({
      where: { id, ...visibleNow(new Date()) },
      select: { ...NEWS_LIST_SELECT, body: true },
    });
    // A DRAFT or WITHDRAWN item looks exactly like a missing one (Table 5.2.1: 404).
    if (!item) throw AppException.notFound('News item');
    return item;
  }

  /**
   * Keyset pagination: the rows that come after the last item of the previous page,
   * in the same order as orderBy (dated items newest first, then undated items).
   * id breaks ties when two items have the same publishedAt.
   */
  private afterCursor(after: {
    publishedAt: Date | null;
    id: string;
  }): Prisma.NewsItemWhereInput[] {
    if (after.publishedAt === null) {
      // Already inside the undated group: only undated items with a smaller id remain.
      return [{ publishedAt: null, id: { lt: after.id } }];
    }
    return [
      { publishedAt: { lt: after.publishedAt } },
      { publishedAt: after.publishedAt, id: { lt: after.id } },
      { publishedAt: null }, // the undated group comes after every dated item
    ];
  }

  private parseCursor(cursor: string): {
    publishedAt: Date | null;
    id: string;
  } {
    const c = decodeCursor<NewsCursor>(cursor);
    const publishedAt = c.p === null ? null : new Date(String(c.p));
    if (
      typeof c.id !== 'string' ||
      (publishedAt !== null && Number.isNaN(publishedAt.getTime()))
    ) {
      throw AppException.badRequest('Invalid cursor.', [
        { field: 'cursor', issue: 'INVALID' },
      ]);
    }
    return { publishedAt, id: c.id };
  }
}
