import {
  cleanText,
  decodeEntities,
  httpsUrl,
  parseNewsSitemap,
  parseRss,
  readOpenGraph,
} from './feed-parser.js';
import type { NewsSource } from './news-sources.js';

const guardian: NewsSource = {
  publisher: 'The Guardian',
  url: 'https://www.theguardian.com/football/barcelona/rss',
  format: 'rss',
  isOfficial: false,
};
const club: NewsSource = {
  publisher: 'FC Barcelona',
  url: 'https://www.fcbarcelona.com/en/sitemap/articles/detailed.xml',
  format: 'sitemap',
  isOfficial: true,
};

/** Trimmed copy of the shape The Guardian sends (escaped HTML summary, two image sizes). */
const RSS = `<?xml version="1.0" encoding="UTF-8"?>
<rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/" xmlns:dc="http://purl.org/dc/elements/1.1/">
  <channel>
    <title>Barcelona | The Guardian</title>
    <image><url>https://assets.guim.co.uk/logo.png</url></image>
    <item>
      <title>Flick&#039;s Barça beat Celta &amp; go top</title>
      <link>https://www.theguardian.com/football/2026/dec/04/barcelona-celta</link>
      <description>&lt;p&gt;Lamine Yamal scored &lt;a href="https://x"&gt;twice&lt;/a&gt;.&lt;/p&gt;</description>
      <pubDate>Fri, 04 Dec 2026 15:24:13 GMT</pubDate>
      <media:content width="140" url="https://i.guim.co.uk/small.jpg"/>
      <media:content width="460" url="https://i.guim.co.uk/large.jpg"/>
    </item>
    <item>
      <title><![CDATA[Second story]]></title>
      <link>http://insecure.example.com/story</link>
    </item>
    <item>
      <title>Third story</title>
      <link>https://www.sportsmole.co.uk/third</link>
      <description><![CDATA[<p><img src="https://img.example.com/a.jpg" /></p><p>Short text.</p>]]></description>
      <pubDate>not a date</pubDate>
    </item>
  </channel>
</rss>`;

const SITEMAP = `<?xml version="1.0" encoding="UTF-8"?>
<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9" xmlns:news="http://www.google.com/schemas/sitemap-news/0.9">
  <url>
    <loc>https://www.fcbarcelona.com/en/football/first-team/news/4618790/ready</loc>
    <lastmod>2026-12-04T13:17:54Z</lastmod>
    <news:news>
      <news:publication><news:name>FC Barcelona</news:name><news:language>en</news:language></news:publication>
      <news:publication_date>2026-12-04T13:17:54Z</news:publication_date>
      <news:title>Ready for another test in La Liga</news:title>
    </news:news>
  </url>
</urlset>`;

describe('parseRss', () => {
  const items = parseRss(RSS, guardian);

  it('FR-01: reads title, plain-text summary, link, date and publisher', () => {
    expect(items[0]).toEqual({
      title: "Flick's Barça beat Celta & go top",
      summary: 'Lamine Yamal scored twice.',
      sourceUrl:
        'https://www.theguardian.com/football/2026/dec/04/barcelona-celta',
      thumbnailUrl: 'https://i.guim.co.uk/large.jpg', // the widest picture
      publishedAt: new Date('2026-12-04T15:24:13Z'),
      publisher: 'The Guardian',
      isOfficial: false,
    });
  });

  it('skips an item whose link is not https', () => {
    expect(items.map((i) => i.title)).not.toContain('Second story');
  });

  it('takes the image from the description HTML when there is no media tag', () => {
    expect(items[1].thumbnailUrl).toBe('https://img.example.com/a.jpg');
    expect(items[1].summary).toBe('Short text.');
  });

  it('NFR-04: an unreadable date becomes null, never a made-up value', () => {
    expect(items[1].publishedAt).toBeNull();
  });

  it('returns nothing for a document that is not RSS', () => {
    expect(parseRss('<html><body>oops</body></html>', guardian)).toEqual([]);
  });
});

describe('parseNewsSitemap', () => {
  it('reads title, link and date; marks the club as official', () => {
    expect(parseNewsSitemap(SITEMAP, club)).toEqual([
      {
        title: 'Ready for another test in La Liga',
        summary: null,
        sourceUrl:
          'https://www.fcbarcelona.com/en/football/first-team/news/4618790/ready',
        thumbnailUrl: null,
        publishedAt: new Date('2026-12-04T13:17:54Z'),
        publisher: 'FC Barcelona',
        isOfficial: true,
      },
    ]);
  });
});

describe('readOpenGraph', () => {
  it('reads the link-preview picture and description', () => {
    const html = `<head>
      <meta property="og:title" content="Ready">
      <meta content="https://www.fcbarcelona.com/photo.jpg" property="og:image" />
      <meta name="description" content="Fallback text">
      <meta property="og:description" content="Flick&#39;s side visit Celta.">
    </head>`;
    expect(readOpenGraph(html)).toEqual({
      image: 'https://www.fcbarcelona.com/photo.jpg',
      description: "Flick's side visit Celta.",
    });
  });

  it('gives nulls when the page has no such tags', () => {
    expect(readOpenGraph('<html></html>')).toEqual({
      image: null,
      description: null,
    });
  });
});

describe('helpers', () => {
  it('cleanText cuts long text at a word and adds an ellipsis', () => {
    const result = cleanText('one two three four five six', 15);
    expect(result).toBe('one two three…');
    expect(result!.length).toBeLessThanOrEqual(15);
  });

  it('cleanText removes invisible joiners', () => {
    expect(
      cleanText('Raphinha hit a \u2060second-half\u200B hat-trick', 100),
    ).toBe('Raphinha hit a second-half hat-trick');
  });

  it('cleanText gives null for empty or tag-only input', () => {
    expect(cleanText('  <p> </p> ', 100)).toBeNull();
  });

  it('decodeEntities handles named, decimal and hex entities', () => {
    expect(decodeEntities('Bar&ccedil;a &amp; &#8216;Cul&#xE9;s&#8217;')).toBe(
      'Bar&ccedil;a & ‘Culés’', // unknown names are left as they are
    );
  });

  it('httpsUrl keeps only absolute https links', () => {
    expect(httpsUrl('https://a.com/x')).toBe('https://a.com/x');
    expect(httpsUrl('http://a.com/x')).toBeNull();
    expect(httpsUrl('/relative')).toBeNull();
  });
});
