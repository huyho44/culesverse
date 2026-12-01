import { Module } from '@nestjs/common';
import { ConfigModule } from '@nestjs/config';
import { validateEnv } from './config/env.validation.js';
import { HealthController } from './health/health.controller.js';
import { IdentityModule } from './identity/identity.module.js';
import { PrismaModule } from './prisma/prisma.module.js';
import { ContentModule } from './content/content.module.js';
import { MatchModule } from './match/match.module.js';
import { VenueModule } from './venue/venue.module.js';
import { CommunityModule } from './community/community.module.js';

@Module({
  imports: [
    ConfigModule.forRoot({ isGlobal: true, validate: validateEnv }),
    PrismaModule,
    IdentityModule,
    ContentModule,
    MatchModule,
    VenueModule,
    CommunityModule,
    // Next phases: ModerationModule
  ],
  controllers: [HealthController],
})
export class AppModule {}
