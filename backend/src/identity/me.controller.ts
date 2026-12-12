import {
  Body,
  Controller,
  Delete,
  Get,
  HttpCode,
  HttpStatus,
  Patch,
  Put,
  UploadedFile,
  UseInterceptors,
} from '@nestjs/common';
import { FileInterceptor } from '@nestjs/platform-express';
import { ApiBearerAuth, ApiBody, ApiConsumes, ApiTags } from '@nestjs/swagger';
import type { AuthUser } from '../common/auth/auth-user.js';
import { CurrentUser } from '../common/auth/decorators.js';
import type { UploadedPhoto } from '../common/uploads/photo.js';
import { MAX_AVATAR_BYTES } from './avatar.js';
import { AvatarService } from './avatar.service.js';
import { UpdateProfileDto } from './dto/update-profile.dto.js';
import { ProfileSummaryService } from './profile-summary.service.js';
import { ProfileService } from './profile.service.js';

/** FR-16. No @Public(): every route here requires a valid token. */
@ApiTags('Profile')
@ApiBearerAuth()
@Controller('me')
export class MeController {
  constructor(
    private readonly profiles: ProfileService,
    private readonly summaries: ProfileSummaryService,
    private readonly avatars: AvatarService,
  ) {}

  /** GET /api/v1/me */
  @Get()
  get(@CurrentUser() user: AuthUser) {
    return this.profiles.get(user.id);
  }

  /** PATCH /api/v1/me */
  @Patch()
  update(@CurrentUser() user: AuthUser, @Body() dto: UpdateProfileDto) {
    return this.profiles.update(user.id, dto);
  }

  /** GET /api/v1/me/summary -> the numbers on the Profile tab (A-19) */
  @Get('summary')
  summary(@CurrentUser() user: AuthUser) {
    return this.summaries.get(user);
  }

  /**
   * PUT /api/v1/me/avatar, multipart/form-data with one file field "photo" -> 200 with the profile (A-18).
   * FileInterceptor reads the file into memory and stops with 413 when it is over the limit.
   */
  @Put('avatar')
  @UseInterceptors(
    FileInterceptor('photo', { limits: { fileSize: MAX_AVATAR_BYTES } }),
  )
  @ApiConsumes('multipart/form-data')
  @ApiBody({
    schema: {
      type: 'object',
      required: ['photo'],
      properties: { photo: { type: 'string', format: 'binary' } },
    },
  })
  saveAvatar(
    @CurrentUser() user: AuthUser,
    @UploadedFile() photo?: UploadedPhoto,
  ) {
    return this.avatars.save(user.id, photo);
  }

  /** DELETE /api/v1/me/avatar -> 204, also when there is no picture */
  @Delete('avatar')
  @HttpCode(HttpStatus.NO_CONTENT)
  removeAvatar(@CurrentUser() user: AuthUser) {
    return this.avatars.remove(user.id);
  }
}
