import { Controller, Delete, Get, Param, Put, Query } from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import type { AuthUser } from '../common/auth/auth-user.js';
import { CurrentUser, Public } from '../common/auth/decorators.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { AttendanceService } from './attendance.service.js';
import { WatchPartyListQueryDto } from './dto/watch-party-list-query.dto.js';
import { WatchPartyService } from './watch-party.service.js';

/**
 * Watch parties. The GET routes are public (a signed-in caller also gets "attending");
 * attendance changes need sign-in. @Public() is per route for the reason in VenueController.
 */
@ApiTags('Watch parties')
@ApiBearerAuth()
@Controller('watch-parties')
export class WatchPartyController {
  constructor(
    private readonly parties: WatchPartyService,
    private readonly attendance: AttendanceService,
  ) {}

  /** GET /api/v1/watch-parties?matchId=...&city=... -> { items, nextCursor } */
  @Public()
  @Get()
  list(@Query() query: WatchPartyListQueryDto) {
    return this.parties.list(query);
  }

  /** GET /api/v1/watch-parties/:partyId */
  @Public()
  @Get(':partyId')
  get(
    @Param('partyId', ParseIdPipe) partyId: string,
    @CurrentUser() user?: AuthUser,
  ) {
    return this.parties.get(partyId, user?.id);
  }

  /** PUT /api/v1/watch-parties/:partyId/attendance -> 200 { watchPartyId, attending: true, attendeeCount }  (C-05) */
  @Put(':partyId/attendance')
  attend(
    @Param('partyId', ParseIdPipe) partyId: string,
    @CurrentUser() user: AuthUser,
  ) {
    return this.attendance.attend(partyId, user.id);
  }

  /** DELETE /api/v1/watch-parties/:partyId/attendance -> 200 with the same shape (C-05: a body, not 204) */
  @Delete(':partyId/attendance')
  cancel(
    @Param('partyId', ParseIdPipe) partyId: string,
    @CurrentUser() user: AuthUser,
  ) {
    return this.attendance.cancel(partyId, user.id);
  }
}
