import { Module } from '@nestjs/common';
import { AdminHighlightController } from './admin-highlight.controller.js';
import { AdminHighlightService } from './admin-highlight.service.js';
import { MatchSectionsService } from './match-sections.service.js';
import { MatchController } from './match.controller.js';
import { MatchService } from './match.service.js';
import { StandingsController } from './standings.controller.js';
import { StandingsService } from './standings.service.js';

/** Match module: fixtures, match centre sections, standings, and highlight administration. */
@Module({
  controllers: [MatchController, StandingsController, AdminHighlightController],
  providers: [
    MatchService,
    MatchSectionsService,
    StandingsService,
    AdminHighlightService,
  ],
})
export class MatchModule {}
