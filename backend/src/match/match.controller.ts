import { Controller, Get, Param, Query } from '@nestjs/common';
import { ApiTags } from '@nestjs/swagger';
import { Public } from '../common/auth/decorators.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { MatchListQueryDto } from './dto/match-list-query.dto.js';
import { MatchSectionsService } from './match-sections.service.js';
import { MatchService } from './match.service.js';

/** Fixtures and the match centre. Everything here is public (guests can browse). */
@ApiTags('Matches')
@Public()
@Controller('matches')
export class MatchController {
  constructor(
    private readonly matches: MatchService,
    private readonly sections: MatchSectionsService,
  ) {}

  /** GET /api/v1/matches?status=upcoming|live|completed -> { items, nextCursor }  (C-02) */
  @Get()
  list(@Query() query: MatchListQueryDto) {
    return this.matches.list(query);
  }

  /** GET /api/v1/matches/:matchId -> details + discussionId + section counts */
  @Get(':matchId')
  get(@Param('matchId', ParseIdPipe) matchId: string) {
    return this.matches.get(matchId);
  }

  /** GET /api/v1/matches/:matchId/statistics  (C-03) */
  @Get(':matchId/statistics')
  statistics(@Param('matchId', ParseIdPipe) matchId: string) {
    return this.sections.statistics(matchId);
  }

  /** GET /api/v1/matches/:matchId/highlights */
  @Get(':matchId/highlights')
  highlights(@Param('matchId', ParseIdPipe) matchId: string) {
    return this.sections.highlights(matchId);
  }

  /** GET /api/v1/matches/:matchId/events */
  @Get(':matchId/events')
  events(@Param('matchId', ParseIdPipe) matchId: string) {
    return this.sections.events(matchId);
  }

  /** GET /api/v1/matches/:matchId/h2h -> { available, summary, meetings }  (change log A-12) */
  @Get(':matchId/h2h')
  headToHead(@Param('matchId', ParseIdPipe) matchId: string) {
    return this.sections.headToHead(matchId);
  }

  /** GET /api/v1/matches/:matchId/lineups */
  @Get(':matchId/lineups')
  lineups(@Param('matchId', ParseIdPipe) matchId: string) {
    return this.sections.lineups(matchId);
  }
}
