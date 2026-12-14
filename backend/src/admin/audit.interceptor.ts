import {
  CallHandler,
  ExecutionContext,
  Injectable,
  NestInterceptor,
} from '@nestjs/common';
import type { Request } from 'express';
import { mergeMap, Observable } from 'rxjs';
import { auditEntry } from './audit-rules.js';
import { AuditService } from './audit.service.js';

const PREFIX = /^\/?api\/v1\//;

/**
 * Global interceptor (A-21): after a write under /admin or /moderation succeeded, it adds an entry
 * to the audit log. Runs after the guards, so only administrators and moderators get here; a
 * request that throws (400, 403, 409...) never reaches this point and is not logged.
 * The entry is written before the answer is sent, so the log is complete when the app reads it.
 */
@Injectable()
export class AuditInterceptor implements NestInterceptor {
  constructor(private readonly audit: AuditService) {}

  intercept(context: ExecutionContext, next: CallHandler): Observable<unknown> {
    if (context.getType() !== 'http') return next.handle();
    const req = context.switchToHttp().getRequest<Request>();
    return next.handle().pipe(
      mergeMap(async (response: unknown) => {
        const user = req.user;
        if (!user) return response;
        const entry = auditEntry({
          method: req.method,
          path: req.path.replace(PREFIX, ''),
          body: req.body,
          response,
        });
        if (entry) await this.audit.record(user.id, entry);
        return response;
      }),
    );
  }
}
