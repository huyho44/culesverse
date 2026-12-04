import { MatchStatus } from '@prisma/client';
import {
  H2H_REFRESH_DAYS,
  h2hDue,
  MATCH_LENGTH_MS,
  needsDetails,
} from './sync-rules.js';

const now = new Date('2026-12-06T21:00:00Z');
const hoursAgo = (h: number) => new Date(now.getTime() - h * 60 * 60 * 1000);
const match = (
  status: MatchStatus,
  kickoffAt: Date,
  detailsSyncedAt: Date | null = null,
) => ({ status, kickoffAt, detailsSyncedAt });

describe('needsDetails (quota-aware selection of the details job)', () => {
  it('always refreshes a live match', () => {
    expect(
      needsDetails(match(MatchStatus.LIVE, hoursAgo(1), hoursAgo(0.25)), now),
    ).toBe(true);
  });

  it('checks a scheduled match whose kick-off has just passed, but not future or stale ones', () => {
    expect(needsDetails(match(MatchStatus.SCHEDULED, hoursAgo(0.5)), now)).toBe(
      true,
    );
    expect(needsDetails(match(MatchStatus.SCHEDULED, hoursAgo(-1)), now)).toBe(
      false,
    );
    expect(needsDetails(match(MatchStatus.SCHEDULED, hoursAgo(5)), now)).toBe(
      false,
    );
  });

  it('fetches a finished match until one fetch happened after the final whistle', () => {
    const kickoff = hoursAgo(3);
    const duringMatch = new Date(kickoff.getTime() + 80 * 60 * 1000);
    const afterMatch = new Date(
      kickoff.getTime() + MATCH_LENGTH_MS + 60 * 1000,
    );
    expect(needsDetails(match(MatchStatus.FINISHED, kickoff, null), now)).toBe(
      true,
    );
    expect(
      needsDetails(match(MatchStatus.FINISHED, kickoff, duringMatch), now),
    ).toBe(true);
    expect(
      needsDetails(match(MatchStatus.FINISHED, kickoff, afterMatch), now),
    ).toBe(false);
  });

  it('leaves old, postponed and cancelled matches alone', () => {
    expect(needsDetails(match(MatchStatus.FINISHED, hoursAgo(100)), now)).toBe(
      false,
    );
    expect(needsDetails(match(MatchStatus.POSTPONED, hoursAgo(1)), now)).toBe(
      false,
    );
    expect(needsDetails(match(MatchStatus.CANCELLED, hoursAgo(1)), now)).toBe(
      false,
    );
  });
});

describe('h2hDue (D-05: earlier meetings, 1 request per opponent only when needed)', () => {
  const opponent = (h2hSyncedAt: Date | null, lastMeetingAt: Date | null) => ({
    h2hSyncedAt,
    lastMeetingAt,
  });

  it('fetches an opponent that was never fetched', () => {
    expect(h2hDue(opponent(null, null), now)).toBe(true);
  });

  it('fetches again after a new meeting has finished', () => {
    const meeting = hoursAgo(30);
    expect(h2hDue(opponent(hoursAgo(48), meeting), now)).toBe(true);
    // fetched during the match (before the final whistle): still due
    expect(h2hDue(opponent(hoursAgo(29), meeting), now)).toBe(true);
    // fetched after the final whistle: nothing new
    const after = new Date(meeting.getTime() + MATCH_LENGTH_MS + 1);
    expect(h2hDue(opponent(after, meeting), now)).toBe(false);
  });

  it('leaves an opponent alone until the monthly refresh', () => {
    expect(h2hDue(opponent(hoursAgo(24), null), now)).toBe(false);
    expect(
      h2hDue(opponent(hoursAgo(H2H_REFRESH_DAYS * 24 + 1), null), now),
    ).toBe(true);
  });
});
