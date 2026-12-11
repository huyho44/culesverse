import { Injectable, Logger } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import {
  EventType,
  MatchStatus,
  PollKind,
  PollStatus,
  Prisma,
} from '@prisma/client';
import { isUniqueViolation } from '../common/errors/prisma-errors.js';
import { PrismaService } from '../prisma/prisma.service.js';
import {
  MOTM_OPEN_MS,
  motmClosesAt,
  motmOptions,
  motmQuestion,
  PREDICTION_LEAD_MS,
  predictionPoll,
  predictionUpdate,
  wantsMotm,
  wantsPrediction,
} from './auto-poll-rules.js';

export interface AutoPollResult {
  predictionsOpened: number;
  predictionsUpdated: number;
  motmOpened: number;
}

const TEAMS = {
  homeTeam: { select: { name: true } },
  awayTeam: { select: { name: true } },
} satisfies Prisma.MatchSelect;

/**
 * The community job (change log D-06): polls that open by themselves, so the Community tab
 * has something new around every match without an administrator.
 * - in the week before a match: "who wins?" (closes at kick-off);
 * - after it: "player of the match" from our lineup (open until 3 days after kick-off).
 * It reads only our database (the match sync fills it), so it never spends provider quota.
 * Running it twice changes nothing: the partial unique index (match_id, kind) allows one
 * poll of each kind per match, and a second insert is ignored.
 */
@Injectable()
export class AutoPollService {
  private readonly logger = new Logger(AutoPollService.name);

  constructor(
    private readonly prisma: PrismaService,
    private readonly config: ConfigService,
  ) {}

  async run(now: Date = new Date()): Promise<AutoPollResult> {
    const clubRef = String(this.config.getOrThrow<number>('FOOTBALL_TEAM_ID'));
    const result: AutoPollResult = {
      predictionsOpened: await this.openPredictions(now),
      predictionsUpdated: await this.updatePredictions(),
      motmOpened: await this.openMotm(clubRef, now),
    };
    if (
      result.predictionsOpened +
      result.predictionsUpdated +
      result.motmOpened
    )
      this.logger.log(`auto polls: ${JSON.stringify(result)}`);
    return result;
  }

  /**
   * Every scheduled match qualifies: the matches table only holds our club's fixtures (the
   * sync imports the fixtures of FOOTBALL_TEAM_ID), and the options name both teams.
   */
  private async openPredictions(now: Date) {
    const matches = await this.prisma.match.findMany({
      where: {
        status: MatchStatus.SCHEDULED,
        kickoffAt: {
          gt: now,
          lte: new Date(now.getTime() + PREDICTION_LEAD_MS),
        },
        polls: { none: { kind: PollKind.MATCH_PREDICTION } },
      },
      select: { id: true, status: true, kickoffAt: true, ...TEAMS },
    });
    let opened = 0;
    for (const m of matches.filter((x) => wantsPrediction(x, now))) {
      const { question, options } = predictionPoll(m);
      if (
        await this.createPoll(
          m.id,
          PollKind.MATCH_PREDICTION,
          question,
          options,
          m.kickoffAt,
        )
      )
        opened++;
    }
    return opened;
  }

  /** Keeps open prediction polls in step with their match (new time, postponed, cancelled). */
  private async updatePredictions() {
    const polls = await this.prisma.poll.findMany({
      where: { kind: PollKind.MATCH_PREDICTION, status: PollStatus.OPEN },
      select: {
        id: true,
        closesAt: true,
        match: { select: { status: true, kickoffAt: true } },
      },
    });
    let updated = 0;
    for (const p of polls) {
      if (!p.match) continue;
      const change = predictionUpdate(p, p.match);
      if (!change) continue;
      await this.prisma.poll.update({
        where: { id: p.id },
        data:
          'close' in change
            ? { status: PollStatus.CLOSED }
            : { closesAt: change.closesAt },
      });
      updated++;
    }
    return updated;
  }

  /** Needs our club's lineup, found by the provider's team id (FOOTBALL_TEAM_ID). */
  private async openMotm(clubRef: string, now: Date) {
    const matches = await this.prisma.match.findMany({
      where: {
        status: MatchStatus.FINISHED,
        kickoffAt: { gt: new Date(now.getTime() - MOTM_OPEN_MS) },
        polls: { none: { kind: PollKind.MATCH_MOTM } },
      },
      select: {
        id: true,
        status: true,
        kickoffAt: true,
        homeScore: true,
        awayScore: true,
        ...TEAMS,
        // Our club's lineup only; a match without it yet is tried again at the next run.
        lineups: {
          where: { team: { providerRef: clubRef } },
          select: {
            players: {
              orderBy: { shirtNumber: 'asc' },
              select: { playerName: true, position: true, isStarter: true },
            },
          },
        },
        events: {
          where: {
            team: { providerRef: clubRef },
            type: { in: [EventType.GOAL, EventType.PENALTY_GOAL] },
          },
          select: { playerName: true, type: true, minute: true },
        },
      },
    });
    let opened = 0;
    for (const m of matches.filter((x) => wantsMotm(x, now))) {
      const options = motmOptions(m.lineups[0]?.players ?? [], m.events);
      if (options.length < 2) continue; // lineup not synced yet
      if (
        await this.createPoll(
          m.id,
          PollKind.MATCH_MOTM,
          motmQuestion(m),
          options,
          motmClosesAt(m.kickoffAt),
        )
      )
        opened++;
    }
    return opened;
  }

  /** An OPEN poll with no creator (made by the system). false if one already exists. */
  private async createPoll(
    matchId: string,
    kind: PollKind,
    question: string,
    options: string[],
    closesAt: Date,
  ) {
    try {
      await this.prisma.poll.create({
        data: {
          matchId,
          kind,
          question,
          status: PollStatus.OPEN,
          closesAt,
          createdById: null,
          options: {
            create: options.map((label, i) => ({ label, sortOrder: i + 1 })),
          },
        },
      });
      return true;
    } catch (err) {
      // Another run got there first (partial unique index on match_id, kind).
      if (isUniqueViolation(err)) return false;
      throw err;
    }
  }
}
