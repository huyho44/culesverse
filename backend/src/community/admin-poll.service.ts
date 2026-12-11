import { Injectable } from '@nestjs/common';
import { PollStatus, Prisma } from '@prisma/client';
import {
  assertNotEmpty,
  missingReference,
} from '../common/admin/admin-helpers.js';
import { afterCreatedAt, createdAtCursor } from '../common/admin/admin-list.js';
import { AppException } from '../common/errors/app.exception.js';
import { ErrorCode } from '../common/errors/error-codes.js';
import { toPage } from '../common/pagination/pagination.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { pollChangeError } from './admin-poll-rules.js';
import {
  AdminPollListQueryDto,
  CreatePollDto,
  UpdatePollDto,
} from './dto/admin-poll.dto.js';
import { effectivePollStatus } from './poll.mapper.js';
import { statusFilter } from './poll.service.js';

/** The admin view shows the counts at any time (the public view hides them before voting). */
const ADMIN_POLL_SELECT = {
  id: true,
  question: true,
  status: true,
  closesAt: true,
  kind: true, // A-13: MATCH_* polls were opened by the community job
  matchId: true,
  createdAt: true,
  options: {
    orderBy: { sortOrder: 'asc' },
    select: { id: true, label: true, sortOrder: true, voteCount: true },
  },
} satisfies Prisma.PollSelect;

type AdminPollRow = Prisma.PollGetPayload<{ select: typeof ADMIN_POLL_SELECT }>;

const toAdminView = (p: AdminPollRow) => ({
  ...p,
  status: effectivePollStatus(p.status, p.closesAt),
});

const optionsInput = (labels: string[]) =>
  labels.map((label, i) => ({ label, sortOrder: i + 1 }));

/** FR-27: polls. Created as DRAFT, then opened and closed with PATCH {"status"}. */
@Injectable()
export class AdminPollService {
  constructor(private readonly prisma: PrismaService) {}

  /**
   * GET /admin/polls?status=: newest first, drafts included, with vote counts.
   * OPEN and CLOSED use the effective status, like GET /polls (an expired OPEN poll is CLOSED).
   */
  async list(query: AdminPollListQueryDto) {
    const byStatus: Prisma.PollWhereInput =
      query.status === undefined
        ? {}
        : query.status === PollStatus.DRAFT
          ? { status: PollStatus.DRAFT }
          : statusFilter(query.status, new Date());
    const rows = await this.prisma.poll.findMany({
      where: { AND: [byStatus, afterCreatedAt(query.cursor)] },
      orderBy: [{ createdAt: 'desc' }, { id: 'desc' }],
      take: query.limit + 1,
      select: ADMIN_POLL_SELECT,
    });
    const page = toPage(rows, query.limit, createdAtCursor);
    return { items: page.items.map(toAdminView), nextCursor: page.nextCursor };
  }

  async create(adminId: string, dto: CreatePollDto) {
    await this.ensureMatch(dto.matchId);
    assertFutureClose(dto.closesAt);
    const { options, ...fields } = dto;
    const poll = await this.prisma.poll.create({
      data: {
        ...fields,
        status: PollStatus.DRAFT,
        createdById: adminId,
        options: { create: optionsInput(options) },
      },
      select: ADMIN_POLL_SELECT,
    });
    return toAdminView(poll);
  }

  async update(id: string, dto: UpdatePollDto) {
    assertNotEmpty(dto);
    const { options, status, ...fields } = dto;

    return this.prisma.$transaction(async (tx) => {
      const poll = await tx.poll.findUnique({
        where: { id },
        select: { status: true, closesAt: true },
      });
      if (!poll) throw AppException.notFound('Poll');

      const error = pollChangeError(
        effectivePollStatus(poll.status, poll.closesAt),
        {
          status,
          changesOptions: options !== undefined,
        },
      );
      if (error) throw AppException.conflict(ErrorCode.CONFLICT, error);

      await this.ensureMatch(fields.matchId);
      assertFutureClose(fields.closesAt);

      if (options) {
        // Only reachable for a draft, which has no votes yet: replace the options.
        await tx.pollOption.deleteMany({ where: { pollId: id } });
        await tx.pollOption.createMany({
          data: optionsInput(options).map((o) => ({ ...o, pollId: id })),
        });
      }
      const updated = await tx.poll.update({
        where: { id },
        data: { ...fields, status },
        select: ADMIN_POLL_SELECT,
      });
      return toAdminView(updated);
    });
  }

  private async ensureMatch(matchId: string | null | undefined) {
    if (
      matchId &&
      (await this.prisma.match.count({ where: { id: matchId } })) === 0
    ) {
      throw missingReference('matchId', 'match');
    }
  }
}

/** A closing time in the past would close the poll immediately. */
function assertFutureClose(closesAt: Date | null | undefined) {
  if (closesAt && closesAt.getTime() <= Date.now()) {
    throw AppException.badRequest('closesAt must be in the future.', [
      { field: 'closesAt', issue: 'MUST_BE_FUTURE' },
    ]);
  }
}
