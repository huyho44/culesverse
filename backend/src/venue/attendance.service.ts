import { Injectable } from '@nestjs/common';
import { Prisma, PublishStatus } from '@prisma/client';
import { AppException } from '../common/errors/app.exception.js';
import { ErrorCode } from '../common/errors/error-codes.js';
import { PrismaService } from '../prisma/prisma.service.js';

/** Response of both PUT and DELETE (contract C-05): only the caller's own state and the total. */
export interface AttendanceState {
  watchPartyId: string;
  attending: boolean;
  attendeeCount: number;
}

/**
 * FR-13, contract C-05. Registration is a non-binding intention, not a ticket,
 * so capacity is shown but not enforced.
 * Both operations are idempotent: repeating them never changes the count twice.
 */
@Injectable()
export class AttendanceService {
  constructor(private readonly prisma: PrismaService) {}

  /** PUT: register the caller (no-op if already registered). */
  async attend(watchPartyId: string, userId: string): Promise<AttendanceState> {
    return this.prisma.$transaction(async (tx) => {
      await this.ensureOpen(tx, watchPartyId);

      // INSERT ... ON CONFLICT DO NOTHING: the primary key (watch_party_id, user_id)
      // guarantees one row per user, even when two requests arrive at the same time.
      const inserted = await tx.attendance.createMany({
        data: [{ watchPartyId, userId }],
        skipDuplicates: true,
      });

      // The counter changes in the same transaction, and only if a row was really added.
      const party = await tx.watchParty.update({
        where: { id: watchPartyId },
        data: inserted.count === 1 ? { attendeeCount: { increment: 1 } } : {},
        select: { attendeeCount: true },
      });
      return {
        watchPartyId,
        attending: true,
        attendeeCount: party.attendeeCount,
      };
    });
  }

  /** DELETE: cancel the caller's registration (no-op if not registered). */
  async cancel(watchPartyId: string, userId: string): Promise<AttendanceState> {
    return this.prisma.$transaction(async (tx) => {
      await this.ensureOpen(tx, watchPartyId);

      const removed = await tx.attendance.deleteMany({
        where: { watchPartyId, userId },
      });

      const party = await tx.watchParty.update({
        where: { id: watchPartyId },
        data: removed.count === 1 ? { attendeeCount: { decrement: 1 } } : {},
        select: { attendeeCount: true },
      });
      return {
        watchPartyId,
        attending: false,
        attendeeCount: party.attendeeCount,
      };
    });
  }

  /**
   * The party must be listed publicly (published, at a published venue) and not started.
   * A withdrawn or draft party answers 404, like in GET /watch-parties.
   */
  private async ensureOpen(tx: Prisma.TransactionClient, watchPartyId: string) {
    const party = await tx.watchParty.findFirst({
      where: {
        id: watchPartyId,
        status: PublishStatus.PUBLISHED,
        venue: { status: PublishStatus.PUBLISHED },
      },
      select: { startsAt: true },
    });
    if (!party) throw AppException.notFound('Watch party');
    if (party.startsAt.getTime() <= Date.now()) {
      throw AppException.conflict(
        ErrorCode.PARTY_STARTED,
        'The watch party has started; attendance can no longer change.',
      );
    }
  }
}
