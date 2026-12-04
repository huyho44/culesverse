import { Module } from '@nestjs/common';
import { AdminContentController } from './admin-content.controller.js';
import { AdminContentService } from './admin-content.service.js';
import { ClubController } from './club.controller.js';
import { ClubService } from './club.service.js';
import { AdminNewsImportController } from './news-import/admin-news-import.controller.js';
import { NewsImportScheduler } from './news-import/news-import.scheduler.js';
import { NewsImportService } from './news-import/news-import.service.js';
import { NewsController } from './news.controller.js';
import { NewsService } from './news.service.js';
import { StoryController } from './story.controller.js';
import { StoryService } from './story.service.js';

/**
 * Content module: news, club profile & history, daily stories, their administration,
 * and the news import job (news-import/).
 */
@Module({
  controllers: [
    NewsController,
    ClubController,
    StoryController,
    AdminContentController,
    AdminNewsImportController,
  ],
  providers: [
    NewsService,
    ClubService,
    StoryService,
    AdminContentService,
    NewsImportService,
    NewsImportScheduler,
  ],
})
export class ContentModule {}
