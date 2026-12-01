import { PollStatus } from '@prisma/client';

/**
 * Lifecycle of a poll (FR-27): DRAFT -> OPEN -> CLOSED, one way only.
 * - A draft can be edited freely and opened.
 * - An open poll can be closed; its question and closing time can still be corrected,
 *   but not its options (votes already point at them).
 * - A closed poll keeps its final results: nothing changes any more ("closing a poll
 *   stops further voting and retains its results").
 * Pure functions, unit tested in admin-poll-rules.spec.ts.
 */

const NEXT: Record<PollStatus, PollStatus[]> = {
  [PollStatus.DRAFT]: [PollStatus.OPEN],
  [PollStatus.OPEN]: [PollStatus.CLOSED],
  [PollStatus.CLOSED]: [],
};

/** null when allowed, otherwise the reason (sent as a 409 message). */
export function pollChangeError(
  current: PollStatus, // effective status (an expired OPEN poll counts as CLOSED)
  change: { status?: PollStatus; changesOptions: boolean },
): string | null {
  if (current === PollStatus.CLOSED) {
    return 'A closed poll keeps its final results and can no longer change.';
  }
  if (change.changesOptions && current !== PollStatus.DRAFT) {
    return 'Options can only change while the poll is a draft.';
  }
  if (
    change.status !== undefined &&
    change.status !== current &&
    !NEXT[current].includes(change.status)
  ) {
    return `A ${current} poll cannot become ${change.status}.`;
  }
  return null;
}
