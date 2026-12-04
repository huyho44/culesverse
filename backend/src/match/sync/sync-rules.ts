import { MatchStatus } from '@prisma/client';

/**
 * Which matches the details job should fetch now. Pure function, unit tested in sync-rules.spec.ts.
 *
 * One fixture costs 1 provider request. The Pro plan (7,500 a day) could afford more, but
 * fetching data that can no longer change is wasted, so the job only fetches these matches:
 *  - LIVE: every run (score, events and statistics move);
 *  - SCHEDULED but kick-off has passed (up to 4 hours ago): the fixtures sync runs only every
 *    hour, so this is how a match is noticed to have started;
 *  - FINISHED in the last 3 days, until one fetch has happened after the final whistle
 *    (detailsSyncedAt later than kick-off + 150 minutes), to get the final statistics.
 * Older matches are left alone; an administrator can fetch one on demand.
 */
const HOUR = 60 * 60 * 1000;
export const MATCH_LENGTH_MS = 150 * 60 * 1000; // 90' + half-time + stoppage time, generously

export function needsDetails(
  m: { status: MatchStatus; kickoffAt: Date; detailsSyncedAt: Date | null },
  now: Date,
): boolean {
  const kickoff = m.kickoffAt.getTime();
  const t = now.getTime();
  switch (m.status) {
    case MatchStatus.LIVE:
      return true;
    case MatchStatus.SCHEDULED:
      return kickoff <= t && kickoff >= t - 4 * HOUR;
    case MatchStatus.FINISHED:
      return (
        kickoff >= t - 72 * HOUR &&
        (m.detailsSyncedAt === null ||
          m.detailsSyncedAt.getTime() < kickoff + MATCH_LENGTH_MS)
      );
    default:
      return false; // POSTPONED, CANCELLED
  }
}
