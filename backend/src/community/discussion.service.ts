import { Injectable } from '@nestjs/common';
import { DiscussionType, MatchStatus, Prisma, UgcStatus } from '@prisma/client';
import { AUTHOR_SELECT } from '../common/author.js';
import { AppException } from '../common/errors/app.exception.js';
import {
  decodeCursor,
  encodeCursor,
  PaginationQueryDto,
  toPage,
} from '../common/pagination/pagination.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { toThreadDto } from './comment.mapper.js';
import {
  excerpt,
  MATCH_THREAD_HORIZON_MS,
  orderMatchThreads,
  orderTopics,
  parseOffsetCursor,
} from './community-feed-rules.js';
import { DiscussionListQueryDto } from './dto/comment.dto.js';
import {
  CLUB_STADIUM_SELECT,
  MATCH_CARD_SELECT,
  toMatchCard,
} from './match-cards.js';

export const COMMENT_SELECT = {
  id: true,
  discussionId: true,
  parentId: true,
  content: true,
  status: true,
  createdAt: true,
  updatedAt: true,
  user: AUTHOR_SELECT,
} satisfies Prisma.CommentSelect;

/** Cursor of the comment list: createdAt (ISO string) and id. */
type TimeCursor = { c: string; id: string };

@Injectable()
export class DiscussionService {
  constructor(private readonly prisma: PrismaService) {}

  /**
   * GET /discussions?type=MATCH|TOPIC (FR-17, FR-20, change log A-13). Each item has its number
   * of visible comments, the newest visible comment (latestComment) and, for a match thread,
   * the match card (teams, crests, competition logo, score, backgroundUrl).
   * Order: see orderMatchThreads / orderTopics. The cursor is a position ({ o }).
   */
  async list(query: DiscussionListQueryDto, now: Date = new Date()) {
    const ordered =
      query.type === DiscussionType.MATCH
        ? await this.matchThreadOrder(now)
        : await this.topicOrder();
    const offset = parseOffsetCursor(query.cursor);
    const ids = ordered.slice(offset, offset + query.limit);
    const nextCursor =
      offset + query.limit < ordered.length
        ? encodeCursor({ o: offset + query.limit })
        : null;

    const [rows, club] = await Promise.all([
      this.prisma.discussion.findMany({
        where: { id: { in: ids } },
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
          comments: {
            where: { status: UgcStatus.VISIBLE },
            orderBy: [{ createdAt: 'desc' }, { id: 'desc' }],
            take: 1,
            select: {
              content: true,
              createdAt: true,
              user: { select: { displayName: true } },
            },
          },
          match: { select: MATCH_CARD_SELECT },
        },
      }),
      this.prisma.clubProfile.findUnique({
        where: { id: 1 },
        select: CLUB_STADIUM_SELECT,
      }),
    ]);
    const byId = new Map(rows.map((r) => [r.id, r]));

    return {
      items: ids
        .map((id) => byId.get(id))
        .filter((r) => r !== undefined)
        .map(({ _count, comments, match, ...d }) => {
          const latest = comments[0] ?? null;
          return {
            ...d,
            commentCount: _count.comments,
            lastCommentAt: latest?.createdAt ?? null,
            latestComment: latest && {
              authorName: latest.user.displayName,
              excerpt: excerpt(latest.content),
              createdAt: latest.createdAt,
            },
            match: match ? toMatchCard(match, club) : null,
          };
        }),
      nextCursor,
    };
  }

  private async matchThreadOrder(now: Date) {
    const rows = await this.prisma.discussion.findMany({
      where: {
        type: DiscussionType.MATCH,
        match: {
          OR: [
            { status: MatchStatus.LIVE },
            {
              kickoffAt: {
                lte: new Date(now.getTime() + MATCH_THREAD_HORIZON_MS),
              },
            },
          ],
        },
      },
      select: {
        id: true,
        match: { select: { status: true, kickoffAt: true } },
      },
    });
    return orderMatchThreads(rows, now);
  }

  private async topicOrder() {
    const [topics, last] = await Promise.all([
      this.prisma.discussion.findMany({
        where: { type: DiscussionType.TOPIC },
        select: { id: true, createdAt: true },
      }),
      this.prisma.comment.groupBy({
        by: ['discussionId'],
        where: {
          status: UgcStatus.VISIBLE,
          discussion: { type: DiscussionType.TOPIC },
        },
        _max: { createdAt: true },
      }),
    ]);
    const lastAt = new Map(last.map((l) => [l.discussionId, l._max.createdAt]));
    return orderTopics(
      topics.map((t) => ({ ...t, lastCommentAt: lastAt.get(t.id) ?? null })),
    );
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
