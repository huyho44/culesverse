import { Controller, HttpCode, HttpStatus, Param, Post } from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { UserRole } from '@prisma/client';
import { Roles } from '../../common/auth/decorators.js';
import { AppException } from '../../common/errors/app.exception.js';
import { ErrorCode } from '../../common/errors/error-codes.js';
import { ParseIdPipe } from '../../common/validation/parse-id.pipe.js';
import { PrismaService } from '../../prisma/prisma.service.js';
import { ClubSyncService } from './club-sync.service.js';
import { ProviderError } from './football-provider.js';
import { HeadToHeadSyncService } from './h2h-sync.service.js';
import {
  MatchSyncService,
  SyncAlreadyRunningError,
} from './match-sync.service.js';

/**
 * Run a sync now instead of waiting for the schedule (first import, demo, debugging).
 * Works even when SYNC_ENABLED=false. Administrators only. Not in the original endpoint
 * catalog (change log). Every call spends provider quota, so it is never public.
 */
@ApiTags('Admin')
@ApiBearerAuth()
@Roles(UserRole.ADMIN)
@Controller('admin/sync')
export class AdminSyncController {
  constructor(
    private readonly sync: MatchSyncService,
    private readonly club: ClubSyncService,
    private readonly h2h: HeadToHeadSyncService,
    private readonly prisma: PrismaService,
  ) {}

  /** POST /api/v1/admin/sync/fixtures -> { fixtures }  (1 provider request) */
  @Post('fixtures')
  @HttpCode(HttpStatus.OK)
  fixtures() {
    return this.guard(() => this.sync.syncFixtures());
  }

  /** POST /api/v1/admin/sync/details -> { due, synced }: the 15-minute job, run now (1 request per due match) */
  @Post('details')
  @HttpCode(HttpStatus.OK)
  details() {
    return this.guard(() => this.sync.syncDueDetails());
  }

  /**
   * POST /api/v1/admin/sync/backfill -> { synced, remaining, stoppedBy }
   * Details of up to 10 finished matches imported without them (1 request each, about 1 minute).
   */
  @Post('backfill')
  @HttpCode(HttpStatus.OK)
  backfill() {
    return this.guard(() => this.sync.syncMissingDetails());
  }

  /** POST /api/v1/admin/sync/standings -> { competitions, updated }  (1 request per competition) */
  @Post('standings')
  @HttpCode(HttpStatus.OK)
  standings() {
    return this.guard(() => this.sync.syncStandings());
  }

  /**
   * POST /api/v1/admin/sync/club -> { coach, players, inSquad, statRows, newTransfers }
   * Club profile, coach, squad, players' numbers and transfers (about 6 requests, change log A-11).
   */
  @Post('club')
  @HttpCode(HttpStatus.OK)
  clubInfo() {
    return this.guard(() => this.club.syncClub());
  }

  /**
   * POST /api/v1/admin/sync/h2h -> { opponents, due, synced, stoppedBy }
   * Earlier meetings with this season's opponents (1 request per due opponent, change log A-12).
   */
  @Post('h2h')
  @HttpCode(HttpStatus.OK)
  headToHead() {
    return this.guard(() => this.h2h.syncHeadToHead());
  }

  /** POST /api/v1/admin/sync/matches/:matchId -> statistics, events, lineups of one match (1 request) */
  @Post('matches/:matchId')
  @HttpCode(HttpStatus.OK)
  async match(@Param('matchId', ParseIdPipe) matchId: string) {
    const match = await this.prisma.match.findUnique({
      where: { id: matchId },
      select: { providerRef: true },
    });
    if (!match) throw AppException.notFound('Match');
    if (match.providerRef.startsWith('seed-')) {
      throw AppException.badRequest(
        'This match is seed data and does not exist at the provider.',
        [{ field: 'matchId', issue: 'NOT_IMPORTED' }],
      );
    }
    return this.guard(() => this.sync.syncMatch(match.providerRef));
  }

  /** Provider problems become 503 SERVICE_UNAVAILABLE (Table 5.2.1), a running job 409. */
  private async guard<T>(job: () => Promise<T>): Promise<T> {
    try {
      return await job();
    } catch (err) {
      if (err instanceof ProviderError) {
        throw new AppException(
          HttpStatus.SERVICE_UNAVAILABLE,
          ErrorCode.SERVICE_UNAVAILABLE,
          err.message,
        );
      }
      if (err instanceof SyncAlreadyRunningError) {
        throw AppException.conflict(ErrorCode.CONFLICT, err.message);
      }
      throw err;
    }
  }
}
