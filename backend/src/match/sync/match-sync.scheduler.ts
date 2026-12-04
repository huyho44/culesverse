import { Injectable, Logger } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { Cron } from '@nestjs/schedule';
import { ClubSyncService } from './club-sync.service.js';
import { HeadToHeadSyncService } from './h2h-sync.service.js';
import {
  MatchSyncService,
  SyncAlreadyRunningError,
} from './match-sync.service.js';

/**
 * When the sync runs (the "scheduled" part of "only the backend calls the provider").
 * Budget on the API-Football Pro plan (7,500 requests/day, 300/minute):
 *   fixtures  24 runs/day x 1 request           =  24
 *   standings  8 runs/day x ~3 competitions      = ~24
 *   details   1 request per minute while a match is live (~2 h) + a few after it
 *                                               ~ 130 per match day
 *   club       1 run/day x ~6 requests          =   6
 *   h2h        1 run/day x 1 request per opponent with a new meeting
 *                                               ~ 1-2 (about 25 on the very first run)
 * Under 200 a day, so a live score is at most one minute old. On the free plan (100/day)
 * the old timings were fixtures every 6 h, details every 15 min, standings once a day.
 * The jobs do nothing unless SYNC_ENABLED=true, so a developer restarting the app in watch mode
 * never spends the quota by accident. waitForCompletion: a run that is still going is never
 * started a second time.
 */
@Injectable()
export class MatchSyncScheduler {
  private readonly logger = new Logger(MatchSyncScheduler.name);

  constructor(
    private readonly sync: MatchSyncService,
    private readonly club: ClubSyncService,
    private readonly h2h: HeadToHeadSyncService,
    private readonly config: ConfigService,
  ) {}

  /** Every hour: the fixture list, kick-off times, statuses and final scores. */
  @Cron('0 * * * *', { name: 'sync-fixtures', waitForCompletion: true })
  fixtures() {
    return this.run('fixtures', () => this.sync.syncFixtures());
  }

  /**
   * Every minute: live and just-finished matches (score, events, statistics, lineups).
   * When no match is due it only queries our database and calls nothing.
   */
  @Cron('* * * * *', { name: 'sync-details', waitForCompletion: true })
  details() {
    return this.run('details', () => this.sync.syncDueDetails());
  }

  /** Every 3 hours (minute 30, Vietnam time): competition tables, fresh soon after each match. */
  @Cron('30 */3 * * *', {
    name: 'sync-standings',
    timeZone: 'Asia/Ho_Chi_Minh',
    waitForCompletion: true,
  })
  standings() {
    return this.run('standings', () => this.sync.syncStandings());
  }

  /**
   * Every day at 04:00 Vietnam time (night in Europe, after the evening matches): club
   * profile, coach, squad, players' season numbers and transfers (change log D-04).
   */
  @Cron('0 4 * * *', {
    name: 'sync-club',
    timeZone: 'Asia/Ho_Chi_Minh',
    waitForCompletion: true,
  })
  clubInfo() {
    return this.run('club', () => this.club.syncClub());
  }

  /**
   * Every day at 04:30 Vietnam time, after the club sync: earlier meetings with this season's
   * opponents, for the H2H tab (change log D-05). Only opponents with a new meeting cost a request.
   */
  @Cron('30 4 * * *', {
    name: 'sync-h2h',
    timeZone: 'Asia/Ho_Chi_Minh',
    waitForCompletion: true,
  })
  headToHead() {
    return this.run('h2h', () => this.h2h.syncHeadToHead());
  }

  /** A failed run is logged and retried at the next tick; it never crashes the server. */
  private async run(name: string, job: () => Promise<unknown>) {
    if (this.config.get<boolean>('SYNC_ENABLED') !== true) return;
    try {
      await job();
    } catch (err) {
      if (err instanceof SyncAlreadyRunningError) return;
      this.logger.error(`${name} sync failed: ${(err as Error).message}`);
    }
  }
}
