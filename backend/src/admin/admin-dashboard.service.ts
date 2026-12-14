import { Injectable } from '@nestjs/common';
import {
  MatchStatus,
  PollStatus,
  PublishStatus,
  QuizDifficulty,
  ReportStatus,
  UserRole,
  UserStatus,
} from '@prisma/client';
import { toDateOnly, vietnamToday } from '../common/dates.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { AuditService } from './audit.service.js';

const DAY = 24 * 60 * 60 * 1000;
const { DRAFT, PUBLISHED } = PublishStatus;

/**
 * GET /admin/dashboard (A-21): the work waiting in every part of the administration, in one
 * request, so the app's dashboard opens with one round trip. Only counts and dates.
 */
@Injectable()
export class AdminDashboardService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly audit: AuditService,
  ) {}

  async get(now: Date = new Date()) {
    const today = vietnamToday(now);
    const db = this.prisma;
    const [
      newsDrafts,
      newsScheduled,
      storyDrafts,
      storiesUpcoming,
      storyToday,
      historyDrafts,
      highlightDrafts,
      matchesWithoutVideo,
      venueDrafts,
      partiesUpcoming,
      pollDrafts,
      pollsOpen,
      quizByDifficulty,
      quizInactive,
      usersTotal,
      usersSuspended,
      moderators,
      admins,
      pendingReports,
      club,
      lastMatchSync,
      recent,
    ] = await Promise.all([
      db.newsItem.count({ where: { status: DRAFT } }),
      db.newsItem.count({
        where: { status: PUBLISHED, publishedAt: { gt: now } },
      }),
      db.story.count({ where: { status: DRAFT } }),
      db.story.count({
        where: { status: PUBLISHED, publishDate: { gt: today } },
      }),
      // "Today's story" is the newest published story on or before today (Content rules).
      db.story.findFirst({
        where: { status: PUBLISHED, publishDate: { lte: today } },
        orderBy: { publishDate: 'desc' },
        select: { publishDate: true },
      }),
      db.historyEntry.count({ where: { status: DRAFT } }),
      db.highlight.count({ where: { status: DRAFT } }),
      // FR-07: finished matches of the last 30 days that fans cannot watch yet.
      db.match.count({
        where: {
          status: MatchStatus.FINISHED,
          kickoffAt: { gte: new Date(now.getTime() - 30 * DAY), lte: now },
          highlights: { none: { status: PUBLISHED } },
        },
      }),
      db.venue.count({ where: { status: DRAFT } }),
      db.watchParty.count({
        where: { status: PUBLISHED, startsAt: { gt: now } },
      }),
      db.poll.count({ where: { status: PollStatus.DRAFT } }),
      db.poll.count({
        where: {
          status: PollStatus.OPEN,
          OR: [{ closesAt: null }, { closesAt: { gt: now } }],
        },
      }),
      db.quizBankQuestion.groupBy({
        by: ['difficulty'],
        where: { isActive: true },
        _count: { _all: true },
      }),
      db.quizBankQuestion.count({ where: { isActive: false } }),
      db.user.count(),
      db.user.count({ where: { status: UserStatus.SUSPENDED } }),
      db.user.count({ where: { role: UserRole.MODERATOR } }),
      db.user.count({ where: { role: UserRole.ADMIN } }),
      db.report.count({ where: { status: ReportStatus.PENDING } }),
      db.clubProfile.findFirst({ select: { clubSyncedAt: true } }),
      db.match.aggregate({ _max: { lastSyncedAt: true } }),
      this.audit.list({ limit: 5 }),
    ]);

    const activeQuiz = Object.fromEntries(
      Object.values(QuizDifficulty).map((d) => [
        d,
        quizByDifficulty.find((g) => g.difficulty === d)?._count._all ?? 0,
      ]),
    ) as Record<QuizDifficulty, number>;

    return {
      news: { drafts: newsDrafts, scheduled: newsScheduled },
      stories: {
        drafts: storyDrafts,
        upcoming: storiesUpcoming,
        // The day of the story fans see today; null = the Daily story card is empty.
        shownToday: storyToday ? toDateOnly(storyToday.publishDate) : null,
      },
      history: { drafts: historyDrafts },
      highlights: { drafts: highlightDrafts, matchesWithoutVideo },
      venues: { drafts: venueDrafts, upcomingWatchParties: partiesUpcoming },
      polls: { drafts: pollDrafts, open: pollsOpen },
      // The daily quiz needs 2 easy, 2 medium and 1 hard question (A-13).
      quiz: { active: activeQuiz, inactive: quizInactive },
      users: {
        total: usersTotal,
        suspended: usersSuspended,
        moderators,
        admins,
      },
      pendingReports,
      sync: {
        matchesSyncedAt: lastMatchSync._max.lastSyncedAt,
        clubSyncedAt: club?.clubSyncedAt ?? null,
      },
      recentActivity: recent.items,
    };
  }
}
