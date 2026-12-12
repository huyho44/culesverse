import { Injectable } from '@nestjs/common';
import { MatchStatus, Prisma, PublishStatus } from '@prisma/client';
import { AppException } from '../common/errors/app.exception.js';
import { decodeCursor, toPage } from '../common/pagination/pagination.js';
import { PrismaService } from '../prisma/prisma.service.js';
import {
  MatchListQueryDto,
  MatchListStatus,
} from './dto/match-list-query.dto.js';
import {
  goalsBySide,
  MATCH_SUMMARY_SELECT,
  toMatchSummary,
  toScore,
} from './match.mapper.js';

/**
 * Which stored statuses belong to each tab, and in which order the tab is sorted (C-02).
 * POSTPONED still has to be played, so it is "upcoming"; CANCELLED will not be played,
 * so it is listed with the completed matches (with a null score).
 */
const LIST_FILTERS: Record<
  MatchListStatus,
  { statuses: MatchStatus[]; order: Prisma.SortOrder }
> = {
  upcoming: {
    statuses: [MatchStatus.SCHEDULED, MatchStatus.POSTPONED],
    order: 'asc',
  },
  live: { statuses: [MatchStatus.LIVE], order: 'asc' },
  completed: {
    statuses: [MatchStatus.FINISHED, MatchStatus.CANCELLED],
    order: 'desc',
  },
};

/** Published highlights of a match: the list shows which matches have a video, the page how many. */
const HIGHLIGHT_COUNT = {
  highlights: { where: { status: PublishStatus.PUBLISHED } },
} satisfies Prisma.MatchCountOutputTypeSelect;

/** What is inside a match cursor: the last item's kickoffAt (ISO string) and id. */
type MatchCursor = { k: string; id: string };

@Injectable()
export class MatchService {
  constructor(private readonly prisma: PrismaService) {}

  /** FR-04, contract C-02. An empty tab is a normal 200 with "items": []. */
  async list(query: MatchListQueryDto) {
    const { statuses, order } = LIST_FILTERS[query.status];
    const after = query.cursor ? this.parseCursor(query.cursor) : undefined;
    // "After the cursor" means later kickoffs for an ascending tab, earlier ones for a descending tab.
    const beyond = order === 'asc' ? 'gt' : 'lt';

    const rows = await this.prisma.match.findMany({
      where: {
        status: { in: statuses },
        competitionId: query.competitionId, // undefined = all competitions
        ...(after && {
          OR: [
            { kickoffAt: { [beyond]: after.kickoffAt } },
            { kickoffAt: after.kickoffAt, id: { [beyond]: after.id } },
          ],
        }),
      },
      orderBy: [{ kickoffAt: order }, { id: order }],
      take: query.limit + 1,
      select: { ...MATCH_SUMMARY_SELECT, _count: { select: HIGHLIGHT_COUNT } },
    });

    const page = toPage(rows, query.limit, (last) => ({
      k: last.kickoffAt.toISOString(),
      id: last.id,
    }));
    return {
      items: page.items.map((m) => ({
        ...toMatchSummary(m),
        highlightCount: m._count.highlights,
      })),
      nextCursor: page.nextCursor,
    };
  }

  /**
   * FR-05. The detail page also needs entry points to the other sections:
   * the discussion id, the number of published highlights, and the number of watch parties
   * that GET /watch-parties?matchId= would list (upcoming, published, at a published venue).
   * D-05: the scorers of each team, for the match header.
   */
  async get(id: string) {
    const match = await this.prisma.match.findUnique({
      where: { id },
      select: {
        ...MATCH_SUMMARY_SELECT,
        stadium: true,
        homeTeamId: true,
        discussion: { select: { id: true } },
        events: {
          select: {
            teamId: true,
            minute: true,
            extraMinute: true,
            type: true,
            playerName: true,
          },
        },
        _count: {
          select: {
            ...HIGHLIGHT_COUNT,
            watchParties: {
              where: {
                status: PublishStatus.PUBLISHED,
                startsAt: { gt: new Date() },
                venue: { status: PublishStatus.PUBLISHED },
              },
            },
          },
        },
      },
    });
    if (!match) throw AppException.notFound('Match');

    return {
      ...toMatchSummary(match),
      stadium: match.stadium,
      goals: goalsBySide(
        match.events,
        match.homeTeamId,
        toScore(match.homeScore, match.awayScore),
      ),
      discussionId: match.discussion?.id ?? null,
      highlightCount: match._count.highlights,
      watchPartyCount: match._count.watchParties,
    };
  }

  private parseCursor(cursor: string): { kickoffAt: Date; id: string } {
    const c = decodeCursor<MatchCursor>(cursor);
    const kickoffAt = new Date(String(c.k));
    if (typeof c.id !== 'string' || Number.isNaN(kickoffAt.getTime())) {
      throw AppException.badRequest('Invalid cursor.', [
        { field: 'cursor', issue: 'INVALID' },
      ]);
    }
    return { kickoffAt, id: c.id };
  }
}
