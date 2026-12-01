import { Controller, Get, Param, Query } from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import type { AuthUser } from '../common/auth/auth-user.js';
import { CurrentUser, Public } from '../common/auth/decorators.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { WatchPartyListQueryDto } from './dto/watch-party-list-query.dto.js';
import { WatchPartyService } from './watch-party.service.js';

/**
 * Watch parties (read side). Public; a signed-in caller also gets "attending" on the detail.
 * Registering and cancelling attendance (PUT/DELETE .../attendance, C-05) come in Phase 5.
 */
@ApiTags('Watch parties')
@ApiBearerAuth()
@Public()
@Controller('watch-parties')
export class WatchPartyController {
  constructor(private readonly parties: WatchPartyService) {}

  /** GET /api/v1/watch-parties?matchId=...&city=... -> { items, nextCursor } */
  @Get()
  list(@Query() query: WatchPartyListQueryDto) {
    return this.parties.list(query);
  }

  /** GET /api/v1/watch-parties/:partyId */
  @Get(':partyId')
  get(
    @Param('partyId', ParseIdPipe) partyId: string,
    @CurrentUser() user?: AuthUser,
  ) {
    return this.parties.get(partyId, user?.id);
  }
}
