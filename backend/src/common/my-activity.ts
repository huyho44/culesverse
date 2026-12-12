import { Prisma, PublishStatus } from '@prisma/client';

/**
 * What belongs to "my activity" on the Profile tab. Shared by the counters (Identity module)
 * and the lists (Venue module), so a number always equals the list behind it.
 */

/** Every party the user registered for, also past and cancelled ones; never a draft. */
export const myPartyWhere = (userId: string) =>
  ({
    userId,
    watchParty: { status: { not: PublishStatus.DRAFT } },
  }) satisfies Prisma.AttendanceWhereInput;

/**
 * The user's reviews of venues that can still be opened. A review hidden by a moderator is
 * included, marked by its status, because its author may know that it was hidden.
 */
export const myReviewWhere = (userId: string) =>
  ({
    userId,
    venue: { status: PublishStatus.PUBLISHED },
  }) satisfies Prisma.VenueReviewWhereInput;
