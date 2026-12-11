import { Injectable, Logger, OnApplicationBootstrap } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { Cron } from '@nestjs/schedule';
import { AutoPollService } from './auto-poll.service.js';

/**
 * When the community job runs (change log D-06): every 10 minutes, and once at start-up so a
 * fresh deployment or a seeded database has its match polls straight away.
 * Off when AUTO_POLLS_ENABLED=false (the e2e tests call AutoPollService themselves).
 * waitForCompletion: a run that is still going is never started a second time.
 */
@Injectable()
export class CommunityAutomationScheduler implements OnApplicationBootstrap {
  private readonly logger = new Logger(CommunityAutomationScheduler.name);

  constructor(
    private readonly autoPolls: AutoPollService,
    private readonly config: ConfigService,
  ) {}

  onApplicationBootstrap() {
    // Not awaited: start-up does not wait for the job.
    void this.polls();
  }

  @Cron('*/10 * * * *', {
    name: 'community-auto-polls',
    waitForCompletion: true,
  })
  async polls() {
    if (this.config.get<boolean>('AUTO_POLLS_ENABLED') !== true) return;
    try {
      await this.autoPolls.run();
    } catch (err) {
      // Logged and retried at the next tick; it never crashes the server.
      this.logger.error(`auto polls failed: ${(err as Error).message}`);
    }
  }
}
