import type { ChannelVideo } from './highlight-matcher.js';

/**
 * The 2026/27 highlight videos that were already on the club's channel when the import was
 * added (read from youtube.com/@FCBarcelona on 2026-12-12). The channel feed only lists the
 * newest 15 uploads (about two days), so older matches need this list once; every later match
 * comes from the feed. Each video allows embedding. Four friendlies have no video there.
 * [video id, upload time (UTC), length in seconds, title without emoji]
 */
const SEASON_2026: [string, string, number, string][] = [
  [
    'SJroDfeRnyI',
    '2026-08-16T17:24:46Z',
    326,
    'HIGHLIGHTS | FC BASEL 2 vs 5 FC BARCELONA | PRESEASON',
  ],
  [
    'f6YmPAiB-jM',
    '2026-08-19T20:38:22Z',
    219,
    'HIGHLIGHTS | FC BARCELONA 2 vs 1 AL AHLY | LA FESTA DEL GAMPER ESTRELLA DAMM',
  ],
  [
    'wJZELdTCqeU',
    '2026-08-23T21:47:04Z',
    191,
    'ELCHE 0 vs 5 FC BARCELONA | LALIGA 2026/27 MD02',
  ],
  [
    'EufrVkKKCwE',
    '2026-08-27T21:25:29Z',
    194,
    'FC BARCELONA 2 vs 0 ATHLETIC CLUB | LALIGA 2026/27 MD01',
  ],
  [
    'h6LjG_q1tgY',
    '2026-08-31T21:58:13Z',
    198,
    'FC BARCELONA 5 vs 2 RAYO VALLECANO | LALIGA 2026/27 MD03',
  ],
  [
    'bhtXUaCHL7A',
    '2026-09-06T21:02:30Z',
    198,
    'VALENCIA 0 vs 5 FC BARCELONA | LALIGA 2026/27 MD04',
  ],
  [
    'XqSrz6MKVlk',
    '2026-09-10T19:00:09Z',
    219,
    'HIGHLIGHTS | FC BARCELONA 5 vs 1 FEYENOORD | UEFA CHAMPIONS LEAGUE 26/27',
  ],
  [
    'GhmHYKIGrso',
    '2026-09-13T20:57:09Z',
    193,
    'LEVANTE 2 vs 4 FC BARCELONA | LALIGA 2026/27 MD05',
  ],
  [
    '0Fcoe9pKeKk',
    '2026-09-16T22:02:19Z',
    198,
    'FC BARCELONA 7 vs 2 RACING SANTANDER | LALIGA 2026/27 MD06',
  ],
  [
    'd43_hiFvuGs',
    '2026-09-19T21:24:00Z',
    193,
    'SEVILLA 1 vs 3 FC BARCELONA | LALIGA 2026/27 MD07',
  ],
  [
    'spJEbdn8mvM',
    '2026-10-10T21:05:29Z',
    193,
    'FC BARCELONA 3 vs 0 GETAFE | LALIGA 2026/27 MD08',
  ],
  [
    't1eAl5hqxdQ',
    '2026-10-14T21:00:01Z',
    212,
    'HIGHLIGHTS | GALATASARAY 1 vs 4 FC BARCELONA | UEFA CHAMPIONS LEAGUE 26/27',
  ],
  [
    'l5ODLAXQyGA',
    '2026-10-17T21:05:21Z',
    190,
    'BETIS 2 vs 5 FC BARCELONA | LALIGA 2026/27 MD09',
  ],
  [
    '_LpzkLDdR6U',
    '2026-10-21T21:05:24Z',
    241,
    'HIGHLIGHTS | PSG 4 vs 2 FC BARCELONA | UEFA CHAMPIONS LEAGUE 26/27',
  ],
  [
    'QIGNqxmBcIQ',
    '2026-10-25T22:31:42Z',
    190,
    'FC BARCELONA 1 vs 2 REAL MADRID | LALIGA 2026/27 MD10',
  ],
  [
    'UJpuIXIJAHM',
    '2026-10-31T22:29:51Z',
    191,
    'FC BARCELONA 6 vs 1 ALAVÉS | LALIGA 2026/27 MD11',
  ],
  [
    'CXk8Er7Yf9w',
    '2026-11-04T22:00:36Z',
    246,
    'HIGHLIGHTS | FC BARCELONA 3 vs 0 ASTON VILLA | UEFA CHAMPIONS LEAGUE',
  ],
  [
    'CvcyMWt58sA',
    '2026-11-08T22:24:30Z',
    196,
    'ATLÉTICO MADRID 1 vs 2 FC BARCELONA | LALIGA 2026/27 MD12',
  ],
  [
    'ldXZdhBLMKk',
    '2026-11-22T22:05:36Z',
    202,
    'FC BARCELONA 3 vs 2 VILLARREAL | LALIGA 2026/27 MD13',
  ],
  [
    'IquqrSQe1as',
    '2026-11-26T19:45:33Z',
    223,
    'HIGHLIGHTS | SABAH 1 vs 4 FC BARCELONA | UEFA Champions League',
  ],
  [
    'Oc5YPaVODYU',
    '2026-11-29T22:00:23Z',
    196,
    'DEPORTIVO 1 vs 5 FC BARCELONA | LALIGA 2026/27 MD14',
  ],
  [
    'lajmOdxotDQ',
    '2026-12-02T23:02:52Z',
    192,
    'FC BARCELONA 2 vs 1 ATLETICO MADRID | LALIGA 2026/27 MD23',
  ],
  [
    'TaBq2OVa9iM',
    '2026-12-05T22:24:26Z',
    188,
    'FC BARCELONA 4 vs 1 CELTA DE VIGO | LALIGA 2026/27 MD15',
  ],
  [
    'Azj5LIjcLic',
    '2026-12-09T22:00:08Z',
    294,
    'HIGHLIGHTS | FC BARCELONA 2 vs 1 MAN CITY | UEFA CHAMPIONS LEAGUE',
  ],
];

export const HIGHLIGHT_ARCHIVE: readonly ChannelVideo[] = SEASON_2026.map(
  ([videoId, publishedAt, durationSec, title]) => ({
    videoId,
    title,
    publishedAt: new Date(publishedAt),
    durationSec,
  }),
);
