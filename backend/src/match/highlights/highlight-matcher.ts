import { XMLParser } from 'fast-xml-parser';

/**
 * Pure functions (no network, no database) that find the highlight video of a match among the
 * uploads of the club's YouTube channel (FR-07). Unit-tested in highlight-matcher.spec.ts.
 */

/** One upload of the channel. */
export interface ChannelVideo {
  videoId: string;
  title: string;
  publishedAt: Date;
  /** null when it comes from the feed, which does not say how long a video is. */
  durationSec: number | null;
}

/** What a highlight title says: "FC BARCELONA 4 vs 1 CELTA DE VIGO | LALIGA 2026/27 MD15". */
export interface HighlightTitle {
  home: string;
  away: string;
  homeScore: number;
  awayScore: number;
}

/** The facts of a finished match that a title is compared with. */
export interface FinishedMatch {
  id: string;
  kickoffAt: Date;
  homeScore: number | null;
  awayScore: number | null;
  homeTeam: { name: string };
  awayTeam: { name: string };
}

/** Champions League videos appear about a day after the match; a week leaves room for delays. */
export const PUBLISH_WINDOW_MS = 7 * 24 * 60 * 60 * 1000;

// ---------- the channel's Atom feed ----------

const parser = new XMLParser({
  parseTagValue: false, // a video id made of digits must stay a string
  isArray: (name) => name === 'entry',
});

export function parseChannelFeed(xml: string): ChannelVideo[] {
  const doc = parser.parse(xml) as {
    feed?: { entry?: Record<string, unknown>[] };
  };
  if (!doc.feed) throw new Error('The answer is not a YouTube channel feed.');
  const videos: ChannelVideo[] = [];
  for (const entry of doc.feed.entry ?? []) {
    const { 'yt:videoId': videoId, title, published } = entry;
    const publishedAt = new Date(
      typeof published === 'string' ? published : '',
    );
    if (
      typeof videoId !== 'string' ||
      !/^[\w-]{11}$/.test(videoId) ||
      typeof title !== 'string' ||
      Number.isNaN(publishedAt.getTime())
    ) {
      continue;
    }
    videos.push({ videoId, title, publishedAt, durationSec: null });
  }
  return videos;
}

// ---------- titles ----------

const SCORE_LINE = /^(.+?)\s+(\d+)\s+vs\.?\s+(\d+)\s+(.+)$/i;
const LEAGUE_HIGHLIGHTS = /^LALIGA \d{4}\/\d{2} MD\s?\d+/i;
const OTHER_TEAMS = /\b(women|femen|liga f\b|u-?1\d\b|juvenil|atl[eè]tic b\b)/i;

/**
 * The channel writes highlights in two ways:
 *   "HIGHLIGHTS | PSG 4 vs 2 FC BARCELONA | UEFA CHAMPIONS LEAGUE 26/27"
 *   "FC BARCELONA 4 vs 1 CELTA DE VIGO | LALIGA 2026/27 MD15"
 * Everything else returns null: previews, full matches, shorts, and the behind-the-scenes film
 * "FC BARCELONA 3 vs 0 ASTON VILLA | THREE GOALS, THREE POINTS | Un Dia De Partit", which has
 * the same score line as the highlights.
 */
export function parseHighlightTitle(title: string): HighlightTitle | null {
  if (OTHER_TEAMS.test(title)) return null;
  const parts = title.split('|').map((p) => p.trim());
  const labelled = parts[0].toUpperCase() === 'HIGHLIGHTS';
  if (!labelled && !LEAGUE_HIGHLIGHTS.test(parts[1] ?? '')) return null;

  const line = SCORE_LINE.exec(parts[labelled ? 1 : 0] ?? '');
  if (!line) return null;
  return {
    home: line[1],
    homeScore: Number(line[2]),
    awayScore: Number(line[3]),
    away: line[4],
  };
}

// ---------- team names ----------

/** Short names on the channel that the provider writes in another way. */
const ALIASES: Record<string, string> = {
  psg: 'paris saint germain',
  'man city': 'manchester city',
  'man united': 'manchester united',
  'man utd': 'manchester united',
  spurs: 'tottenham',
  bvb: 'borussia dortmund',
};

/** Words that clubs add or leave out: "Celta de Vigo" / "Celta Vigo", "FC Basel" / "Basel 1893". */
const FILLER = new Set(
  'fc cf cd ca rc rcd sd ud ac as afc fk sk sc club de del la el the'.split(
    ' ',
  ),
);

function nameWords(name: string): Set<string> {
  const plain = name
    .normalize('NFD')
    .replace(/[̀-ͯ]/g, '') // Alavés -> Alaves
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, ' ')
    .trim();
  const words = (ALIASES[plain] ?? plain).split(' ');
  return new Set(words.filter((w) => w && !FILLER.has(w) && !/^\d+$/.test(w)));
}

/**
 * True when all words of the shorter name are in the longer one: "BETIS" is "Real Betis", but
 * "REAL MADRID" is not "Atletico Madrid" (one shared word is not enough).
 */
export function isSameTeam(a: string, b: string): boolean {
  const [short, long] = [nameWords(a), nameWords(b)].sort(
    (x, y) => x.size - y.size,
  );
  return short.size > 0 && [...short].every((w) => long.has(w));
}

// ---------- matching ----------

/**
 * The match a highlight video belongs to: same clubs on the same sides, same final score, and
 * uploaded within a week after kick-off. All of them must agree, because showing the wrong
 * video is worse than showing none; a video that fits no match is left to the administrator.
 */
export function findMatchOf<M extends FinishedMatch>(
  video: ChannelVideo,
  matches: readonly M[],
): M | null {
  const title = parseHighlightTitle(video.title);
  if (!title) return null;
  return (
    matches.find((m) => {
      const age = video.publishedAt.getTime() - m.kickoffAt.getTime();
      return (
        age > 0 &&
        age <= PUBLISH_WINDOW_MS &&
        m.homeScore === title.homeScore &&
        m.awayScore === title.awayScore &&
        isSameTeam(m.homeTeam.name, title.home) &&
        isSameTeam(m.awayTeam.name, title.away)
      );
    }) ?? null
  );
}
