import { Controller, HttpCode, HttpStatus, Post } from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { UserRole } from '@prisma/client';
import type { AuthUser } from '../../common/auth/auth-user.js';
import { CurrentUser, Roles } from '../../common/auth/decorators.js';
import { AppException } from '../../common/errors/app.exception.js';
import { ErrorCode } from '../../common/errors/error-codes.js';
import {
  NewsImportAlreadyRunningError,
  NewsImportService,
} from './news-import.service.js';

/**
 * Run the news import now instead of waiting for the schedule (first import, demo).
 * Works even when NEWS_IMPORT_ENABLED=false. Administrators only. Not in the original
 * endpoint catalog (change log A-10).
 */
@ApiTags('Admin')
@ApiBearerAuth()
@Roles(UserRole.ADMIN)
@Controller('admin/news-import')
export class AdminNewsImportController {
  constructor(private readonly news: NewsImportService) {}

  /** POST /api/v1/admin/news-import -> { created, status, sources: [{ publisher, found, created, error? }] } */
  @Post()
  @HttpCode(HttpStatus.OK) // an action, nothing is created at this URL
  async run(@CurrentUser() user: AuthUser) {
    try {
      return await this.news.importAll(user.id);
    } catch (err) {
      if (err instanceof NewsImportAlreadyRunningError) {
        throw AppException.conflict(ErrorCode.CONFLICT, err.message);
      }
      throw err;
    }
  }
}
