import {
  Body,
  Controller,
  Get,
  HttpCode,
  HttpStatus,
  Param,
  Post,
  Query,
} from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { UserRole } from '@prisma/client';
import type { AuthUser } from '../common/auth/auth-user.js';
import { CurrentUser, Roles } from '../common/auth/decorators.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { DecisionDto, ReportQueueQueryDto } from './dto/moderation.dto.js';
import { ModerationService } from './moderation.service.js';

/**
 * Moderator-only (FR-24, NFR-06). @Roles on the class covers every route:
 * RolesGuard answers 403 FORBIDDEN to any other role before the handler runs,
 * so nothing is read or changed.
 */
@ApiTags('Moderation')
@ApiBearerAuth()
@Roles(UserRole.MODERATOR)
@Controller('moderation/reports')
export class ModerationController {
  constructor(private readonly moderation: ModerationService) {}

  /** GET /api/v1/moderation/reports?status=PENDING -> { items, nextCursor } */
  @Get()
  queue(@Query() query: ReportQueueQueryDto) {
    return this.moderation.queue(query);
  }

  /** POST /api/v1/moderation/reports/:reportId/decision -> 200  (C-09: records a decision, creates no resource) */
  @Post(':reportId/decision')
  @HttpCode(HttpStatus.OK)
  decide(
    @Param('reportId', ParseIdPipe) reportId: string,
    @CurrentUser() user: AuthUser,
    @Body() dto: DecisionDto,
  ) {
    return this.moderation.decide(reportId, user.id, dto);
  }
}
