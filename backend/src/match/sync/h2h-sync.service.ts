import { Inject, Injectable, Logger } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { MatchStatus } from '@prisma/client';
import { PrismaService } from '../../prisma/prisma.service.js';
import {
  FOOTBALL_PROVIDER,
  ProviderError,
  type FootballProvider,
} from './football-provider.js';
import { SyncAlreadyRunningError, upsertTeam } from './match-sync.service.js';
import { h2hDue } from './sync-rules.js';

/** How many earlier meetings are kept per opponent (the H2H tab lists up to 10). */
export const H2H_MEETINGS = 10;

export interface H2hSyncResult {
  /** Clubs FC Barcelona meets this season. */
  opponents: number;
  /** Opponents whose meetings had to be fetched (see h2hDue). */
  due: number;
  synced: number;
  /** Set when the provider refused a request; the others stay due for the next run. */
  stoppedBy: string | null;
}

/** One opponent of this season, as the job sees it. */
interface Opponent {
  id: string;
  ref: string;
  h2hSyncedAt: Date | null;
  lastMeetingAt: Date | null;
}

/**
 * Head-to-head sync (change log D-05): the last 10 meetings between FC Barcelona and every
 * club it plays this season, stored in head_to_head_matches for the H2H tab. Runs once a day
 * (MatchSyncScheduler) or on demand (POST /admin/sync/h2h). 1 provider request per due
 * opponent: about 25 on the first run, then 1-2 a day (only after a new meeting).
 */
@Injectable()
export class HeadToHeadSyncService {
  private readonly logger = new Logger(HeadToHeadSyncService.name);
  private running = false;
  /** Pause between requests, under the plan's 300 per minute. Tests set it to 0. */
  requestDelayMs = 250;

  constructor(
    private readonly prisma: PrismaService,
    private readonly config: ConfigService,
    @Inject(FOOTBALL_PROVIDER) private readonly provider: FootballProvider,
  ) {}

  async syncHeadToHead(now: Date = new Date()): Promise<H2hSyncResult> {
    if (this.running)
      throw new SyncAlreadyRunningError('h2h sync is already running.');
    this.running = true;
    const started = Date.now();
    try {
      const result = await this.run(now);
      this.logger.log(
        `h2h sync done in ${Date.now() - started} ms: ${JSON.stringify(result)}`,
      );
      return result;
    } finally {
      this.running = false;
    }
  }

  private async run(now: Date): Promise<H2hSyncResult> {
    const clubRef = String(this.config.getOrThrow<number>('FOOTBALL_TEAM_ID'));
    const opponents = await this.opponents(clubRef);
    const due = opponents.filter((o) => h2hDue(o, now));

    let synced = 0;
    let stoppedBy: string | null = null;
    for (const [i, opponent] of due.entries()) {
      if (i > 0 && this.requestDelayMs > 0) {
        await new Promise((r) => setTimeout(r, this.requestDelayMs));
      }
      try {
        await this.fetchAndStore(clubRef, opponent, now);
        synced++;
      } catch (err) {
        if (!(err instanceof ProviderError)) throw err;
        stoppedBy = err.message; // quota or rate limit: the next requests would fail too
        break;
      }
    }
    return { opponents: opponents.length, due: due.length, synced, stoppedBy };
  }

  /** Every club that plays FC Barcelona in an imported match of this season (not seed data). */
  private async opponents(clubRef: string): Promise<Opponent[]> {
    const team = {
      select: { id: true, providerRef: true, h2hSyncedAt: true },
    } as const;
    const matches = await this.prisma.match.findMany({
      where: {
        NOT: { providerRef: { startsWith: 'seed-' } },
        competition: {
          season: String(this.config.getOrThrow<number>('FOOTBALL_SEASON')),
        },
        OR: [
          { homeTeam: { providerRef: clubRef } },
          { awayTeam: { providerRef: clubRef } },
        ],
      },
      select: { status: true, kickoffAt: true, homeTeam: team, awayTeam: team },
    });

    const byId = new Map<string, Opponent>();
    for (const m of matches) {
      const other =
        m.homeTeam.providerRef === clubRef ? m.awayTeam : m.homeTeam;
      const o = byId.get(other.id) ?? {
        id: other.id,
        ref: other.providerRef,
        h2hSyncedAt: other.h2hSyncedAt,
        lastMeetingAt: null,
      };
      if (
        m.status === MatchStatus.FINISHED &&
        (o.lastMeetingAt === null || m.kickoffAt > o.lastMeetingAt)
      ) {
        o.lastMeetingAt = m.kickoffAt;
      }
      byId.set(other.id, o);
    }
    return [...byId.values()];
  }

  /** 1 request; the meetings are upserted by provider id, so a re-run changes nothing. */
  private async fetchAndStore(clubRef: string, o: Opponent, now: Date) {
    const meetings = await this.provider.getHeadToHead(
      clubRef,
      o.ref,
      H2H_MEETINGS,
    );
    await this.prisma.$transaction(async (tx) => {
      for (const f of meetings) {
        const data = {
          homeTeamId: await upsertTeam(tx, f.home),
          awayTeamId: await upsertTeam(tx, f.away),
          competitionName: f.competition.name,
          competitionLogoUrl: f.competition.logoUrl,
          season: f.competition.season,
          kickoffAt: f.kickoffAt,
          homeScore: f.homeScore!, // toHeadToHead keeps only meetings with a score
          awayScore: f.awayScore!,
          homePenalties: f.homePenalties,
          awayPenalties: f.awayPenalties,
        };
        await tx.headToHead.upsert({
          where: { providerRef: f.ref },
          create: { providerRef: f.ref, ...data },
          update: data,
        });
      }
      await tx.team.update({
        where: { id: o.id },
        data: { h2hSyncedAt: now },
      });
    });
  }
}
