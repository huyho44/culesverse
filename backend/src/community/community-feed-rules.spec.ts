import { MatchStatus } from '@prisma/client';
import { encodeCursor } from '../common/pagination/pagination.js';
import {
  excerpt,
  matchBackground,
  orderMatchThreads,
  orderTopics,
  parseOffsetCursor,
} from './community-feed-rules.js';

const now = new Date('2026-12-11T12:00:00Z');
const inDays = (d: number) => new Date(now.getTime() + d * 24 * 3600e3);
const thread = (id: string, status: MatchStatus, days: number) => ({
  id,
  match: { status, kickoffAt: inDays(days) },
});

describe('orderMatchThreads', () => {
  it('lists live, then upcoming soonest first, then the rest most recent first', () => {
    const rows = [
      thread('finished-old', MatchStatus.FINISHED, -9),
      thread('upcoming-later', MatchStatus.SCHEDULED, 6),
      thread('live', MatchStatus.LIVE, -0.03),
      thread('finished-recent', MatchStatus.FINISHED, -2),
      thread('upcoming-soon', MatchStatus.SCHEDULED, 3),
      thread('cancelled', MatchStatus.CANCELLED, -30),
    ];
    expect(orderMatchThreads(rows, now)).toEqual([
      'live',
      'upcoming-soon',
      'upcoming-later',
      'finished-recent',
      'finished-old',
      'cancelled',
    ]);
  });

  it('leaves out matches more than 7 days away, and threads without a match', () => {
    const rows = [
      thread('in-10-days', MatchStatus.SCHEDULED, 10),
      thread('postponed-far', MatchStatus.POSTPONED, 14),
      { id: 'no-match', match: null },
      thread('in-7-days', MatchStatus.SCHEDULED, 7),
    ];
    expect(orderMatchThreads(rows, now)).toEqual(['in-7-days']);
  });
});

describe('orderTopics', () => {
  it('puts the latest activity first: newest comment, or creation without comments', () => {
    const rows = [
      { id: 'a', createdAt: inDays(-10), lastCommentAt: inDays(-0.1) },
      { id: 'b', createdAt: inDays(-1), lastCommentAt: null },
      { id: 'c', createdAt: inDays(-3), lastCommentAt: inDays(-2) },
    ];
    expect(orderTopics(rows)).toEqual(['a', 'b', 'c']);
  });
});

describe('parseOffsetCursor', () => {
  it('reads { o } and starts at 0 without a cursor', () => {
    expect(parseOffsetCursor(undefined)).toBe(0);
    expect(parseOffsetCursor(encodeCursor({ o: 20 }))).toBe(20);
  });

  it('rejects anything else with 400 cursor INVALID', () => {
    for (const bad of [
      encodeCursor({ o: -1 }),
      encodeCursor({ o: 1.5 }),
      encodeCursor({ c: '2026-01-01', id: 'x' }),
      'not-base64-json',
    ]) {
      expect(() => parseOffsetCursor(bad)).toThrow();
    }
  });
});

describe('matchBackground', () => {
  const club = {
    stadium: 'Spotify Camp Nou',
    stadiumImageUrl: 'https://img/campnou.png',
  };

  it('uses the stadium photo when the match is played at the club’s stadium', () => {
    expect(matchBackground(' spotify camp nou ', club)).toBe(
      'https://img/campnou.png',
    );
  });

  it('is null away from home, without a stadium name, or without a photo', () => {
    expect(matchBackground('Estadio de la Cerámica', club)).toBeNull();
    expect(matchBackground(null, club)).toBeNull();
    expect(
      matchBackground('Spotify Camp Nou', { ...club, stadiumImageUrl: null }),
    ).toBeNull();
    expect(matchBackground('Spotify Camp Nou', null)).toBeNull();
  });
});

describe('excerpt', () => {
  it('keeps short text, flattens line breaks, cuts long text at a word', () => {
    expect(excerpt('Visca\n\nBarça')).toBe('Visca Barça');
    const long = 'word '.repeat(40);
    const out = excerpt(long, 30);
    expect(out.endsWith('…')).toBe(true);
    expect(out.length).toBeLessThanOrEqual(31);
    expect(out).not.toMatch(/wor…$/);
  });
});
