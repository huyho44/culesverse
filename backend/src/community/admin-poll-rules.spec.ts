import { PollStatus } from '@prisma/client';
import { pollChangeError } from './admin-poll-rules.js';

const { DRAFT, OPEN, CLOSED } = PollStatus;

describe('pollChangeError (FR-27 poll lifecycle)', () => {
  it('allows DRAFT -> OPEN -> CLOSED', () => {
    expect(
      pollChangeError(DRAFT, { status: OPEN, changesOptions: false }),
    ).toBeNull();
    expect(
      pollChangeError(OPEN, { status: CLOSED, changesOptions: false }),
    ).toBeNull();
  });

  it('allows "changing" to the same status (idempotent PATCH)', () => {
    expect(
      pollChangeError(OPEN, { status: OPEN, changesOptions: false }),
    ).toBeNull();
  });

  it('refuses going back or skipping a step', () => {
    expect(
      pollChangeError(OPEN, { status: DRAFT, changesOptions: false }),
    ).not.toBeNull();
    expect(
      pollChangeError(DRAFT, { status: CLOSED, changesOptions: false }),
    ).not.toBeNull();
  });

  it('allows new options only while the poll is a draft', () => {
    expect(pollChangeError(DRAFT, { changesOptions: true })).toBeNull();
    expect(pollChangeError(OPEN, { changesOptions: true })).not.toBeNull();
  });

  it('freezes a closed poll so its results are kept', () => {
    expect(
      pollChangeError(CLOSED, { status: OPEN, changesOptions: false }),
    ).not.toBeNull();
    expect(pollChangeError(CLOSED, { changesOptions: false })).not.toBeNull();
  });
});
