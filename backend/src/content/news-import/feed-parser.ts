import { XMLParser } from 'fast-xml-parser';
import type { NewsSource } from './news-sources.js';

/**
 * Pure functions (no network, no database) that turn a feed into news items.
 * They are unit-tested with small sample feeds in feed-parser.spec.ts.
 */

/** One article read from a feed, before it is saved as a news item. */
export interface FeedItem {
  title: string;
  summary: string | null;
  sourceUrl: string;
  thumbnailUrl: string | null;
  publishedAt: Date | null;
  publisher: string;
  isOfficial: boolean;
}

export const TITLE_MAX = 200; // news_items.title varchar(200)
export const SUMMARY_MAX = 300; // a card shows 2-3 lines; the full text stays at the source

const parser = new XMLParser({
  ignoreAttributes: false, // we need <media:content url="..."> and <enclosure url="...">
  attributeNamePrefix: '@_',
  parseTagValue: false, // keep "2024" as a string title, never turn it into a number
  // These tags can appear once or many times; always give an array so the code has one case.
  isArray: (name) =>
    ['item', 'url', 'media:content', 'media:thumbnail', 'enclosure'].includes(
      name,
    ),
});

// ---------- RSS 2.0 ----------

export function parseRss(xml: string, source: NewsSource): FeedItem[] {
  const doc = parser.parse(xml) as { rss?: { channel?: { item?: unknown[] } } };
  const items = doc.rss?.channel?.item ?? [];
  const result: FeedItem[] = [];
  for (const raw of items as Record<string, unknown>[]) {
    const title = cleanText(text(raw.title), TITLE_MAX);
    const link = httpsUrl(text(raw.link) || text(raw.guid));
    if (!title || !link) continue; // nothing to show or nothing to link to
    const description = text(raw.description);
    result.push({
      title,
      summary: cleanText(description, SUMMARY_MAX),
      sourceUrl: link,
      thumbnailUrl: pickImage(raw, description),
      publishedAt: parseDate(text(raw.pubDate) || text(raw['dc:date'])),
      publisher: source.publisher,
      isOfficial: source.isOfficial,
    });
  }
  return result;
}

/**
 * The article picture, best first:
 * 1. the widest <media:content> / <media:thumbnail> (The Guardian sends 140 px and 460 px),
 * 2. an <enclosure type="image/...">,
 * 3. the first <img src> inside the description HTML.
 * Only https links are kept: the app must not load images over plain http (NFR-05).
 */
export function pickImage(
  raw: Record<string, unknown>,
  description: string,
): string | null {
  const media = [
    ...asArray(raw['media:content']),
    ...asArray(raw['media:thumbnail']),
  ]
    .map((m) => ({
      url: httpsUrl(attr(m, 'url')),
      width: Number(attr(m, 'width')) || 0,
      medium: attr(m, 'medium'),
      type: attr(m, 'type'),
    }))
    .filter(
      (m) =>
        m.url &&
        (m.medium === '' || m.medium === 'image') &&
        (m.type === '' || m.type.startsWith('image/')),
    )
    .sort((a, b) => b.width - a.width);
  if (media[0]?.url) return media[0].url;

  for (const e of asArray(raw.enclosure)) {
    const url = httpsUrl(attr(e, 'url'));
    if (url && attr(e, 'type').startsWith('image/')) return url;
  }

  const img = /<img[^>]+src=["']([^"']+)["']/i.exec(description);
  return img ? httpsUrl(decodeEntities(img[1])) : null;
}

// ---------- Google News sitemap ----------

/** <urlset><url><loc/><news:news><news:title/><news:publication_date/></news:news></url></urlset> */
export function parseNewsSitemap(xml: string, source: NewsSource): FeedItem[] {
  const doc = parser.parse(xml) as { urlset?: { url?: unknown[] } };
  const result: FeedItem[] = [];
  for (const raw of (doc.urlset?.url ?? []) as Record<string, unknown>[]) {
    const news = (raw['news:news'] ?? {}) as Record<string, unknown>;
    const title = cleanText(text(news['news:title']), TITLE_MAX);
    const link = httpsUrl(text(raw.loc));
    if (!title || !link) continue;
    result.push({
      title,
      summary: null, // filled in later from the article's Open Graph tags
      sourceUrl: link,
      thumbnailUrl: null,
      publishedAt: parseDate(
        text(news['news:publication_date']) || text(raw.lastmod),
      ),
      publisher: source.publisher,
      isOfficial: source.isOfficial,
    });
  }
  return result;
}

// ---------- Open Graph (link preview) ----------

/**
 * Reads <meta property="og:image" content="..."> and og:description from an article page:
 * the same tags chat apps read to show a link preview, published by the site for that purpose.
 */
export function readOpenGraph(html: string): {
  image: string | null;
  description: string | null;
} {
  const meta = new Map<string, string>();
  for (const tag of html.match(/<meta\b[^>]*>/gi) ?? []) {
    const key = /\b(?:property|name)=["']([^"']+)["']/i.exec(tag)?.[1];
    const value = /\bcontent=["']([^"']*)["']/i.exec(tag)?.[1];
    if (key && value !== undefined && !meta.has(key.toLowerCase())) {
      meta.set(key.toLowerCase(), value);
    }
  }
  const image = meta.get('og:image') ?? meta.get('twitter:image');
  const description = meta.get('og:description') ?? meta.get('description');
  return {
    image: image ? httpsUrl(decodeEntities(image)) : null,
    description: cleanText(description ?? '', SUMMARY_MAX),
  };
}

// ---------- small helpers (exported for the tests) ----------

/**
 * HTML -> plain text, at most [max] characters, cut at a word with "…".
 * Returns null for an empty result, so the app shows its own fallback (NFR-04).
 */
export function cleanText(value: string, max: number): string | null {
  const plain = decodeEntities(
    value
      .replace(/<(script|style)[\s\S]*?<\/\1>/gi, ' ')
      .replace(/<[^>]+>/g, ' '),
  )
    .replace(/[\u200B-\u200D\u2060\uFEFF]/g, '') // invisible joiners some feeds insert
    .replace(/\s+/g, ' ')
    .replace(/\s+([.,;:!?])/g, '$1') // "twice ." left by a removed </a>
    .trim();
  if (!plain) return null;
  if (plain.length <= max) return plain;
  const cut = plain.slice(0, max - 1);
  const lastSpace = cut.lastIndexOf(' ');
  return `${(lastSpace > max / 2 ? cut.slice(0, lastSpace) : cut).trimEnd()}…`;
}

const NAMED_ENTITIES: Record<string, string> = {
  amp: '&',
  lt: '<',
  gt: '>',
  quot: '"',
  apos: "'",
  nbsp: ' ',
  hellip: '…',
  ndash: '–',
  mdash: '—',
  lsquo: '‘',
  rsquo: '’',
  ldquo: '“',
  rdquo: '”',
};

export function decodeEntities(value: string): string {
  return value.replace(
    /&(#x[0-9a-f]+|#\d+|[a-z]+);/gi,
    (whole, code: string) => {
      if (code.startsWith('#x') || code.startsWith('#X')) {
        return safeChar(parseInt(code.slice(2), 16)) ?? whole;
      }
      if (code.startsWith('#')) return safeChar(Number(code.slice(1))) ?? whole;
      return NAMED_ENTITIES[code.toLowerCase()] ?? whole;
    },
  );
}

function safeChar(codePoint: number): string | null {
  return Number.isInteger(codePoint) && codePoint > 0 && codePoint <= 0x10ffff
    ? String.fromCodePoint(codePoint)
    : null;
}

/** Only absolute https links are stored (the admin DTO has the same rule). */
export function httpsUrl(value: string): string | null {
  try {
    const url = new URL(value.trim());
    return url.protocol === 'https:' ? url.toString() : null;
  } catch {
    return null;
  }
}

/** RFC 822 dates (RSS) and ISO 8601 (sitemaps) both work with Date; anything else -> null. */
export function parseDate(value: string): Date | null {
  if (!value) return null;
  const date = new Date(value.trim());
  return Number.isNaN(date.getTime()) ? null : date;
}

/** The text of a parsed node: a plain string, or { "#text": ... } when the tag has attributes. */
function text(node: unknown): string {
  if (typeof node === 'string') return node.trim();
  if (typeof node === 'number') return String(node);
  if (node && typeof node === 'object' && '#text' in node) {
    return text((node as Record<string, unknown>)['#text']);
  }
  return '';
}

function attr(node: unknown, name: string): string {
  if (!node || typeof node !== 'object') return '';
  const value = (node as Record<string, unknown>)[`@_${name}`];
  return typeof value === 'string' ? value.trim() : '';
}

function asArray(value: unknown): unknown[] {
  if (value === undefined || value === null) return [];
  return Array.isArray(value) ? value : [value];
}
