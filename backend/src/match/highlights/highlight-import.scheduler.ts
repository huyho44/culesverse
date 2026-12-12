import { Injectable, Logger } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { Cron } from '@nestjs/schedule';
import {
  HighlightImportAlreadyRunningError,
  HighlightImportService,
} from './highlight-import.service.js';

/**
 * Every 30 minutes (minutes 10 and 40, away from the other jobs): look for the highlights of
 * recent matches. Does nothing unless HIGHLIGHT_IMPORT_ENABLED=true, like the news import.
 */
@Injectable()
export class HighlightImportScheduler {
  private readonly logger = new Logger(HighlightImportScheduler.name);

  constructor(
    private readonly highlights: HighlightImportService,
    private readonly config: ConfigService,
  ) {}

  @Cron('10,40 * * * *', { name: 'highlight-import', waitForCompletion: true })
  async run() {
    if (this.config.get<boolean>('HIGHLIGHT_IMPORT_ENABLED') !== true) return;
    try {
      await this.highlights.importAll();
    } catch (err) {
      if (err instanceof HighlightImportAlreadyRunningError) return;
      this.logger.error(`Highlight import failed: ${(err as Error).message}`);
    }
  }
}
