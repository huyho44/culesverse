import {
  DiscussionType,
  MatchStatus,
  PollStatus,
  PublishStatus,
  UgcStatus,
  UserRole,
} from '@prisma/client';
import bcrypt from 'bcryptjs';
import { randomUUID } from 'node:crypto';
import { TokenService } from '../../src/identity/token.service.js';
import { PrismaService } from '../../src/prisma/prisma.service.js';
import type { TestApp } from './app.js';

export const PASSWORD = 'Visca1899!';
const HOUR = 60 * 60 * 1000;
export const hoursFromNow = (h: number) => new Date(Date.now() + h * HOUR);

/**
 * Creates the rows a test needs, directly through Prisma, with sensible defaults.
 * Users get a real access token from TokenService (no HTTP sign-in, no 12-round bcrypt),
 * so each test stays fast; identity.e2e-spec.ts still signs in through the real route.
 */
export class Factory {
  private readonly prisma: PrismaService;
  private readonly tokens: TokenService;
  /** bcrypt with 4 rounds: valid for bcrypt.compare, ~100x faster than the app's 12 rounds. */
  private readonly hash = bcrypt.hash(PASSWORD, 4);
  private n = 0;

  constructor(app: TestApp) {
    this.prisma = app.get(PrismaService);
    this.tokens = app.get(TokenService);
  }

  private next() {
    return ++this.n;
  }

  async user(role: UserRole = UserRole.USER, displayName?: string) {
    const i = this.next();
    const user = await this.prisma.user.create({
      data: {
        email: `user${i}@test.local`,
        passwordHash: await this.hash,
        displayName: displayName ?? `User ${i}`,
        role,
      },
    });
    const { accessToken } = await this.tokens.issue(user);
    return { ...user, token: accessToken };
  }

  async match(
    opts: {
      status?: MatchStatus;
      kickoffAt?: Date;
      homeScore?: number | null;
      awayScore?: number | null;
      hasStandings?: boolean;
    } = {},
  ) {
    const i = this.next();
    const competition = await this.prisma.competition.create({
      data: {
        providerRef: `c${i}`,
        name: `Competition ${i}`,
        season: '2024',
        hasStandings: opts.hasStandings ?? true,
      },
    });
    const [home, away] = await Promise.all(
      ['Home', 'Away'].map((side) =>
        this.prisma.team.create({
          data: { providerRef: `t${i}${side}`, name: `${side} ${i}` },
        }),
      ),
    );
    const match = await this.prisma.match.create({
      data: {
        providerRef: `m${i}`,
        competitionId: competition.id,
        homeTeamId: home.id,
        awayTeamId: away.id,
        kickoffAt: opts.kickoffAt ?? hoursFromNow(48),
        status: opts.status ?? MatchStatus.SCHEDULED,
        homeScore: opts.homeScore ?? null,
        awayScore: opts.awayScore ?? null,
        lastSyncedAt: new Date(),
        discussion: {
          create: {
            type: DiscussionType.MATCH,
            title: `Home ${i} vs Away ${i}`,
          },
        },
      },
      include: { discussion: true },
    });
    return {
      ...match,
      competition,
      home,
      away,
      discussionId: match.discussion!.id,
    };
  }

  venue(
    createdById: string,
    city = 'Ho Chi Minh City',
    status: PublishStatus = PublishStatus.PUBLISHED,
  ) {
    const i = this.next();
    return this.prisma.venue.create({
      data: {
        name: `Venue ${String(i).padStart(3, '0')}`,
        address: `${i} Test street`,
        city,
        latitude: 10.77,
        longitude: 106.7,
        status,
        createdById,
      },
    });
  }

  watchParty(
    createdById: string,
    venueId: string,
    matchId: string,
    opts: { startsAt?: Date; status?: PublishStatus } = {},
  ) {
    return this.prisma.watchParty.create({
      data: {
        venueId,
        matchId,
        title: `Party ${this.next()}`,
        startsAt: opts.startsAt ?? hoursFromNow(24),
        status: opts.status ?? PublishStatus.PUBLISHED,
        createdById,
      },
    });
  }

  comment(
    discussionId: string,
    userId: string,
    content: string,
    status: UgcStatus = UgcStatus.VISIBLE,
  ) {
    return this.prisma.comment.create({
      data: {
        discussionId,
        userId,
        content,
        status,
        clientRequestId: randomUUID(),
      },
    });
  }

  poll(createdById: string, status: PollStatus, labels = ['A', 'B']) {
    return this.prisma.poll.create({
      data: {
        question: `Poll ${this.next()}?`,
        status,
        createdById,
        options: {
          create: labels.map((label, i) => ({ label, sortOrder: i + 1 })),
        },
      },
      include: { options: { orderBy: { sortOrder: 'asc' } } },
    });
  }

  get db() {
    return this.prisma;
  }
}
