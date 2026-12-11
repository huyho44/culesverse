import { Injectable } from '@nestjs/common';
import { PollStatus, Prisma } from '@prisma/client';
import { AppException } from '../common/errors/app.exception.js';
import { ErrorCode } from '../common/errors/error-codes.js';
import { isUniqueViolation } from '../common/errors/prisma-errors.js';
import { decodeCursor, toPage } from '../common/pagination/pagination.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { PollListQueryDto, VoteDto } from './dto/poll.dto.js';
import {
  CLUB_STADIUM_SELECT,
  ClubStadium,
  MATCH_CARD_SELECT,
  MatchCardRow,
  toMatchCard,
} from './match-cards.js';
import { effectivePollStatus, PollRow, toPollDto } from './poll.mapper.js';

const POLL_SELECT = {
  id: true,
  question: true,
  status: true,
  closesAt: true,
  kind: true,
  matchId: true,
  createdAt: true,
  // A-13: the match card (crests, competition logo, background) for polls about a match
  match: { select: MATCH_CARD_SELECT },
  options: {
    orderBy: { sortOrder: 'asc' },
    select: { id: true, label: true, voteCount: true },
  },
} satisfies Prisma.PollSelect;

/** Poll list cursor: createdAt (ISO string) and id. */
type PollCursor = { c: string; id: string };

/** The status filter of GET /polls, using the effective status (see effectivePollStatus). */
export function statusFilter(
  status: PollListQueryDto['status'],
  now: Date,
): Prisma.PollWhereInput {
  const open: Prisma.PollWhereInput = {
    status: PollStatus.OPEN,
    OR: [{ closesAt: null }, { closesAt: { gt: now } }],
  };
  const closed: Prisma.PollWhereInput = {
    OR: [
      { status: PollStatus.CLOSED },
      { status: PollStatus.OPEN, closesAt: { lte: now } },
    ],
  };
  if (status === 'OPEN') return open;
  if (status === 'CLOSED') return closed;
  return { status: { in: [PollStatus.OPEN, PollStatus.CLOSED] } }; // never DRAFT
}

/** FR-21: fan polls. One vote per user per poll (primary key (poll_id, user_id)). */
@Injectable()
export class PollService {
  constructor(private readonly prisma: PrismaService) {}

  /** Newest first. "myVote" and the visibility of results depend on the caller. */
  async list(query: PollListQueryDto, userId?: string) {
    const now = new Date();
    const after = query.cursor ? this.parseCursor(query.cursor) : undefined;

    const rows = await this.prisma.poll.findMany({
      where: {
        AND: [
          statusFilter(query.status, now),
          after
            ? {
                OR: [
                  { createdAt: { lt: after.createdAt } },
                  { createdAt: after.createdAt, id: { lt: after.id } },
                ],
              }
            : {},
        ],
      },
      orderBy: [{ createdAt: 'desc' }, { id: 'desc' }],
      take: query.limit + 1,
      select: POLL_SELECT,
    });
    const page = toPage(rows, query.limit, (last) => ({
      c: last.createdAt.toISOString(),
      id: last.id,
    }));

    // One query for the caller's votes on this page, instead of one per poll.
    const myVotes = new Map<string, string>();
    if (userId && page.items.length > 0) {
      const votes = await this.prisma.pollVote.findMany({
        where: { userId, pollId: { in: page.items.map((p) => p.id) } },
        select: { pollId: true, optionId: true },
      });
      for (const v of votes) myVotes.set(v.pollId, v.optionId);
    }

    const club = await this.club();
    return {
      items: page.items.map((p) =>
        withMatch(p, toPollDto(p, myVotes.get(p.id) ?? null, now), club),
      ),
      nextCursor: page.nextCursor,
    };
  }

  /**
   * Records the caller's vote and increments the option's counter in one transaction
   * (Section 5.1.3). A second vote is refused with 409 ALREADY_VOTED, so the totals never change twice.
   */
  async vote(pollId: string, userId: string, dto: VoteDto) {
    return this.prisma.$transaction(async (tx) => {
      const poll = await tx.poll.findUnique({
        where: { id: pollId },
        select: {
          status: true,
          closesAt: true,
          options: { select: { id: true } },
        },
      });
      if (!poll || poll.status === PollStatus.DRAFT)
        throw AppException.notFound('Poll');
      if (
        effectivePollStatus(poll.status, poll.closesAt) === PollStatus.CLOSED
      ) {
        throw AppException.conflict(
          ErrorCode.POLL_CLOSED,
          'This poll is closed.',
        );
      }
      if (!poll.options.some((o) => o.id === dto.optionId)) {
        throw AppException.badRequest(
          'The option does not belong to this poll.',
          [{ field: 'optionId', issue: 'INVALID_OPTION' }],
        );
      }

      try {
        await tx.pollVote.create({
          data: { pollId, optionId: dto.optionId, userId },
        });
      } catch (err) {
        if (isUniqueViolation(err)) {
          throw AppException.conflict(
            ErrorCode.ALREADY_VOTED,
            'You have already voted in this poll.',
          );
        }
        throw err;
      }
      await tx.pollOption.update({
        where: { id: dto.optionId },
        data: { voteCount: { increment: 1 } },
      });

      const updated = await tx.poll.findUniqueOrThrow({
        where: { id: pollId },
        select: POLL_SELECT,
      });
      const club = updated.match ? await this.club() : null;
      return withMatch(updated, toPollDto(updated, dto.optionId), club);
    });
  }

  private club() {
    return this.prisma.clubProfile.findUnique({
      where: { id: 1 },
      select: CLUB_STADIUM_SELECT,
    });
  }

  private parseCursor(cursor: string): { createdAt: Date; id: string } {
    const c = decodeCursor<PollCursor>(cursor);
    const createdAt = new Date(String(c.c));
    if (typeof c.id !== 'string' || Number.isNaN(createdAt.getTime())) {
      throw AppException.badRequest('Invalid cursor.', [
        { field: 'cursor', issue: 'INVALID' },
      ]);
    }
    return { createdAt, id: c.id };
  }
}

function withMatch(
  row: PollRow & { match: MatchCardRow | null },
  dto: ReturnType<typeof toPollDto>,
  club: ClubStadium | null,
) {
  return { ...dto, match: row.match ? toMatchCard(row.match, club) : null };
}
