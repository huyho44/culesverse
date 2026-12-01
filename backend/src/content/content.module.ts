import { Module } from '@nestjs/common';
import { AdminContentController } from './admin-content.controller.js';
import { AdminContentService } from './admin-content.service.js';
import { ClubController } from './club.controller.js';
import { ClubService } from './club.service.js';
import { NewsController } from './news.controller.js';
import { NewsService } from './news.service.js';
import { StoryController } from './story.controller.js';
import { StoryService } from './story.service.js';

/** Content module: news, club profile & history, daily stories (read side). */
@Module({
  controllers: [
    NewsController,
    ClubController,
    StoryController,
    AdminContentController,
  ],
  providers: [NewsService, ClubService, StoryService, AdminContentService],
})
export class ContentModule {}
