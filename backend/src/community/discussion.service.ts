import { Injectable } from '@nestjs/common';
import { Prisma, UgcStatus } from '@prisma/client';
import { AppException } from '../common/errors/app.exception.js';
import {
  decodeCursor,
  PaginationQueryDto,
  toPage,
} from '../common/pagination/pagination.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { toThreadDto } from './comment.mapper.js';
import { DiscussionListQueryDto } from './dto/comment.dto.js';

export const COMMENT_SELECT = {
  id: true,
  discussionId: true,
  parentId: true,
  content: true,
  status: true,
  createdAt: true,
  updatedAt: true,
  user: { select: { id: true, displayName: true } },
} satisfies Prisma.CommentSelect;

/** Cursor of both lists here: createdAt (ISO string) and id. */
type TimeCursor = { c: string; id: string };

@Injectable()
export class DiscussionService {
  constructor(private readonly prisma: PrismaService) {}

  /** FR-20: topic discussions, newest first, with the number of visible comments. */
  async list(query: DiscussionListQueryDto) {
    const after = query.cursor ? parseTimeCursor(query.cursor) : undefined;
    const rows = await this.prisma.discussion.findMany({
      where: {
        type: query.type,
        ...(after && {
          OR: [
            { createdAt: { lt: after.createdAt } },
            { createdAt: after.createdAt, id: { lt: after.id } },
          ],
        }),
      },
      orderBy: [{ createdAt: 'desc' }, { id: 'desc' }],
      take: query.limit + 1,
      select: {
        id: true,
        type: true,
        title: true,
        isOpen: true,
        matchId: true,
        createdAt: true,
        _count: {
          select: { comments: { where: { status: UgcStatus.VISIBLE } } },
        },
      },
    });
    const page = toPage(rows, query.limit, (last) => ({
      c: last.createdAt.toISOString(),
      id: last.id,
    }));
    return {
      items: page.items.map(({ _count, ...d }) => ({
        ...d,
        commentCount: _count.comments,
      })),
      nextCursor: page.nextCursor,
    };
  }

  /**
   * FR-17 / FR-20: comments oldest first, replies nested under their parent.
   * The page is made of top-level comments; each one carries all its visible replies.
   * "discussion" is sent with the list so the app knows the title and whether it can post.
   */
  async comments(discussionId: string, query: PaginationQueryDto) {
    const discussion = await this.prisma.discussion.findUnique({
      where: { id: discussionId },
      select: {
        id: true,
        type: true,
        title: true,
        isOpen: true,
        matchId: true,
      },
    });
    if (!discussion) throw AppException.notFound('Discussion');

    const after = query.cursor ? parseTimeCursor(query.cursor) : undefined;
    const rows = await this.prisma.comment.findMany({
      where: {
        discussionId,
        parentId: null,
        // A removed comment stays in the list only to hold its visible replies together.
        OR: [
          { status: UgcStatus.VISIBLE },
          { replies: { some: { status: UgcStatus.VISIBLE } } },
        ],
        ...(after && {
          AND: {
            OR: [
              { createdAt: { gt: after.createdAt } },
              { createdAt: after.createdAt, id: { gt: after.id } },
            ],
          },
        }),
      },
      orderBy: [{ createdAt: 'asc' }, { id: 'asc' }],
      take: query.limit + 1,
      select: {
        ...COMMENT_SELECT,
        replies: {
          orderBy: [{ createdAt: 'asc' }, { id: 'asc' }],
          select: COMMENT_SELECT,
        },
      },
    });

    const page = toPage(rows, query.limit, (last) => ({
      c: last.createdAt.toISOString(),
      id: last.id,
    }));
    return {
      discussion,
      items: page.items.map(toThreadDto),
      nextCursor: page.nextCursor,
    };
  }
}

function parseTimeCursor(cursor: string): { createdAt: Date; id: string } {
  const c = decodeCursor<TimeCursor>(cursor);
  const createdAt = new Date(String(c.c));
  if (typeof c.id !== 'string' || Number.isNaN(createdAt.getTime())) {
    throw AppException.badRequest('Invalid cursor.', [
      { field: 'cursor', issue: 'INVALID' },
    ]);
  }
  return { createdAt, id: c.id };
}
