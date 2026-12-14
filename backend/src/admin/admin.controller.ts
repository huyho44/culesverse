import { Body, Controller, Get, Param, Patch, Query } from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { UserRole } from '@prisma/client';
import type { AuthUser } from '../common/auth/auth-user.js';
import { CurrentUser, Roles } from '../common/auth/decorators.js';
import { PaginationQueryDto } from '../common/pagination/pagination.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { AdminDashboardService } from './admin-dashboard.service.js';
import { AdminUserService } from './admin-user.service.js';
import { AuditService } from './audit.service.js';
import { AdminUserListQueryDto, UpdateUserDto } from './dto/admin-user.dto.js';

/**
 * The administrator's overview, user accounts and audit log (A-21). Administrators only (NFR-06).
 */
@ApiTags('Admin')
@ApiBearerAuth()
@Roles(UserRole.ADMIN)
@Controller('admin')
export class AdminController {
  constructor(
    private readonly dashboard: AdminDashboardService,
    private readonly users: AdminUserService,
    private readonly audit: AuditService,
  ) {}

  /** GET /api/v1/admin/dashboard -> counts of the work waiting, last syncs, latest activity */
  @Get('dashboard')
  getDashboard() {
    return this.dashboard.get();
  }

  /** GET /api/v1/admin/users?q=&role=&status= -> { items, nextCursor } */
  @Get('users')
  listUsers(@Query() query: AdminUserListQueryDto) {
    return this.users.list(query);
  }

  /** PATCH /api/v1/admin/users/:id {"role"} or {"status"}; 409 for the caller's own account */
  @Patch('users/:id')
  updateUser(
    @CurrentUser() user: AuthUser,
    @Param('id', ParseIdPipe) id: string,
    @Body() dto: UpdateUserDto,
  ) {
    return this.users.update(user.id, id, dto);
  }

  /** GET /api/v1/admin/audit-log -> every entry, newest first */
  @Get('audit-log')
  auditLog(@Query() query: PaginationQueryDto) {
    return this.audit.list(query);
  }
}

/** Moderators read the moderation part of the audit log, so two of them do not handle one case twice. */
@ApiTags('Moderation')
@ApiBearerAuth()
@Roles(UserRole.MODERATOR)
@Controller('moderation/audit-log')
export class ModerationAuditController {
  constructor(private readonly audit: AuditService) {}

  /** GET /api/v1/moderation/audit-log -> moderation entries only, newest first */
  @Get()
  list(@Query() query: PaginationQueryDto) {
    return this.audit.list(query, 'MODERATION');
  }
}
