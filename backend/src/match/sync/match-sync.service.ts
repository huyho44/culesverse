import { Inject, Injectable, Logger } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { DiscussionType, MatchStatus, Prisma } from '@prisma/client';
import { PrismaService } from '../../prisma/prisma.service.js';
import { FOOTBALL_PROVIDER, ProviderError } from './football-provider.js';
import type {
  FootballProvider,
  ProviderFixture,
  ProviderMatchDetails,
  ProviderTeam,
} from './football-provider.js';
import { needsDetails } from './sync-rules.js';

/** Rows created by prisma/seed.ts; the sync job never touches them. */
const NOT_SEEDED = { NOT: { providerRef: { startsWith: 'seed-' } } };

/** At most this many fixture requests per details run (Barça plays one match at a time). */
const MAX_DETAILS_PER_RUN = 5;

/** At most this many fixture requests per backfill call (well under a minute, see backfillDelayMs). */
export const MAX_BACKFILL_PER_RUN = 40;

export class SyncAlreadyRunningError extends Error {}

/**
 * Creates or updates a team by its provider id and returns our id. Shared by the match sync
 * and the H2H sync (h2h-sync.service.ts), so a team is written the same way everywhere.
 */
export async function upsertTeam(
  tx: Prisma.TransactionClient,
  t: ProviderTeam,
): Promise<string> {
  const team = await tx.team.upsert({
    where: { providerRef: t.ref },
    create: { providerRef: t.ref, name: t.name, crestUrl: t.crestUrl },
    update: { name: t.name, crestUrl: t.crestUrl },
    select: { id: true },
  });
  return team.id;
}

/**
 * Phase 7: imports fixtures, results, statistics, events, lineups and standings from the
 * football provider into the Match module's tables (report Table 4.5.1, "Match sync job").
 * Only this service writes provider data; the app only reads our database (NFR-05).
 * Every write is an upsert keyed by provider_ref, so running a sync twice changes nothing.
 */
@Injectable()
export class MatchSyncService {
  private readonly logger = new Logger(MatchSyncService.name);
  /** Simple lock: the cron job and an admin trigger never run the same sync at once. */
  private readonly running = new Set<string>();
  /**
   * Pause between backfill requests. The Pro plan allows 300 requests per minute
   * (one every 0.2 s), so 250 ms always stays under it. Tests set it to 0.
   * (The free plan allowed 10 per minute and needed 6.5 s.)
   */
  backfillDelayMs = 250;

  constructor(
    private readonly prisma: PrismaService,
    private readonly config: ConfigService,
    @Inject(FOOTBALL_PROVIDER) private readonly provider: FootballProvider,
  ) {}

  /** All fixtures of FC Barcelona for the configured season (1 provider request). */
  syncFixtures() {
    return this.exclusive('fixtures', async () => {
      const fixtures = await this.provider.getTeamFixtures(
        String(this.config.getOrThrow<number>('FOOTBALL_TEAM_ID')),
        this.config.getOrThrow<number>('FOOTBALL_SEASON'),
      );
      // One transaction per fixture: a bad row does not undo the others.
      for (const fixture of fixtures) {
        await this.prisma.$transaction((tx) => this.upsertFixture(tx, fixture));
      }
      return { fixtures: fixtures.length };
    });
  }

  /** The details job: live and just-finished matches only (see needsDetails). */
  syncDueDetails(now: Date = new Date()) {
    return this.exclusive('details', async () => {
      const candidates = await this.prisma.match.findMany({
        where: {
          ...NOT_SEEDED,
          status: {
            in: [MatchStatus.LIVE, MatchStatus.SCHEDULED, MatchStatus.FINISHED],
          },
          kickoffAt: {
            gte: new Date(now.getTime() - 72 * 60 * 60 * 1000),
            lte: now,
          },
        },
        orderBy: { kickoffAt: 'desc' },
        select: {
          id: true,
          providerRef: true,
          status: true,
          kickoffAt: true,
          detailsSyncedAt: true,
        },
      });
      const due = candidates
        .filter((m) => needsDetails(m, now))
        .slice(0, MAX_DETAILS_PER_RUN);

      let synced = 0;
      for (const match of due) {
        try {
          await this.fetchAndStoreDetails(match.providerRef);
          synced++;
        } catch (err) {
          if (!(err instanceof ProviderError)) throw err;
          this.logger.warn(
            `Details of match ${match.providerRef} skipped: ${err.message}`,
          );
        }
      }
      return { due: due.length, synced };
    });
  }

  /**
   * Admin backfill: statistics, events and lineups of FINISHED matches that never got them
   * (a past season imported at once, or matches the details job missed while the free
   * server slept). Newest first, at most MAX_BACKFILL_PER_RUN requests per call; call it
   * again until `remaining` is 0. A provider error (quota, rate limit) stops the run, and
   * the matches not fetched yet stay in `remaining` for the next call.
   */
  syncMissingDetails() {
    return this.exclusive('backfill', async () => {
      const missing = {
        ...NOT_SEEDED,
        status: MatchStatus.FINISHED,
        detailsSyncedAt: null,
      };
      const batch = await this.prisma.match.findMany({
        where: missing,
        orderBy: { kickoffAt: 'desc' },
        take: MAX_BACKFILL_PER_RUN,
        select: { providerRef: true },
      });

      let synced = 0;
      let stoppedBy: string | null = null;
      for (const [i, match] of batch.entries()) {
        if (i > 0 && this.backfillDelayMs > 0) {
          await new Promise((r) => setTimeout(r, this.backfillDelayMs));
        }
        try {
          await this.fetchAndStoreDetails(match.providerRef);
          synced++;
        } catch (err) {
          if (!(err instanceof ProviderError)) throw err;
          stoppedBy = err.message; // the next requests would fail the same way
          break;
        }
      }
      const remaining = await this.prisma.match.count({ where: missing });
      return { synced, remaining, stoppedBy };
    });
  }

  /** Admin trigger: fetch one match now, whatever its age (1 provider request). */
  syncMatch(providerRef: string) {
    return this.exclusive(`match:${providerRef}`, () =>
      this.fetchAndStoreDetails(providerRef),
    );
  }

  /**
   * Standings of the current season's competitions (1 request each).
   * A competition whose table comes back empty (a cup) is marked hasStandings = false,
   * so it is not asked again and GET /standings answers "available": false (FR-09).
   */
  syncStandings() {
    return this.exclusive('standings', async () => {
      const competitions = await this.prisma.competition.findMany({
        where: {
          ...NOT_SEEDED,
          hasStandings: true,
          season: String(this.config.getOrThrow<number>('FOOTBALL_SEASON')),
        },
        select: { id: true, providerRef: true },
      });
      let updated = 0;
      for (const c of competitions) {
        const rows = await this.provider.getStandings(c.providerRef);
        await this.prisma.$transaction(async (tx) => {
          if (rows.length === 0) {
            await tx.competition.update({
              where: { id: c.id },
              data: { hasStandings: false },
            });
            return;
          }
          const now = new Date();
          const teamIds = new Map<string, string>();
          for (const r of rows)
            teamIds.set(r.team.ref, await upsertTeam(tx, r.team));
          // The table is replaced as a whole: positions shift together.
          await tx.standing.deleteMany({ where: { competitionId: c.id } });
          await tx.standing.createMany({
            data: rows.map(({ team, ...r }) => ({
              ...r,
              competitionId: c.id,
              teamId: teamIds.get(team.ref)!,
              updatedAt: now,
            })),
          });
          updated++;
        });
      }
      return { competitions: competitions.length, updated };
    });
  }

  // ---------- writes ----------

  private async fetchAndStoreDetails(providerRef: string) {
    const details = await this.provider.getMatchDetails(providerRef);
    if (!details) return { found: false };
    await this.prisma.$transaction(async (tx) => {
      const matchId = await this.upsertFixture(tx, details.fixture);
      await this.replaceDetails(tx, matchId, details);
    });
    return {
      found: true,
      status: details.fixture.status,
      statistics: details.statistics.length,
      events: details.events.length,
      lineups: details.lineups.length,
    };
  }

  /** Competition, both teams, the match, and its discussion (FR-17: every match has one). */
  private async upsertFixture(
    tx: Prisma.TransactionClient,
    f: ProviderFixture,
  ) {
    const competition = await tx.competition.upsert({
      where: { providerRef: f.competition.ref },
      // hasStandings starts true; syncStandings turns it off for cups
      create: {
        providerRef: f.competition.ref,
        name: f.competition.name,
        season: f.competition.season,
        logoUrl: f.competition.logoUrl,
      },
      update: {
        name: f.competition.name,
        season: f.competition.season,
        logoUrl: f.competition.logoUrl,
      },
      select: { id: true },
    });
    const homeTeamId = await upsertTeam(tx, f.home);
    const awayTeamId = await upsertTeam(tx, f.away);

    const data = {
      competitionId: competition.id,
      homeTeamId,
      awayTeamId,
      kickoffAt: f.kickoffAt,
      status: f.status,
      homeScore: f.homeScore, // null stays null: never shown as 0-0 (FR-05)
      awayScore: f.awayScore,
      stadium: f.stadium,
      // Live clock (D-05): refreshed every minute by the details job while the match is live.
      phase: f.phase,
      elapsed: f.elapsed,
      elapsedExtra: f.elapsedExtra,
      homePenalties: f.homePenalties,
      awayPenalties: f.awayPenalties,
      lastSyncedAt: new Date(),
    };
    const match = await tx.match.upsert({
      where: { providerRef: f.ref },
      create: { providerRef: f.ref, ...data },
      update: data,
      select: { id: true },
    });

    await tx.discussion.upsert({
      where: { matchId: match.id },
      create: {
        type: DiscussionType.MATCH,
        matchId: match.id,
        title: `${f.home.name} vs ${f.away.name}`,
      },
      update: {},
    });
    return match.id;
  }

  /** Statistics, events and lineups are replaced as a whole with the provider's latest version. */
  private async replaceDetails(
    tx: Prisma.TransactionClient,
    matchId: string,
    d: ProviderMatchDetails,
  ) {
    const teamId = new Map([
      [d.fixture.home.ref, await upsertTeam(tx, d.fixture.home)],
      [d.fixture.away.ref, await upsertTeam(tx, d.fixture.away)],
    ]);
    const known = <T extends { teamRef: string }>(rows: T[]) =>
      rows.filter((r) => teamId.has(r.teamRef));

    await tx.matchStatistic.deleteMany({ where: { matchId } });
    await tx.matchStatistic.createMany({
      data: known(d.statistics).map(({ teamRef, ...s }) => ({
        ...s,
        matchId,
        teamId: teamId.get(teamRef)!,
      })),
      skipDuplicates: true, // the provider occasionally repeats a label
    });

    await tx.matchEvent.deleteMany({ where: { matchId } });
    await tx.matchEvent.createMany({
      data: known(d.events).map(({ teamRef, ...e }) => ({
        ...e,
        matchId,
        teamId: teamId.get(teamRef)!,
      })),
    });

    await tx.lineup.deleteMany({ where: { matchId } }); // players cascade
    for (const l of known(d.lineups)) {
      await tx.lineup.create({
        data: {
          matchId,
          teamId: teamId.get(l.teamRef)!,
          formation: l.formation,
          players: { create: l.players },
        },
      });
    }

    await tx.match.update({
      where: { id: matchId },
      data: { detailsSyncedAt: new Date() },
    });
  }

  /** Runs a job unless the same job is already running (cron and admin trigger share the lock). */
  private async exclusive<T>(name: string, job: () => Promise<T>): Promise<T> {
    if (this.running.has(name))
      throw new SyncAlreadyRunningError(`${name} sync is already running.`);
    this.running.add(name);
    const started = Date.now();
    try {
      const result = await job();
      this.logger.log(
        `${name} sync done in ${Date.now() - started} ms: ${JSON.stringify(result)}`,
      );
      return result;
    } finally {
      this.running.delete(name);
    }
  }
}
