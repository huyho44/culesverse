import { Controller, HttpCode, HttpStatus, Post } from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { UserRole } from '@prisma/client';
import type { AuthUser } from '../../common/auth/auth-user.js';
import { CurrentUser, Roles } from '../../common/auth/decorators.js';
import { AppException } from '../../common/errors/app.exception.js';
import { ErrorCode } from '../../common/errors/error-codes.js';
import {
  HighlightImportAlreadyRunningError,
  HighlightImportService,
} from './highlight-import.service.js';

/**
 * Run the highlight import now instead of waiting for the schedule (first import, demo).
 * Works even when HIGHLIGHT_IMPORT_ENABLED=false. Administrators only. Not in the original
 * endpoint catalog (change log A-16).
 */
@ApiTags('Admin')
@ApiBearerAuth()
@Roles(UserRole.ADMIN)
@Controller('admin/highlight-import')
export class AdminHighlightImportController {
  constructor(private readonly highlights: HighlightImportService) {}

  /** POST /api/v1/admin/highlight-import -> { created, feed, unmatched: [title] } */
  @Post()
  @HttpCode(HttpStatus.OK) // an action, nothing is created at this URL
  async run(@CurrentUser() user: AuthUser) {
    try {
      return await this.highlights.importAll(user.id);
    } catch (err) {
      if (err instanceof HighlightImportAlreadyRunningError) {
        throw AppException.conflict(ErrorCode.CONFLICT, err.message);
      }
      throw err;
    }
  }
}
