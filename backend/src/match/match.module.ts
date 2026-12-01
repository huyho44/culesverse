import { Module } from '@nestjs/common';
import { MatchSectionsService } from './match-sections.service.js';
import { MatchController } from './match.controller.js';
import { MatchService } from './match.service.js';
import { StandingsController } from './standings.controller.js';
import { StandingsService } from './standings.service.js';

/** Match module: fixtures, match centre sections and standings (read side). */
@Module({
  controllers: [MatchController, StandingsController],
  providers: [MatchService, MatchSectionsService, StandingsService],
})
export class MatchModule {}
