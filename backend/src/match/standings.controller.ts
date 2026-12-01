import { Controller, Get, Param } from '@nestjs/common';
import { ApiTags } from '@nestjs/swagger';
import { Public } from '../common/auth/decorators.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { StandingsService } from './standings.service.js';

@ApiTags('Matches')
@Public()
@Controller('competitions')
export class StandingsController {
  constructor(private readonly standings: StandingsService) {}

  /** GET /api/v1/competitions/:competitionId/standings */
  @Get(':competitionId/standings')
  get(@Param('competitionId', ParseIdPipe) competitionId: string) {
    return this.standings.get(competitionId);
  }
}
