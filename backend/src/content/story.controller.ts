import { Controller, Get, Param } from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import type { AuthUser } from '../common/auth/auth-user.js';
import { CurrentUser, Public } from '../common/auth/decorators.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { StoryService } from './story.service.js';

/**
 * Public, but a signed-in caller (valid Bearer token) also gets "myAttempt".
 * @ApiBearerAuth lets Swagger send the token, so both cases can be tested.
 */
@ApiTags('Stories')
@ApiBearerAuth()
@Public()
@Controller('stories')
export class StoryController {
  constructor(private readonly stories: StoryService) {}

  /** GET /api/v1/stories/today -> today's story with its quiz (without answers) */
  @Get('today')
  getToday(@CurrentUser() user?: AuthUser) {
    return this.stories.getToday(user?.id);
  }

  /** GET /api/v1/stories/:id  (declared after "today", so "today" is never read as an id) */
  @Get(':id')
  get(@Param('id', ParseIdPipe) id: string, @CurrentUser() user?: AuthUser) {
    return this.stories.get(id, user?.id);
  }
}
