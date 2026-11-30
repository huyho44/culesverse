import { Controller, Get, HttpStatus } from '@nestjs/common';
import { ApiOkResponse, ApiTags } from '@nestjs/swagger';
import { Public } from '../common/auth/decorators.js';
import { AppException } from '../common/errors/app.exception.js';
import { ErrorCode } from '../common/errors/error-codes.js';
import { PrismaService } from '../prisma/prisma.service.js';

@ApiTags('Health')
@Public() // deployment checks call this without signing in
@Controller('health')
export class HealthController {
  constructor(private readonly prisma: PrismaService) {}

  /** GET /api/v1/health – used by deployment checks and to confirm the database is reachable. */
  @Get()
  @ApiOkResponse({
    schema: { example: { status: 'ok', time: '2026-11-30T09:00:00.000Z' } },
  })
  async check() {
    try {
      await this.prisma.$queryRaw`SELECT 1`;
    } catch {
      throw new AppException(
        HttpStatus.SERVICE_UNAVAILABLE,
        ErrorCode.SERVICE_UNAVAILABLE,
        'Database is not reachable.',
      );
    }
    return { status: 'ok', time: new Date().toISOString() };
  }
}
