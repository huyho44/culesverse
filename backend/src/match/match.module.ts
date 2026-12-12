import { Module } from '@nestjs/common';
import { AdminHighlightController } from './admin-highlight.controller.js';
import { AdminHighlightService } from './admin-highlight.service.js';
import { AdminHighlightImportController } from './highlights/admin-highlight-import.controller.js';
import { HighlightImportScheduler } from './highlights/highlight-import.scheduler.js';
import { HighlightImportService } from './highlights/highlight-import.service.js';
import { MatchSectionsService } from './match-sections.service.js';
import { MatchController } from './match.controller.js';
import { MatchService } from './match.service.js';
import { StandingsController } from './standings.controller.js';
import { StandingsService } from './standings.service.js';
import { AdminSyncController } from './sync/admin-sync.controller.js';
import { ApiFootballProvider } from './sync/api-football.provider.js';
import { ClubSyncService } from './sync/club-sync.service.js';
import { FOOTBALL_PROVIDER } from './sync/football-provider.js';
import { HeadToHeadSyncService } from './sync/h2h-sync.service.js';
import { MatchSyncScheduler } from './sync/match-sync.scheduler.js';
import { MatchSyncService } from './sync/match-sync.service.js';

/**
 * Match module: fixtures, match centre sections, standings, highlight administration,
 * the highlight import (highlights/), the match sync job (Phase 7), the club information sync (club-sync.service.ts) and the
 * head-to-head sync (h2h-sync.service.ts).
 */
@Module({
  controllers: [
    MatchController,
    StandingsController,
    AdminHighlightController,
    AdminHighlightImportController,
    AdminSyncController,
  ],
  providers: [
    MatchService,
    MatchSectionsService,
    StandingsService,
    AdminHighlightService,
    HighlightImportService,
    HighlightImportScheduler,
    MatchSyncService,
    MatchSyncScheduler,
    ClubSyncService,
    HeadToHeadSyncService,
    // The only line to change to use another data provider (e.g. football-data.org):
    { provide: FOOTBALL_PROVIDER, useClass: ApiFootballProvider },
  ],
})
export class MatchModule {}
