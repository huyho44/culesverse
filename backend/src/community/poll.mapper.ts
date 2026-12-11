import { PollKind, PollStatus } from '@prisma/client';

/** Pure helpers for polls, unit tested in poll.mapper.spec.ts. */

/**
 * A poll stored as OPEN stops accepting votes once its closesAt has passed,
 * even before an administrator closes it. The API always reports this effective status.
 */
export function effectivePollStatus(
  status: PollStatus,
  closesAt: Date | null,
  now: Date = new Date(),
): PollStatus {
  if (
    status === PollStatus.OPEN &&
    closesAt &&
    closesAt.getTime() <= now.getTime()
  ) {
    return PollStatus.CLOSED;
  }
  return status;
}

export interface PollRow {
  id: string;
  question: string;
  status: PollStatus;
  closesAt: Date | null;
  kind: PollKind;
  matchId: string | null;
  createdAt: Date;
  options: { id: string; label: string; voteCount: number }[];
}

/**
 * FR-21: "Results are shown after the user votes and after the poll closes."
 * Before that, vote counts are null so they cannot influence the vote.
 * myVote is the option the caller chose (null for guests and users who have not voted).
 */
export function toPollDto(
  poll: PollRow,
  myVote: string | null,
  now: Date = new Date(),
) {
  const status = effectivePollStatus(poll.status, poll.closesAt, now);
  const resultsVisible = status === PollStatus.CLOSED || myVote !== null;
  return {
    id: poll.id,
    question: poll.question,
    status,
    closesAt: poll.closesAt,
    // change log A-13: MANUAL (an administrator) or MATCH_PREDICTION / MATCH_MOTM (the community job)
    kind: poll.kind,
    matchId: poll.matchId,
    createdAt: poll.createdAt,
    myVote,
    resultsVisible,
    totalVotes: resultsVisible
      ? poll.options.reduce((sum, o) => sum + o.voteCount, 0)
      : null,
    options: poll.options.map((o) => ({
      id: o.id,
      label: o.label,
      voteCount: resultsVisible ? o.voteCount : null,
    })),
  };
}
