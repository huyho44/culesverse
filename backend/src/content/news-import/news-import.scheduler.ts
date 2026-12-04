import { Injectable, Logger } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { Cron } from '@nestjs/schedule';
import {
  NewsImportAlreadyRunningError,
  NewsImportService,
} from './news-import.service.js';

/**
 * Every 30 minutes: read the news feeds. 4 sources + at most 10 article pages for the
 * club's sitemap, so about 14 small requests per run. Does nothing unless
 * NEWS_IMPORT_ENABLED=true (same idea as SYNC_ENABLED: a developer restarting the
 * server does not fill the database with drafts).
 */
@Injectable()
export class NewsImportScheduler {
  private readonly logger = new Logger(NewsImportScheduler.name);

  constructor(
    private readonly news: NewsImportService,
    private readonly config: ConfigService,
  ) {}

  @Cron('*/30 * * * *', { name: 'news-import', waitForCompletion: true })
  async run() {
    if (this.config.get<boolean>('NEWS_IMPORT_ENABLED') !== true) return;
    try {
      await this.news.importAll();
    } catch (err) {
      if (err instanceof NewsImportAlreadyRunningError) return;
      this.logger.error(`News import failed: ${(err as Error).message}`);
    }
  }
}
