import { Module } from '@nestjs/common';
import { ClubController } from './club.controller.js';
import { ClubService } from './club.service.js';
import { NewsController } from './news.controller.js';
import { NewsService } from './news.service.js';
import { StoryController } from './story.controller.js';
import { StoryService } from './story.service.js';

/** Content module: news, club profile & history, daily stories (read side). */
@Module({
  controllers: [NewsController, ClubController, StoryController],
  providers: [NewsService, ClubService, StoryService],
})
export class ContentModule {}
