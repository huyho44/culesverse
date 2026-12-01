import { Injectable, Logger } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { Cron } from '@nestjs/schedule';
import {
  MatchSyncService,
  SyncAlreadyRunningError,
} from './match-sync.service.js';

/**
 * When the sync runs (the "scheduled" part of "only the backend calls the provider").
 * Budget on the free API-Football plan (100 requests/day):
 *   fixtures  4 runs/day x 1 request            =  4
 *   standings 1 run/day  x ~3 competitions       =  3
 *   details   only live/just-finished matches   ~ 10-12 per match day
 * The jobs do nothing unless SYNC_ENABLED=true, so a developer restarting the app in watch mode
 * never spends the quota by accident. waitForCompletion: a run that is still going is never
 * started a second time.
 */
@Injectable()
export class MatchSyncScheduler {
  private readonly logger = new Logger(MatchSyncScheduler.name);

  constructor(
    private readonly sync: MatchSyncService,
    private readonly config: ConfigService,
  ) {}

  /** Every 6 hours: the fixture list, kick-off times, statuses and final scores. */
  @Cron('0 */6 * * *', { name: 'sync-fixtures', waitForCompletion: true })
  fixtures() {
    return this.run('fixtures', () => this.sync.syncFixtures());
  }

  /** Every 15 minutes: live and just-finished matches (score, events, statistics, lineups). */
  @Cron('*/15 * * * *', { name: 'sync-details', waitForCompletion: true })
  details() {
    return this.run('details', () => this.sync.syncDueDetails());
  }

  /** Once a day at 05:30 Vietnam time: competition tables. */
  @Cron('30 5 * * *', {
    name: 'sync-standings',
    timeZone: 'Asia/Ho_Chi_Minh',
    waitForCompletion: true,
  })
  standings() {
    return this.run('standings', () => this.sync.syncStandings());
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
