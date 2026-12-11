import { MatchStatus } from '@prisma/client';
import { decodeCursor } from '../common/pagination/pagination.js';
import { AppException } from '../common/errors/app.exception.js';

/**
 * Pure rules of the Community lists (change log A-13), unit tested in community-feed-rules.spec.ts.
 */

const DAY_MS = 24 * 60 * 60 * 1000;

/** Match threads further away than this are not listed yet (no season-long list of empty threads). */
export const MATCH_THREAD_HORIZON_MS = 7 * DAY_MS;

export interface MatchThreadRow {
  id: string;
  match: { status: MatchStatus; kickoffAt: Date } | null;
}

/**
 * Order of GET /discussions?type=MATCH, what a fan wants to see first:
 * 1. live matches;
 * 2. upcoming matches of the next 7 days, soonest first;
 * 3. every other match (finished, cancelled...), most recent first.
 * Upcoming matches further than 7 days away are left out. Ties: id, so the order is stable.
 */
export function orderMatchThreads(rows: MatchThreadRow[], now: Date): string[] {
  const horizon = now.getTime() + MATCH_THREAD_HORIZON_MS;
  const bucket = (r: MatchThreadRow) => {
    const m = r.match!;
    if (m.status === MatchStatus.LIVE) return 0;
    return m.kickoffAt.getTime() > now.getTime() ? 1 : 2;
  };
  return rows
    .filter(
      (r) =>
        r.match !== null &&
        (r.match.status === MatchStatus.LIVE ||
          r.match.kickoffAt.getTime() <= horizon),
    )
    .map((r) => ({ r, b: bucket(r), t: r.match!.kickoffAt.getTime() }))
    .sort(
      (x, y) =>
        x.b - y.b ||
        (x.b === 1 ? x.t - y.t : y.t - x.t) ||
        x.r.id.localeCompare(y.r.id),
    )
    .map(({ r }) => r.id);
}

/**
 * Order of GET /discussions?type=TOPIC: latest activity first. The activity of a topic is its
 * newest visible comment, or when it was opened if nobody has commented yet.
 */
export function orderTopics(
  rows: { id: string; createdAt: Date; lastCommentAt: Date | null }[],
): string[] {
  const activity = (r: (typeof rows)[number]) =>
    Math.max(r.createdAt.getTime(), r.lastCommentAt?.getTime() ?? 0);
  return [...rows]
    .sort((a, b) => activity(b) - activity(a) || b.id.localeCompare(a.id))
    .map((r) => r.id);
}

/**
 * These two lists are ordered by computed values, so their cursor is a position: { o: offset }.
 * They stay short (one season's match threads, a handful of topics), so this is cheap.
 */
export function parseOffsetCursor(cursor: string | undefined): number {
  if (!cursor) return 0;
  const o = decodeCursor<{ o: unknown }>(cursor).o;
  if (typeof o !== 'number' || !Number.isInteger(o) || o < 0) {
    throw AppException.badRequest('Invalid cursor.', [
      { field: 'cursor', issue: 'INVALID' },
    ]);
  }
  return o;
}

/**
 * The picture behind a match card (change log M-08): the club's stadium photo when the match
 * is played there, otherwise null (the app then draws the club-colour stripes).
 * Compared by stadium name, which the match sync and the club sync both take from the provider.
 */
export function matchBackground(
  matchStadium: string | null,
  club: { stadium: string | null; stadiumImageUrl: string | null } | null,
): string | null {
  const norm = (s: string | null | undefined) =>
    s?.trim().toLowerCase() || null;
  const here = norm(matchStadium);
  return here !== null && here === norm(club?.stadium)
    ? (club?.stadiumImageUrl ?? null)
    : null;
}

/** First line of the newest comment under a thread title, cut at a word if too long. */
export function excerpt(text: string, max = 100): string {
  const flat = text.replace(/\s+/g, ' ').trim();
  if (flat.length <= max) return flat;
  const cut = flat.slice(0, max);
  const space = cut.lastIndexOf(' ');
  return `${(space > max * 0.6 ? cut.slice(0, space) : cut).trimEnd()}…`;
}
