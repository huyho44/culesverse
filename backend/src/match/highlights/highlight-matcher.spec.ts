import { HIGHLIGHT_ARCHIVE } from './highlight-archive.js';
import {
  findMatchOf,
  isSameTeam,
  parseChannelFeed,
  parseHighlightTitle,
} from './highlight-matcher.js';

describe('parseChannelFeed', () => {
  const entry = (id: string, title: string, published: string) =>
    `<entry><yt:videoId>${id}</yt:videoId><title>${title}</title><published>${published}</published></entry>`;

  it('reads id, title and upload time; skips entries without a usable id or date', () => {
    const xml = `<?xml version="1.0"?><feed><title>FC Barcelona</title>
      ${entry('Azj5LIjcLic', 'HIGHLIGHTS | A 2 vs 1 B', '2026-12-09T22:00:08+00:00')}
      ${entry('short', 'bad id', '2026-12-09T22:00:08+00:00')}
      ${entry('Azj5LIjcLi2', 'bad date', 'yesterday')}</feed>`;
    expect(parseChannelFeed(xml)).toEqual([
      {
        videoId: 'Azj5LIjcLic',
        title: 'HIGHLIGHTS | A 2 vs 1 B',
        publishedAt: new Date('2026-12-09T22:00:08Z'),
        durationSec: null,
      },
    ]);
  });

  it('rejects an answer that is not a feed (an HTML error page)', () => {
    expect(() => parseChannelFeed('<html><body>503</body></html>')).toThrow();
  });
});

describe('parseHighlightTitle', () => {
  it.each([
    [
      'HIGHLIGHTS | PSG 4 vs 2 FC BARCELONA | UEFA CHAMPIONS LEAGUE 26/27 🔵🔴',
      { home: 'PSG', homeScore: 4, awayScore: 2, away: 'FC BARCELONA' },
    ],
    [
      'BETIS 2 vs 5 FC BARCELONA  | LALIGA 2026/27 MD09 🔵🔴',
      { home: 'BETIS', homeScore: 2, awayScore: 5, away: 'FC BARCELONA' },
    ],
  ])('reads %s', (title, expected) => {
    expect(parseHighlightTitle(title)).toEqual(expected);
  });

  it.each([
    'FC BARCELONA 3 vs 0 ASTON VILLA | THREE GOALS, THREE POINTS | Un Dia De Partit 🔵🔴',
    'FULL MATCH | FC BARCELONA 3 vs 1 ATLÉTICO DE MADRID | LALIGA 2025/26 MD19 🔵🔴',
    '🔥 MATCH PREVIEW: MÁLAGA vs FC BARCELONA🔥 | LA LIGA 2026/27',
    'HIGHLIGHTS | FC BARCELONA 4 vs 0 ARSENAL | UEFA WOMEN CHAMPIONS LEAGUE',
    'HIGHLIGHTS OF THE WEEK',
    'Raphinha 🤝 Haaland #shorts',
  ])('ignores %s', (title) => {
    expect(parseHighlightTitle(title)).toBeNull();
  });
});

describe('isSameTeam', () => {
  it.each([
    ['PSG', 'Paris Saint Germain'],
    ['MAN CITY', 'Manchester City'],
    ['BETIS', 'Real Betis'],
    ['CELTA DE VIGO', 'Celta Vigo'],
    ['ALAVÉS', 'Alaves'],
    ['DEPORTIVO', 'Deportivo La Coruna'],
    ['FC BASEL', 'FC Basel 1893'],
    ['ATHLETIC CLUB', 'Athletic Club'],
    ['FC BARCELONA', 'Barcelona'],
  ])('%s is %s', (a, b) => {
    expect(isSameTeam(a, b)).toBe(true);
  });

  it.each([
    ['REAL MADRID', 'Atletico Madrid'],
    ['MAN CITY', 'Manchester United'],
    ['FC', 'Barcelona'],
  ])('%s is not %s', (a, b) => {
    expect(isSameTeam(a, b)).toBe(false);
  });
});

describe('findMatchOf', () => {
  const match = (over: object = {}) => ({
    id: 'home-game',
    kickoffAt: new Date('2026-12-02T20:30:00Z'),
    homeScore: 2,
    awayScore: 1,
    homeTeam: { name: 'Barcelona' },
    awayTeam: { name: 'Atletico Madrid' },
    ...over,
  });
  const video = {
    videoId: 'lajmOdxotDQ',
    title: 'FC BARCELONA 2 vs 1 ATLETICO MADRID | LALIGA 2026/27 MD23 🔵🔴',
    publishedAt: new Date('2026-12-02T23:02:52Z'),
    durationSec: null,
  };

  it('finds the match with the same clubs, sides and score', () => {
    const awayGame = match({
      id: 'away-game',
      homeScore: 1,
      awayScore: 2,
      homeTeam: { name: 'Atletico Madrid' },
      awayTeam: { name: 'Barcelona' },
    });
    expect(findMatchOf(video, [awayGame, match()])?.id).toBe('home-game');
  });

  it.each([
    ['another score', { awayScore: 0 }],
    ['no score yet', { homeScore: null, awayScore: null }],
    ['another opponent', { awayTeam: { name: 'Real Madrid' } }],
    ['a later kick-off', { kickoffAt: new Date('2026-12-03T20:00:00Z') }],
    ['last season', { kickoffAt: new Date('2025-12-02T20:00:00Z') }],
  ])('does not accept %s', (_, over) => {
    expect(findMatchOf(video, [match(over)])).toBeNull();
  });
});

describe('HIGHLIGHT_ARCHIVE', () => {
  it('holds only readable highlight titles and no video twice', () => {
    expect(
      HIGHLIGHT_ARCHIVE.filter((v) => !parseHighlightTitle(v.title)),
    ).toEqual([]);
    expect(new Set(HIGHLIGHT_ARCHIVE.map((v) => v.videoId)).size).toBe(
      HIGHLIGHT_ARCHIVE.length,
    );
  });
});
