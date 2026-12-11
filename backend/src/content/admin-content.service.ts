import { Injectable } from '@nestjs/common';
import { PublishStatus } from '@prisma/client';
import {
  fieldsOf,
  assertNotEmpty,
  dateOnly,
  publishedAtFor,
} from '../common/admin/admin-helpers.js';
import {
  AdminListQueryDto,
  afterCreatedAt,
  createdAtCursor,
  decodeAdminCursor,
} from '../common/admin/admin-list.js';
import { AppException } from '../common/errors/app.exception.js';
import { toPage } from '../common/pagination/pagination.js';
import { PrismaService } from '../prisma/prisma.service.js';
import {
  CreateHistoryDto,
  CreateNewsDto,
  CreateStoryDto,
  UpdateHistoryDto,
  UpdateNewsDto,
  UpdateStoryDto,
} from './dto/admin-content.dto.js';

/**
 * FR-25 (news, history) and FR-27 (stories; the daily quiz question bank is in the Community
 * module since change log A-13, admin-quiz-bank.service.ts). Only administrators reach this
 * service (RolesGuard). New items start as DRAFT; PATCH {"status"} publishes or withdraws them.
 * Nothing is ever deleted: withdrawing removes an item from public browsing.
 */
@Injectable()
export class AdminContentService {
  constructor(private readonly prisma: PrismaService) {}

  // ----- News -----

  /** GET /admin/news: every status, newest first. */
  async listNews(query: AdminListQueryDto) {
    const rows = await this.prisma.newsItem.findMany({
      where: { status: query.status, ...afterCreatedAt(query.cursor) },
      orderBy: [{ createdAt: 'desc' }, { id: 'desc' }],
      take: query.limit + 1,
    });
    return toPage(rows, query.limit, createdAtCursor);
  }

  createNews(adminId: string, dto: CreateNewsDto) {
    return this.prisma.newsItem.create({
      data: {
        ...fieldsOf(dto),
        status: PublishStatus.DRAFT,
        createdById: adminId,
      },
    });
  }

  async updateNews(id: string, dto: UpdateNewsDto) {
    assertNotEmpty(dto);
    const current = await this.prisma.newsItem.findUnique({
      where: { id },
      select: { publishedAt: true },
    });
    if (!current) throw AppException.notFound('News item');
    return this.prisma.newsItem.update({
      where: { id },
      data: {
        ...fieldsOf(dto),
        publishedAt: publishedAtFor(
          dto.status,
          current.publishedAt,
          dto.publishedAt,
        ),
      },
    });
  }

  // ----- History -----

  /** GET /admin/history: every status, newest first. */
  async listHistory(query: AdminListQueryDto) {
    const rows = await this.prisma.historyEntry.findMany({
      where: { status: query.status, ...afterCreatedAt(query.cursor) },
      orderBy: [{ createdAt: 'desc' }, { id: 'desc' }],
      take: query.limit + 1,
    });
    const page = toPage(rows, query.limit, createdAtCursor);
    return {
      items: page.items.map(toHistoryView),
      nextCursor: page.nextCursor,
    };
  }

  createHistory(adminId: string, dto: CreateHistoryDto) {
    return this.prisma.historyEntry
      .create({
        data: {
          ...fieldsOf(dto),
          eventDate: dateOnly(dto.eventDate),
          status: PublishStatus.DRAFT,
          createdById: adminId,
        },
      })
      .then(toHistoryView);
  }

  async updateHistory(id: string, dto: UpdateHistoryDto) {
    assertNotEmpty(dto);
    await this.ensureExists(
      this.prisma.historyEntry.count({ where: { id } }),
      'History entry',
    );
    return this.prisma.historyEntry
      .update({
        where: { id },
        data: { ...fieldsOf(dto), eventDate: dateOnly(dto.eventDate) },
      })
      .then(toHistoryView);
  }

  // ----- Stories (FR-27) -----

  /**
   * GET /admin/stories: stories have no createdAt, so they are ordered by their day,
   * latest first (future drafts on top), then id. Cursor: { d: "YYYY-MM-DD", id }.
   */
  async listStories(query: AdminListQueryDto) {
    const after = query.cursor
      ? decodeAdminCursor<{ d: string; id: string }>(
          query.cursor,
          (c) =>
            typeof c.id === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(String(c.d)),
        )
      : undefined;
    const rows = await this.prisma.story.findMany({
      where: {
        status: query.status,
        ...(after && {
          OR: [
            { publishDate: { lt: dateOnly(after.d) } },
            { publishDate: dateOnly(after.d), id: { lt: after.id } },
          ],
        }),
      },
      orderBy: [{ publishDate: 'desc' }, { id: 'desc' }],
      take: query.limit + 1,
    });
    const page = toPage(rows, query.limit, (last) => ({
      d: last.publishDate.toISOString().slice(0, 10),
      id: last.id,
    }));
    return { items: page.items.map(toStoryView), nextCursor: page.nextCursor };
  }

  async createStory(adminId: string, dto: CreateStoryDto) {
    const { publishDate, ...fields } = dto;
    return this.prisma.story
      .create({
        data: {
          ...fields,
          publishDate: dateOnly(publishDate),
          status: PublishStatus.DRAFT,
          createdById: adminId,
        },
      })
      .then(toStoryView);
  }

  async updateStory(id: string, dto: UpdateStoryDto) {
    assertNotEmpty(dto);
    const { publishDate, ...fields } = dto;
    await this.ensureExists(
      this.prisma.story.count({ where: { id } }),
      'Story',
    );
    return this.prisma.story
      .update({
        where: { id },
        data: { ...fields, publishDate: dateOnly(publishDate) ?? undefined },
      })
      .then(toStoryView);
  }

  private async ensureExists(count: Promise<number>, what: string) {
    if ((await count) === 0) throw AppException.notFound(what);
  }
}

/** DATE columns are returned as "YYYY-MM-DD", like in the public API. */
function toHistoryView<T extends { eventDate: Date | null }>(entry: T) {
  return {
    ...entry,
    eventDate: entry.eventDate?.toISOString().slice(0, 10) ?? null,
  };
}

function toStoryView<T extends { publishDate: Date }>(story: T) {
  return {
    ...story,
    publishDate: story.publishDate.toISOString().slice(0, 10),
  };
}
