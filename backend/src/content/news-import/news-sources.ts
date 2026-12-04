/**
 * Where imported news comes from (FR-01 "sourced club news").
 * Every feed was checked on 2026-12-04: it answers, is updated daily and is about Barça.
 * - rss:     a normal RSS 2.0 feed (title, link, summary, image, date).
 * - sitemap: a Google News sitemap (title, link, date only); the image and summary
 *            are then read from the article's own link-preview (Open Graph) tags.
 * Only headline, short summary, image link and the link to the original are stored:
 * the full article always stays on the publisher's site.
 */
export type NewsSourceFormat = 'rss' | 'sitemap';

export interface NewsSource {
  /** Shown in the app as the source ("FC Barcelona", "The Guardian", ...). Max 100 chars. */
  publisher: string;
  url: string;
  format: NewsSourceFormat;
  /** The club's own site: the item is marked as official (FR-25). */
  isOfficial: boolean;
}

export const NEWS_SOURCES: readonly NewsSource[] = [
  {
    publisher: 'FC Barcelona',
    url: 'https://www.fcbarcelona.com/en/sitemap/articles/detailed.xml',
    format: 'sitemap',
    isOfficial: true,
  },
  {
    publisher: 'The Guardian',
    url: 'https://www.theguardian.com/football/barcelona/rss',
    format: 'rss',
    isOfficial: false,
  },
  {
    publisher: 'Sports Mole',
    url: 'https://www.sportsmole.co.uk/football/barcelona.xml',
    format: 'rss',
    isOfficial: false,
  },
  {
    publisher: 'Ara',
    url: 'https://en.ara.cat/rss/category/tag/1022740/',
    format: 'rss',
    isOfficial: false,
  },
];
