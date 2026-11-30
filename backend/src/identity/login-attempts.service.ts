import { HttpStatus, Injectable } from '@nestjs/common';
import { AppException } from '../common/errors/app.exception.js';
import { ErrorCode } from '../common/errors/error-codes.js';

const MAX_FAILURES = 5;
const WINDOW_MS = 15 * 60 * 1000; // 15 minutes

/**
 * Blocks sign-in for an email after 5 failed attempts in 15 minutes (Table of error codes: 429).
 * Kept in memory: enough for one server instance. Restarting the server clears the counters.
 */
@Injectable()
export class LoginAttemptsService {
  private readonly failures = new Map<string, number[]>();

  assertAllowed(key: string): void {
    const recent = this.recentFailures(key);
    if (recent.length >= MAX_FAILURES) {
      const retryAfterMs = recent[0] + WINDOW_MS - Date.now();
      const minutes = Math.max(1, Math.ceil(retryAfterMs / 60000));
      throw new AppException(
        HttpStatus.TOO_MANY_REQUESTS,
        ErrorCode.RATE_LIMITED,
        `Too many failed sign-in attempts. Try again in ${minutes} minute(s).`,
      );
    }
  }

  recordFailure(key: string): void {
    const recent = this.recentFailures(key);
    recent.push(Date.now());
    this.failures.set(key, recent);
  }

  reset(key: string): void {
    this.failures.delete(key);
  }

  /** Failures inside the current 15-minute window, oldest first. */
  private recentFailures(key: string): number[] {
    const cutoff = Date.now() - WINDOW_MS;
    return (this.failures.get(key) ?? []).filter((t) => t > cutoff);
  }
}
