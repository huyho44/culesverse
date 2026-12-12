import {
  Body,
  Controller,
  Delete,
  Get,
  HttpCode,
  Param,
  Patch,
  Post,
  Put,
  Query,
  UploadedFile,
  UseInterceptors,
} from '@nestjs/common';
import { FileInterceptor } from '@nestjs/platform-express';
import { ApiBearerAuth, ApiBody, ApiConsumes, ApiTags } from '@nestjs/swagger';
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
import type { UploadedPhoto } from '../common/uploads/photo.js';
import { MAX_PHOTO_BYTES } from './venue-photo.js';
import { VenuePhotoService } from './venue-photo.service.js';

/** Administration of venues and watch parties (FR-26). Administrators only (NFR-06). */
@ApiTags('Admin')
@ApiBearerAuth()
@Roles(UserRole.ADMIN)
@Controller('admin')
export class AdminVenueController {
  constructor(
    private readonly admin: AdminVenueService,
    private readonly photos: VenuePhotoService,
  ) {}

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

  /**
   * PUT /api/v1/admin/venues/:id/photo, multipart/form-data with one file field "photo" (A-15).
   * FileInterceptor reads the file into memory and stops with 413 when it is over the limit.
   */
  @Put('venues/:id/photo')
  @UseInterceptors(
    FileInterceptor('photo', { limits: { fileSize: MAX_PHOTO_BYTES } }),
  )
  @ApiConsumes('multipart/form-data')
  @ApiBody({
    schema: {
      type: 'object',
      required: ['photo'],
      properties: { photo: { type: 'string', format: 'binary' } },
    },
  })
  savePhoto(
    @Param('id', ParseIdPipe) id: string,
    @UploadedFile() photo?: UploadedPhoto,
  ) {
    return this.photos.save(id, photo);
  }

  /** DELETE /api/v1/admin/venues/:id/photo -> 204 */
  @Delete('venues/:id/photo')
  @HttpCode(204)
  removePhoto(@Param('id', ParseIdPipe) id: string) {
    return this.photos.remove(id);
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
