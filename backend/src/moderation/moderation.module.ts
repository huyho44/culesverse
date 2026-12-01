import { Module } from '@nestjs/common';
import { CommunityModule } from '../community/community.module.js';
import { VenueModule } from '../venue/venue.module.js';
import { ModerationController } from './moderation.controller.js';
import { ModerationService } from './moderation.service.js';
import { ReportController } from './report.controller.js';
import { ReportService } from './report.service.js';

/**
 * Moderation module (report Table 4.5.1): reports, the moderator queue and decisions.
 * It imports Community and Venue to use their exported services (CommentService,
 * ReviewService) for checking and hiding content, instead of writing their tables.
 */
@Module({
  imports: [CommunityModule, VenueModule],
  controllers: [ReportController, ModerationController],
  providers: [ReportService, ModerationService],
})
export class ModerationModule {}
