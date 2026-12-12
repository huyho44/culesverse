import { Module } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { APP_GUARD } from '@nestjs/core';
import { JwtModule } from '@nestjs/jwt';
import { JwtAuthGuard } from '../common/auth/jwt-auth.guard.js';
import { RolesGuard } from '../common/auth/roles.guard.js';
import { AuthController } from './auth.controller.js';
import { AuthService } from './auth.service.js';
import { AvatarService } from './avatar.service.js';
import { LoginAttemptsService } from './login-attempts.service.js';
import { MeController } from './me.controller.js';
import { ProfileSummaryService } from './profile-summary.service.js';
import { ProfileService } from './profile.service.js';
import { TokenService } from './token.service.js';
import { UserAvatarController } from './user-avatar.controller.js';

@Module({
  imports: [
    JwtModule.registerAsync({
      inject: [ConfigService],
      useFactory: (config: ConfigService) => ({
        secret: config.getOrThrow<string>('JWT_ACCESS_SECRET'),
        signOptions: { algorithm: 'HS256', expiresIn: config.getOrThrow<number>('JWT_ACCESS_TTL_SECONDS') },
        verifyOptions: { algorithms: ['HS256'] },
      }),
    }),
  ],
  controllers: [AuthController, MeController, UserAvatarController],
  providers: [
    AuthService,
    TokenService,
    ProfileService,
    ProfileSummaryService,
    AvatarService,
    LoginAttemptsService,
    // Global guards, in this order, for EVERY route of the application:
    // 1. who are you? (token)   2. are you allowed? (role)
    { provide: APP_GUARD, useClass: JwtAuthGuard },
    { provide: APP_GUARD, useClass: RolesGuard },
  ],
  // The Moderation module removes offensive pictures through AvatarService.
  exports: [AvatarService],
})
export class IdentityModule {}
