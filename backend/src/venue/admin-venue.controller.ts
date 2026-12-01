import {
  Body,
  Controller,
  Get,
  Param,
  Patch,
  Post,
  Query,
} from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { UserRole } from '@prisma/client';
import { AdminListQueryDto } from '../common/admin/admin-list.js';
import type { AuthUser } from '../common/auth/auth-user.js';
import { CurrentUser, Roles } from '../common/auth/decorators.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { AdminVenueService } from './admin-venue.service.js';
import {
  CreateVenueDto,
  CreateWatchPartyDto,
  UpdateVenueDto,
  UpdateWatchPartyDto,
} from './dto/admin-venue.dto.js';

/** Administration of venues and watch parties (FR-26). Administrators only (NFR-06). */
@ApiTags('Admin')
@ApiBearerAuth()
@Roles(UserRole.ADMIN)
@Controller('admin')
export class AdminVenueController {
  constructor(private readonly admin: AdminVenueService) {}

  /** GET /api/v1/admin/venues?status= -> { items, nextCursor }, drafts included */
  @Get('venues')
  listVenues(@Query() query: AdminListQueryDto) {
    return this.admin.listVenues(query);
  }

  /** GET /api/v1/admin/watch-parties?status= -> { items, nextCursor } */
  @Get('watch-parties')
  listWatchParties(@Query() query: AdminListQueryDto) {
    return this.admin.listWatchParties(query);
  }

  /** POST /api/v1/admin/venues -> 201, status DRAFT */
  @Post('venues')
  createVenue(@CurrentUser() user: AuthUser, @Body() dto: CreateVenueDto) {
    return this.admin.createVenue(user.id, dto);
  }

  /** PATCH /api/v1/admin/venues/:id */
  @Patch('venues/:id')
  updateVenue(
    @Param('id', ParseIdPipe) id: string,
    @Body() dto: UpdateVenueDto,
  ) {
    return this.admin.updateVenue(id, dto);
  }

  /** POST /api/v1/admin/watch-parties -> 201, status DRAFT */
  @Post('watch-parties')
  createWatchParty(
    @CurrentUser() user: AuthUser,
    @Body() dto: CreateWatchPartyDto,
  ) {
    return this.admin.createWatchParty(user.id, dto);
  }

  /** PATCH /api/v1/admin/watch-parties/:id */
  @Patch('watch-parties/:id')
  updateWatchParty(
    @Param('id', ParseIdPipe) id: string,
    @Body() dto: UpdateWatchPartyDto,
  ) {
    return this.admin.updateWatchParty(id, dto);
  }
}
