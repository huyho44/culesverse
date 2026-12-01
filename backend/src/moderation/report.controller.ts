import { Body, Controller, Post } from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import type { AuthUser } from '../common/auth/auth-user.js';
import { CurrentUser } from '../common/auth/decorators.js';
import { CreateReportDto } from './dto/moderation.dto.js';
import { ReportService } from './report.service.js';

/** Any signed-in user can report (no @Public, no @Roles). */
@ApiTags('Moderation')
@ApiBearerAuth()
@Controller('reports')
export class ReportController {
  constructor(private readonly reports: ReportService) {}

  /** POST /api/v1/reports -> 201 { id, status: "PENDING", createdAt }  (C-08) */
  @Post()
  create(@CurrentUser() user: AuthUser, @Body() dto: CreateReportDto) {
    return this.reports.create(user.id, dto);
  }
}
