import {
  Controller,
  Delete,
  HttpCode,
  HttpStatus,
  Param,
} from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { UserRole } from '@prisma/client';
import type { AuthUser } from '../common/auth/auth-user.js';
import { CurrentUser, Roles } from '../common/auth/decorators.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { AvatarService } from '../identity/avatar.service.js';

/**
 * Moderator-only (FR-24, change log A-18). A picture is reported through the comment or review
 * it is shown next to; the moderator removes it here and then decides the report as usual.
 */
@ApiTags('Moderation')
@ApiBearerAuth()
@Roles(UserRole.MODERATOR)
@Controller('moderation/users')
export class UserAvatarModerationController {
  constructor(private readonly avatars: AvatarService) {}

  /** DELETE /api/v1/moderation/users/:userId/avatar -> 204, also when there is no picture */
  @Delete(':userId/avatar')
  @HttpCode(HttpStatus.NO_CONTENT)
  remove(
    @Param('userId', ParseIdPipe) userId: string,
    @CurrentUser() moderator: AuthUser,
  ) {
    return this.avatars.removeAsModerator(userId, moderator.id);
  }
}
