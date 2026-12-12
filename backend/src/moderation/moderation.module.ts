import { Module } from '@nestjs/common';
import { CommunityModule } from '../community/community.module.js';
import { IdentityModule } from '../identity/identity.module.js';
import { VenueModule } from '../venue/venue.module.js';
import { ModerationController } from './moderation.controller.js';
import { ModerationService } from './moderation.service.js';
import { ReportController } from './report.controller.js';
import { ReportService } from './report.service.js';
import { UserAvatarModerationController } from './user-avatar-moderation.controller.js';

/**
 * Moderation module (report Table 4.5.1): reports, the moderator queue and decisions.
 * It imports Community, Venue and Identity to use their exported services (CommentService,
 * ReviewService, AvatarService) for checking and hiding content, instead of writing their tables.
 */
@Module({
  imports: [CommunityModule, VenueModule, IdentityModule],
  controllers: [
    ReportController,
    ModerationController,
    UserAvatarModerationController,
  ],
  providers: [ReportService, ModerationService],
})
export class ModerationModule {}
