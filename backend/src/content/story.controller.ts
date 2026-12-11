import { Controller, Get, Param } from '@nestjs/common';
import { ApiTags } from '@nestjs/swagger';
import { Public } from '../common/auth/decorators.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { StoryService } from './story.service.js';

/** Public. The quiz is separate since change log A-13: GET /quizzes/today. */
@ApiTags('Stories')
@Public()
@Controller('stories')
export class StoryController {
  constructor(private readonly stories: StoryService) {}

  /** GET /api/v1/stories/today -> today's story */
  @Get('today')
  getToday() {
    return this.stories.getToday();
  }

  /** GET /api/v1/stories/:id  (declared after "today", so "today" is never read as an id) */
  @Get(':id')
  get(@Param('id', ParseIdPipe) id: string) {
    return this.stories.get(id);
  }
}
