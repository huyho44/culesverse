import { Module } from '@nestjs/common';
import { ConfigModule } from '@nestjs/config';
import { ScheduleModule } from '@nestjs/schedule';
import { validateEnv } from './config/env.validation.js';
import { HealthController } from './health/health.controller.js';
import { IdentityModule } from './identity/identity.module.js';
import { PrismaModule } from './prisma/prisma.module.js';
import { ContentModule } from './content/content.module.js';
import { MatchModule } from './match/match.module.js';
import { VenueModule } from './venue/venue.module.js';
import { CommunityModule } from './community/community.module.js';
import { ModerationModule } from './moderation/moderation.module.js';
import { AdminModule } from './admin/admin.module.js';

@Module({
  imports: [
    ConfigModule.forRoot({ isGlobal: true, validate: validateEnv }),
    // Cron jobs (match sync, Phase 7); registered once, here in the root module
    ScheduleModule.forRoot(),
    PrismaModule,
    IdentityModule,
    ContentModule,
    MatchModule,
    VenueModule,
    CommunityModule,
    ModerationModule,
    // Dashboard, user accounts and the audit log of the administration (A-21)
    AdminModule,
  ],
  controllers: [HealthController],
})
export class AppModule {}
