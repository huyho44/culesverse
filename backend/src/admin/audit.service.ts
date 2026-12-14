import { Injectable, Logger } from '@nestjs/common';
import { afterCreatedAt, createdAtCursor } from '../common/admin/admin-list.js';
import { PaginationQueryDto, toPage } from '../common/pagination/pagination.js';
import { PrismaService } from '../prisma/prisma.service.js';
import type { AuditArea, AuditEntry } from './audit-rules.js';

const AUDIT_SELECT = {
  id: true,
  area: true,
  action: true,
  targetType: true,
  targetId: true,
  summary: true,
  createdAt: true,
  actor: { select: { id: true, displayName: true, role: true } },
} as const;

/** The audit log (A-21): written by AuditInterceptor, read by administrators and moderators. */
@Injectable()
export class AuditService {
  private readonly logger = new Logger(AuditService.name);

  constructor(private readonly prisma: PrismaService) {}

  /**
   * Adds one entry. A failure is logged and swallowed: the change it describes is already saved,
   * so the administrator must not see an error for it.
   */
  async record(actorId: string, entry: AuditEntry): Promise<void> {
    try {
      await this.prisma.auditLog.create({ data: { actorId, ...entry } });
    } catch (err) {
      this.logger.error(
        `Audit entry not saved (${entry.area} ${entry.action} ${entry.targetType}): ${(err as Error).message}`,
      );
    }
  }

  /** Newest first; [area] undefined = every area (administrators). */
  async list(query: PaginationQueryDto, area?: AuditArea) {
    const rows = await this.prisma.auditLog.findMany({
      where: { area, ...afterCreatedAt(query.cursor) },
      orderBy: [{ createdAt: 'desc' }, { id: 'desc' }],
      take: query.limit + 1,
      select: AUDIT_SELECT,
    });
    return toPage(rows, query.limit, createdAtCursor);
  }
}
