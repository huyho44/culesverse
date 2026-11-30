import { Controller, Get, Param, Query } from '@nestjs/common';
import { ApiTags } from '@nestjs/swagger';
import { Public } from '../common/auth/decorators.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { ClubService } from './club.service.js';
import { HistoryQueryDto } from './dto/history-query.dto.js';

/** Club profile and club history. No prefix here, so each route writes its full path. */
@ApiTags('Club & History')
@Public()
@Controller()
export class ClubController {
  constructor(private readonly club: ClubService) {}

  /** GET /api/v1/club */
  @Get('club')
  getProfile() {
    return this.club.getProfile();
  }

  /** GET /api/v1/history?category=TROPHY -> { items } */
  @Get('history')
  listHistory(@Query() query: HistoryQueryDto) {
    return this.club.listHistory(query);
  }

  /** GET /api/v1/history/:id */
  @Get('history/:id')
  getHistoryEntry(@Param('id', ParseIdPipe) id: string) {
    return this.club.getHistoryEntry(id);
  }
}
