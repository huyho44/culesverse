import { Module } from '@nestjs/common';
import { APP_INTERCEPTOR } from '@nestjs/core';
import {
  AdminController,
  ModerationAuditController,
} from './admin.controller.js';
import { AdminDashboardService } from './admin-dashboard.service.js';
import { AdminUserService } from './admin-user.service.js';
import { AuditInterceptor } from './audit.interceptor.js';
import { AuditService } from './audit.service.js';

/**
 * Administration across modules (A-21): dashboard, user accounts and the audit log. The audit
 * interceptor is global: it records every successful write under /admin and /moderation, so the
 * feature modules need no change to be logged.
 */
@Module({
  controllers: [AdminController, ModerationAuditController],
  providers: [
    AuditService,
    AdminUserService,
    AdminDashboardService,
    { provide: APP_INTERCEPTOR, useClass: AuditInterceptor },
  ],
})
export class AdminModule {}
