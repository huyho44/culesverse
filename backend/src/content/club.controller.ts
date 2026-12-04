import { Controller, Get, Param, Query } from '@nestjs/common';
import { ApiTags } from '@nestjs/swagger';
import { Public } from '../common/auth/decorators.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { ClubService } from './club.service.js';
import { HistoryQueryDto } from './dto/history-query.dto.js';
import { TransferQueryDto } from './dto/transfer-query.dto.js';

/**
 * Club profile, squad, players, transfers and club history. No prefix here, so each route
 * writes its full path. Squad, players and transfers come from the club sync (change log A-11).
 */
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

  /** GET /api/v1/club/squad -> { season, syncedAt, positions, players, leaders } */
  @Get('club/squad')
  getSquad() {
    return this.club.getSquad();
  }

  /** GET /api/v1/club/players/:id -> bio, season totals, per-competition numbers */
  @Get('club/players/:id')
  getPlayer(@Param('id', ParseIdPipe) id: string) {
    return this.club.getPlayer(id);
  }

  /** GET /api/v1/club/transfers?direction=IN&limit=20&cursor=... -> { items, nextCursor } */
  @Get('club/transfers')
  listTransfers(@Query() query: TransferQueryDto) {
    return this.club.listTransfers(query);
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
