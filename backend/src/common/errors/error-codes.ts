// Error codes from Table "HTTP status codes and error codes" (report, Section 5.2).
// The Android app switches on these codes, never on the message text.
export const ErrorCode = {
  VALIDATION_FAILED: 'VALIDATION_FAILED',
  UNAUTHENTICATED: 'UNAUTHENTICATED',
  TOKEN_EXPIRED: 'TOKEN_EXPIRED',
  INVALID_CREDENTIALS: 'INVALID_CREDENTIALS',
  FORBIDDEN: 'FORBIDDEN',
  NOT_FOUND: 'NOT_FOUND',
  // 409 – duplicates
  CONFLICT: 'CONFLICT',
  EMAIL_TAKEN: 'EMAIL_TAKEN',
  ALREADY_REVIEWED: 'ALREADY_REVIEWED',
  ALREADY_VOTED: 'ALREADY_VOTED',
  ALREADY_REPORTED: 'ALREADY_REPORTED',
  ALREADY_ATTEMPTED: 'ALREADY_ATTEMPTED',
  // 409 – state no longer allows the action
  PARTY_STARTED: 'PARTY_STARTED',
  DISCUSSION_CLOSED: 'DISCUSSION_CLOSED',
  POLL_CLOSED: 'POLL_CLOSED',
  // change log A-13: only today's daily quiz can be taken
  QUIZ_CLOSED: 'QUIZ_CLOSED',
  REPORT_RESOLVED: 'REPORT_RESOLVED',
  // other
  RATE_LIMITED: 'RATE_LIMITED',
  INTERNAL_ERROR: 'INTERNAL_ERROR',
  SERVICE_UNAVAILABLE: 'SERVICE_UNAVAILABLE',
} as const;

export type ErrorCode = (typeof ErrorCode)[keyof typeof ErrorCode];
