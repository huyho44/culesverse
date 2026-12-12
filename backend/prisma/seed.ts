import {
  PrismaClient,
  PublishStatus,
  HistoryCategory,
  UserRole,
  MatchStatus,
  MatchPhase,
  EventType,
  DiscussionType,
  UgcStatus,
  PollStatus,
  PollKind,
  ReportReason,
  ReportStatus,
  ModerationAction,
} from '@prisma/client';
import bcrypt from 'bcryptjs';
import type { Prisma } from '@prisma/client';
import { loadQuizBank } from './quiz-bank.ts';

const prisma = new PrismaClient();

/** Today's calendar date in Vietnam (UTC+7), stored as midnight UTC (a PostgreSQL DATE). */
function vnDate(offsetDays = 0): Date {
  const vnNow = new Date(Date.now() + 7 * 60 * 60 * 1000);
  return new Date(
    Date.UTC(
      vnNow.getUTCFullYear(),
      vnNow.getUTCMonth(),
      vnNow.getUTCDate() + offsetDays,
    ),
  );
}

async function seedStaff() {
  const password = process.env.SEED_ADMIN_PASSWORD;
  if (!password || password.length < 8) {
    throw new Error(
      'Set SEED_ADMIN_PASSWORD (at least 8 characters) in .env before seeding.',
    );
  }
  const passwordHash = await bcrypt.hash(password, 12);

  const admin = await prisma.user.upsert({
    where: { email: 'admin@culesverse.local' },
    update: { passwordHash, role: UserRole.ADMIN },
    create: {
      email: 'admin@culesverse.local',
      passwordHash,
      displayName: 'CulesVerse Admin',
      role: UserRole.ADMIN,
    },
  });
  const moderator = await prisma.user.upsert({
    where: { email: 'moderator@culesverse.local' },
    update: { passwordHash, role: UserRole.MODERATOR },
    create: {
      email: 'moderator@culesverse.local',
      passwordHash,
      displayName: 'CulesVerse Mod',
      role: UserRole.MODERATOR,
    },
  });

  // Ordinary fans (role USER, same dev password): authors of seeded reviews and attendances.
  const fans = [];
  for (const [i, displayName] of [
    'CuleHCM',
    'BlaugranaVN',
    'PenyaHanoi',
  ].entries()) {
    const email = `fan${i + 1}@culesverse.local`;
    fans.push(
      await prisma.user.upsert({
        where: { email },
        update: { passwordHash },
        create: { email, passwordHash, displayName },
      }),
    );
  }
  return { admin, moderator, fans };
}

async function seedContent(adminId: string) {
  // Daily quizzes (D-06) do not belong to a story: delete them first (questions, options and
  // attempts cascade), then the bank. Old story quizzes cascade from their stories.
  await prisma.quiz.deleteMany({ where: { quizDate: { not: null } } });
  await prisma.quizBankQuestion.deleteMany();
  await prisma.story.deleteMany();
  await prisma.newsItem.deleteMany();
  await prisma.historyEntry.deleteMany();

  await prisma.clubProfile.upsert({
    where: { id: 1 },
    update: {},
    create: {
      id: 1,
      name: 'FC Barcelona',
      foundedYear: 1899,
      stadium: 'Spotify Camp Nou',
      summary:
        'Football club founded in Barcelona in 1899 by Joan Gamper. "Més que un club".',
    },
  });

  // 23 published news items (more than one page of 20), plus one DRAFT and one WITHDRAWN
  // that must never appear in the public feed.
  const now = Date.now();
  const news: Prisma.NewsItemCreateManyInput[] = Array.from(
    { length: 23 },
    (_, i) => ({
      title: `Sample club news #${i + 1}`,
      summary: `Short summary of sample news item ${i + 1}.`,
      body: `Full text of sample news item ${i + 1}. Development data only.`,
      publisher: i % 3 === 0 ? 'FC Barcelona' : 'Sample Sports Daily',
      sourceUrl: `https://example.com/news/${i + 1}`,
      publishedAt: new Date(now - i * 6 * 60 * 60 * 1000), // one every 6 hours, newest first
      isOfficial: i % 3 === 0,
      status: PublishStatus.PUBLISHED,
      createdById: adminId,
    }),
  );
  news.push(
    {
      ...news[0],
      title: 'Undated news without publisher',
      publisher: null,
      publishedAt: null,
      isOfficial: false,
    },
    {
      ...news[0],
      title: 'Draft news (must be hidden)',
      status: PublishStatus.DRAFT,
      publishedAt: new Date(now),
    },
    {
      ...news[0],
      title: 'Withdrawn news (must be hidden)',
      status: PublishStatus.WITHDRAWN,
      publishedAt: new Date(now),
    },
  );
  await prisma.newsItem.createMany({ data: news });

  await prisma.historyEntry.createMany({
    data: [
      {
        category: HistoryCategory.MILESTONE,
        title: 'Club founded',
        periodLabel: '1899',
        eventDate: new Date('1899-11-29'),
        description:
          'Joan Gamper and a group of footballers found FC Barcelona.',
        source: 'FC Barcelona official history',
        status: PublishStatus.PUBLISHED,
        createdById: adminId,
      },
      {
        category: HistoryCategory.MILESTONE,
        title: 'Camp Nou opens',
        periodLabel: '1957',
        eventDate: new Date('1957-09-24'),
        description: 'The club moves to its new stadium, the Camp Nou.',
        source: 'FC Barcelona official history',
        status: PublishStatus.PUBLISHED,
        createdById: adminId,
      },
      {
        category: HistoryCategory.TROPHY,
        title: 'First European Cup',
        periodLabel: '1992',
        eventDate: new Date('1992-05-20'),
        description: 'Barça win their first European Cup at Wembley.',
        source: 'FC Barcelona official history',
        status: PublishStatus.PUBLISHED,
        createdById: adminId,
      },
      {
        category: HistoryCategory.TROPHY,
        title: 'The sextuple',
        periodLabel: '2009',
        eventDate: null,
        description: 'Six trophies in one calendar year.',
        source: 'FC Barcelona official history',
        status: PublishStatus.PUBLISHED,
        createdById: adminId,
      },
      {
        category: HistoryCategory.LEGEND,
        title: 'Johan Cruyff',
        periodLabel: '1973–1978, 1988–1996',
        eventDate: null,
        description:
          'Player and later coach who shaped the club’s style of play.',
        source: 'FC Barcelona official history',
        status: PublishStatus.PUBLISHED,
        createdById: adminId,
      },
      {
        category: HistoryCategory.LEGEND,
        title: 'Draft legend (must be hidden)',
        description: 'Not published yet.',
        source: 'FC Barcelona official history',
        status: PublishStatus.DRAFT,
        createdById: adminId,
      },
    ],
  });

  // Stories: yesterday and today are visible, tomorrow is published but not yet due.
  // Since D-06 a story is for reading only; the quiz is the daily quiz from the bank below.
  const stories = [
    { offset: -1, title: 'Yesterday’s story: La Masia' },
    { offset: 0, title: 'Today’s story: Kubala and Les Corts' },
    { offset: 1, title: 'Tomorrow’s story (must be hidden until tomorrow)' },
  ];
  for (const s of stories) {
    await prisma.story.create({
      data: {
        title: s.title,
        body: `Story text for "${s.title}". Development data only.`,
        publishDate: vnDate(s.offset),
        status: PublishStatus.PUBLISHED,
        createdById: adminId,
      },
    });
  }

  await loadQuizBank(prisma, adminId);
}

// ===================== Matches (Phase 4.2) =====================
// Seeded match data uses provider_ref values starting with "seed-", so it never collides with
// rows imported by the match sync job (Phase 7) and can be removed without touching them.
const SEED_REF = 'seed-';
const HOUR_MS = 60 * 60 * 1000;
const DAY_MS = 24 * HOUR_MS;

/** Removes only the seeded match data. Children that do not cascade from matches go first. */
async function clearSeededMatches() {
  const seeded = { match: { providerRef: { startsWith: SEED_REF } } };
  await prisma.watchParty.deleteMany({ where: seeded });
  await prisma.discussion.deleteMany({ where: seeded });
  await prisma.poll.deleteMany({ where: seeded });
  // statistics, events, lineups (+ players) and highlights cascade from matches
  await prisma.headToHead.deleteMany({
    where: { providerRef: { startsWith: SEED_REF } },
  });
  await prisma.match.deleteMany({
    where: { providerRef: { startsWith: SEED_REF } },
  });
  // standings cascade from competitions
  await prisma.competition.deleteMany({
    where: { providerRef: { startsWith: SEED_REF } },
  });
  await prisma.team.deleteMany({
    where: { providerRef: { startsWith: SEED_REF } },
  });
}

type StatPair = [home: number | null, away: number | null];

type SeededMatch = {
  id: string;
  homeTeamId: string;
  awayTeamId: string;
  kickoffAt: Date;
};

async function seedMatches(adminId: string) {
  await clearSeededMatches();

  const comps = await prisma.competition.createManyAndReturn({
    data: [
      {
        providerRef: `${SEED_REF}c-laliga`,
        name: 'LaLiga',
        season: '2026',
        hasStandings: true,
        logoUrl: 'https://media.api-sports.io/football/leagues/140.png',
      },
      {
        providerRef: `${SEED_REF}c-ucl`,
        name: 'UEFA Champions League',
        season: '2026',
        hasStandings: true,
        logoUrl: 'https://media.api-sports.io/football/leagues/2.png',
      },
      {
        providerRef: `${SEED_REF}c-copa`,
        name: 'Copa del Rey',
        season: '2026',
        hasStandings: false,
        logoUrl: 'https://media.api-sports.io/football/leagues/143.png',
      },
    ],
  });
  const comp = Object.fromEntries(
    comps.map((c) => [c.providerRef.slice(SEED_REF.length + 2), c.id]),
  );

  const teamRows = await prisma.team.createManyAndReturn({
    data: [
      // key, name, short name, API-Football team id (only for the crest image)
      ['barcelona', 'FC Barcelona', 'BAR', 529],
      ['real-madrid', 'Real Madrid', 'RMA', 541],
      ['atletico', 'Atlético Madrid', 'ATM', 530],
      ['sevilla', 'Sevilla FC', 'SEV', 536],
      ['valencia', 'Valencia CF', 'VAL', 532],
      ['villarreal', 'Villarreal CF', 'VIL', 533],
      ['girona', 'Girona FC', 'GIR', 547],
      ['athletic', 'Athletic Club', 'ATH', 531],
      ['real-sociedad', 'Real Sociedad', 'RSO', 548],
      ['bayern', 'Bayern München', 'BAY', 157],
      ['inter', 'Inter', 'INT', 505],
    ].map(([key, name, shortName, crestId]) => ({
      providerRef: `${SEED_REF}t-${key}`,
      name: String(name),
      shortName: String(shortName),
      crestUrl: `https://media.api-sports.io/football/teams/${crestId}.png`,
    })),
  });
  const team = Object.fromEntries(
    teamRows.map((t) => [t.providerRef.slice(SEED_REF.length + 2), t.id]),
  );
  const teamName = Object.fromEntries(
    teamRows.map((t) => [t.providerRef.slice(SEED_REF.length + 2), t.name]),
  );

  const now = Date.now();
  const matchDefs: {
    key: string;
    comp: string;
    home: string;
    away: string;
    kickoff: number; // offset from now in ms
    status: MatchStatus;
    score?: [number, number];
    stadium?: string;
    // D-05 live clock: phase, and minute (+ stoppage time) while live
    phase?: MatchPhase;
    elapsed?: number;
  }[] = [
    // completed (newest first in the API)
    {
      key: 'clasico',
      comp: 'laliga',
      home: 'barcelona',
      away: 'real-madrid',
      kickoff: -2 * DAY_MS,
      status: MatchStatus.FINISHED,
      phase: MatchPhase.FULL_TIME,
      score: [3, 1],
      stadium: 'Spotify Camp Nou',
    },
    {
      key: 'sevilla',
      comp: 'laliga',
      home: 'sevilla',
      away: 'barcelona',
      kickoff: -9 * DAY_MS,
      status: MatchStatus.FINISHED,
      phase: MatchPhase.FULL_TIME,
      score: [0, 2],
      stadium: 'Ramón Sánchez-Pizjuán',
    },
    {
      key: 'bayern',
      comp: 'ucl',
      home: 'barcelona',
      away: 'bayern',
      kickoff: -16 * DAY_MS,
      status: MatchStatus.FINISHED,
      phase: MatchPhase.FULL_TIME,
      score: [4, 1],
      stadium: 'Spotify Camp Nou',
    },
    {
      key: 'atletico',
      comp: 'laliga',
      home: 'atletico',
      away: 'barcelona',
      kickoff: -23 * DAY_MS,
      status: MatchStatus.FINISHED,
      phase: MatchPhase.FULL_TIME,
      score: [1, 1],
    },
    {
      key: 'valencia-cup',
      comp: 'copa',
      home: 'valencia',
      away: 'barcelona',
      kickoff: -30 * DAY_MS,
      status: MatchStatus.CANCELLED,
    },
    // live
    {
      key: 'girona-live',
      comp: 'laliga',
      home: 'barcelona',
      away: 'girona',
      kickoff: -50 * 60 * 1000,
      status: MatchStatus.LIVE,
      phase: MatchPhase.SECOND_HALF,
      elapsed: 67,
      score: [1, 0],
      stadium: 'Spotify Camp Nou',
    },
    // upcoming (soonest first in the API); no score yet
    {
      key: 'villarreal',
      comp: 'laliga',
      home: 'villarreal',
      away: 'barcelona',
      kickoff: 3 * DAY_MS,
      status: MatchStatus.SCHEDULED,
    },
    {
      key: 'inter',
      comp: 'ucl',
      home: 'barcelona',
      away: 'inter',
      kickoff: 6 * DAY_MS,
      status: MatchStatus.SCHEDULED,
      stadium: 'Spotify Camp Nou',
    },
    {
      key: 'athletic',
      comp: 'laliga',
      home: 'barcelona',
      away: 'athletic',
      kickoff: 10 * DAY_MS,
      status: MatchStatus.SCHEDULED,
      stadium: 'Spotify Camp Nou',
    },
    {
      key: 'real-sociedad',
      comp: 'laliga',
      home: 'real-sociedad',
      away: 'barcelona',
      kickoff: 14 * DAY_MS,
      status: MatchStatus.POSTPONED,
    },
  ];

  const match: Record<string, SeededMatch> = {};
  for (const m of matchDefs) {
    const created = await prisma.match.create({
      data: {
        providerRef: `${SEED_REF}m-${m.key}`,
        competitionId: comp[m.comp],
        homeTeamId: team[m.home],
        awayTeamId: team[m.away],
        kickoffAt: new Date(now + m.kickoff),
        status: m.status,
        homeScore: m.score?.[0] ?? null,
        awayScore: m.score?.[1] ?? null,
        stadium: m.stadium ?? null,
        phase: m.phase ?? null,
        elapsed: m.elapsed ?? null,
        lastSyncedAt: new Date(now),
        // Every match has its discussion (FR-17); match details return its id.
        discussion: {
          create: {
            type: DiscussionType.MATCH,
            title: `${teamName[m.home]} vs ${teamName[m.away]}`,
          },
        },
      },
    });
    match[m.key] = created;
  }

  // Statistics: one row per match, team and type. A value that was not supplied has no row (5.1.2).
  const statsFor = (key: string, stats: Record<string, StatPair>) =>
    Object.entries(stats).flatMap(([statType, [home, away]]) => [
      ...(home === null
        ? []
        : [
            {
              matchId: match[key].id,
              teamId: match[key].homeTeamId,
              statType,
              value: home,
            },
          ]),
      ...(away === null
        ? []
        : [
            {
              matchId: match[key].id,
              teamId: match[key].awayTeamId,
              statType,
              value: away,
            },
          ]),
    ]);
  await prisma.matchStatistic.createMany({
    data: [
      ...statsFor('clasico', {
        POSSESSION: [64, 36],
        SHOTS: [18, 9],
        SHOTS_ON_TARGET: [7, 3],
        CORNERS: [6, 2],
        FOULS: [10, 14],
        YELLOW_CARDS: [1, 3],
        RED_CARDS: [0, 0], // a supplied zero is a real 0, not "missing"
      }),
      // Sevilla game: some values were not supplied for one team -> null in the API, never 0
      ...statsFor('sevilla', {
        POSSESSION: [41, 59],
        SHOTS: [8, 15],
        SHOTS_ON_TARGET: [2, null],
        CORNERS: [null, 5],
      }),
      ...statsFor('bayern', {
        POSSESSION: [58, 42],
        SHOTS: [21, 11],
        SHOTS_ON_TARGET: [10, 4],
      }),
      ...statsFor('girona-live', { POSSESSION: [70, 30], SHOTS: [6, 1] }),
      // 'atletico' has no statistics at all -> "available": false
    ],
  });

  // Events (FR-08), deliberately inserted out of order: the API must sort them by minute.
  const ev = (
    key: string,
    side: 'home' | 'away',
    minute: number,
    type: EventType,
    playerName: string,
    detail?: string,
    extraMinute?: number,
  ) => ({
    matchId: match[key].id,
    teamId: side === 'home' ? match[key].homeTeamId : match[key].awayTeamId,
    minute,
    extraMinute: extraMinute ?? null,
    type,
    playerName,
    detail: detail ?? null,
  });
  await prisma.matchEvent.createMany({
    data: [
      ev(
        'clasico',
        'home',
        90,
        EventType.GOAL,
        'Lamine Yamal',
        'Assist: Pedri',
        3,
      ),
      ev('clasico', 'home', 12, EventType.GOAL, 'Robert Lewandowski'),
      ev('clasico', 'away', 34, EventType.YELLOW_CARD, 'Aurélien Tchouaméni'),
      ev('clasico', 'away', 51, EventType.GOAL, 'Vinícius Júnior'),
      ev('clasico', 'home', 67, EventType.PENALTY_GOAL, 'Raphinha'),
      // Like the provider: playerName = the player coming off, detail = the one coming on.
      ev(
        'clasico',
        'home',
        72,
        EventType.SUBSTITUTION,
        'Gavi',
        'On: Fermín López',
      ),
      ev('clasico', 'home', 90, EventType.YELLOW_CARD, 'Ronald Araújo'),
      ev('sevilla', 'away', 23, EventType.GOAL, 'Raphinha'),
      ev('sevilla', 'away', 80, EventType.GOAL, 'Ferran Torres'),
      ev(
        'girona-live',
        'home',
        31,
        EventType.GOAL,
        'Lamine Yamal',
        'Assist: Pedri',
      ),
      ev('girona-live', 'away', 44, EventType.YELLOW_CARD, 'Daley Blind'),
      ev(
        'girona-live',
        'away',
        58,
        EventType.SUBSTITUTION,
        'Cristhian Stuani',
        'On: Bryan Gil',
      ),
    ],
  });

  // Lineups: only the Clásico has them; other matches return "available": false.
  // Starters: name, number, position, place "row:column" (D-05), API-Football player id for
  // the photo (null = no photo: the app shows initials). Substitutes have no place.
  type Starter = [string, number, string, string, number | null];
  type Sub = [string, number, string, number | null];
  const photo = (id: number | null) =>
    id ? `https://media.api-sports.io/football/players/${id}.png` : null;
  const players = (starters: Starter[], subs: Sub[]) => [
    ...starters.map(([playerName, shirtNumber, position, grid, id]) => ({
      playerName,
      shirtNumber,
      position,
      isStarter: true,
      grid,
      playerRef: id ? String(id) : null,
      photoUrl: photo(id),
    })),
    ...subs.map(([playerName, shirtNumber, position, id]) => ({
      playerName,
      shirtNumber,
      position,
      isStarter: false,
      playerRef: id ? String(id) : null,
      photoUrl: photo(id),
    })),
  ];
  await prisma.lineup.create({
    data: {
      matchId: match.clasico.id,
      teamId: match.clasico.homeTeamId,
      formation: '4-3-3',
      players: {
        create: players(
          [
            ['Robert Lewandowski', 9, 'F', '4:2', 521],
            ['Joan García', 13, 'G', '1:1', 182718],
            ['Jules Koundé', 23, 'D', '2:4', 1257],
            ['Ronald Araújo', 4, 'D', '2:3', null],
            ['Pau Cubarsí', 2, 'D', '2:2', 396623],
            ['Alejandro Balde', 3, 'D', '2:1', 161928],
            ['Pedri', 8, 'M', '3:1', 133609],
            ['Frenkie de Jong', 21, 'M', '3:2', null],
            ['Gavi', 6, 'M', '3:3', 296667],
            ['Lamine Yamal', 10, 'F', '4:3', 386828],
            ['Raphinha', 11, 'F', '4:1', 1496],
          ],
          [
            ['Fermín López', 16, 'M', null],
            ['Ferran Torres', 7, 'F', null],
            ['Wojciech Szczęsny', 25, 'G', 851],
          ],
        ),
      },
    },
  });
  await prisma.lineup.create({
    data: {
      matchId: match.clasico.id,
      teamId: match.clasico.awayTeamId,
      formation: '4-3-3',
      players: {
        create: players(
          [
            // no player ids: the pitch shows initials instead of photos
            ['Thibaut Courtois', 1, 'G', '1:1', null],
            ['Dani Carvajal', 2, 'D', '2:4', null],
            ['Éder Militão', 3, 'D', '2:3', null],
            ['Antonio Rüdiger', 22, 'D', '2:2', null],
            ['Ferland Mendy', 23, 'D', '2:1', null],
            ['Aurélien Tchouaméni', 14, 'M', '3:2', null],
            ['Federico Valverde', 8, 'M', '3:3', null],
            ['Jude Bellingham', 5, 'M', '3:1', null],
            ['Rodrygo', 11, 'F', '4:3', null],
            ['Kylian Mbappé', 9, 'F', '4:2', null],
            ['Vinícius Júnior', 7, 'F', '4:1', null],
          ],
          [
            ['Luka Modrić', 10, 'M', null],
            ['Brahim Díaz', 21, 'F', null],
          ],
        ),
      },
    },
  });

  // Earlier meetings for the H2H tab (D-05). The sync job fills these from the provider;
  // here: Real Madrid (before the Clásico, one Copa tie decided on penalties), Girona, Villarreal.
  // Inter has none, so its match shows the "no earlier meetings" state.
  const meeting = (
    key: string,
    [home, homeScore]: [string, number],
    [away, awayScore]: [string, number],
    competitionName: string,
    leagueId: number, // API-Football league id, only for the logo
    season: number,
    daysAgo: number,
    penalties?: [number, number],
  ) => ({
    providerRef: `${SEED_REF}h2h-${key}`,
    homeTeamId: team[home],
    awayTeamId: team[away],
    homeScore,
    awayScore,
    competitionName,
    competitionLogoUrl: `https://media.api-sports.io/football/leagues/${leagueId}.png`,
    season: String(season),
    kickoffAt: new Date(now - daysAgo * DAY_MS),
    homePenalties: penalties?.[0] ?? null,
    awayPenalties: penalties?.[1] ?? null,
  });
  await prisma.headToHead.createMany({
    data: [
      meeting(
        'rma-1',
        ['real-madrid', 2],
        ['barcelona', 1],
        'LaLiga',
        140,
        2025,
        220,
      ),
      meeting(
        'rma-2',
        ['barcelona', 2],
        ['real-madrid', 2],
        'Copa del Rey',
        143,
        2025,
        250,
        [4, 3],
      ),
      meeting(
        'rma-3',
        ['real-madrid', 2],
        ['barcelona', 5],
        'Supercopa de España',
        556,
        2025,
        330,
      ),
      meeting(
        'rma-4',
        ['barcelona', 4],
        ['real-madrid', 0],
        'LaLiga',
        140,
        2025,
        400,
      ),
      meeting(
        'rma-5',
        ['real-madrid', 1],
        ['barcelona', 1],
        'LaLiga',
        140,
        2024,
        580,
      ),
      meeting(
        'gir-1',
        ['girona', 2],
        ['barcelona', 4],
        'LaLiga',
        140,
        2025,
        120,
      ),
      meeting(
        'gir-2',
        ['barcelona', 1],
        ['girona', 1],
        'LaLiga',
        140,
        2025,
        300,
      ),
      meeting(
        'gir-3',
        ['barcelona', 2],
        ['girona', 3],
        'LaLiga',
        140,
        2024,
        480,
      ),
      meeting(
        'vil-1',
        ['barcelona', 3],
        ['villarreal', 1],
        'LaLiga',
        140,
        2025,
        160,
      ),
      meeting(
        'vil-2',
        ['villarreal', 0],
        ['barcelona', 2],
        'LaLiga',
        140,
        2025,
        350,
      ),
    ],
  });

  // Highlights (FR-07): two published for the Clásico, one draft that must stay hidden.
  await prisma.highlight.createMany({
    data: [
      {
        matchId: match.clasico.id,
        title: 'Extended highlights: Barça 3–1 Real Madrid',
        description: 'All goals and key moments.',
        sourceName: 'Sample Sports Channel',
        videoUrl: 'https://example.com/videos/clasico-extended',
        playableInApp: false,
        durationSec: 600,
        status: PublishStatus.PUBLISHED,
        publishedAt: new Date(now - 2 * DAY_MS + 3 * HOUR_MS),
        createdById: adminId,
      },
      {
        matchId: match.clasico.id,
        // A real video, so that playing in the app can be tried without the real fixtures.
        title: 'Sample video: Barcelona 2–1 Manchester City',
        sourceName: 'FC Barcelona on YouTube',
        videoUrl: 'https://www.youtube.com/watch?v=Azj5LIjcLic',
        playableInApp: true,
        thumbnailUrl: 'https://i.ytimg.com/vi/Azj5LIjcLic/hqdefault.jpg',
        durationSec: 294,
        status: PublishStatus.PUBLISHED,
        publishedAt: new Date(now - 2 * DAY_MS + 4 * HOUR_MS),
        createdById: adminId,
      },
      {
        matchId: match.clasico.id,
        title: 'Draft highlight (must be hidden)',
        sourceName: 'Sample Sports Channel',
        videoUrl: 'https://example.com/videos/draft',
        status: PublishStatus.DRAFT,
        createdById: adminId,
      },
    ],
  });

  // Standings (FR-09): LaLiga only. The Champions League has hasStandings = true but no rows yet,
  // and the Copa del Rey has no standings at all: both return "available": false.
  const table: [string, number, number, number, number, number, number][] = [
    // team, played, won, drawn, lost, goalsFor, goalsAgainst
    ['barcelona', 14, 11, 2, 1, 38, 12],
    ['real-madrid', 14, 10, 2, 2, 30, 14],
    ['atletico', 14, 9, 3, 2, 25, 11],
    ['villarreal', 14, 8, 3, 3, 24, 16],
    ['athletic', 14, 7, 4, 3, 19, 13],
    ['real-sociedad', 14, 6, 4, 4, 18, 17],
    ['girona', 14, 5, 4, 5, 17, 19],
    ['sevilla', 14, 4, 4, 6, 15, 21],
    ['valencia', 14, 2, 4, 8, 11, 26],
  ];
  await prisma.standing.createMany({
    data: table.map(
      ([key, played, won, drawn, lost, goalsFor, goalsAgainst], i) => ({
        competitionId: comp.laliga,
        teamId: team[key],
        position: i + 1,
        played,
        won,
        drawn,
        lost,
        goalsFor,
        goalsAgainst,
        points: won * 3 + drawn,
        updatedAt: new Date(now),
      }),
    ),
  });

  return match;
}

// ===================== Venues & watch parties (Phase 4.3) =====================

async function seedVenues(
  adminId: string,
  fans: { id: string }[],
  match: Record<string, SeededMatch>,
) {
  // Venues are admin content like news: the seed owns them all.
  // Reviews, attendances and reports on reviews cascade from these deletes.
  await prisma.watchParty.deleteMany();
  await prisma.venue.deleteMany();

  // [key, name, city, area, lat, lng, status, description]
  const venueDefs: [
    string,
    string,
    string,
    string | null,
    number,
    number,
    PublishStatus,
    string | null,
  ][] = [
    [
      'corner',
      'Blaugrana Corner',
      'Ho Chi Minh City',
      'District 1',
      10.776889,
      106.700806,
      PublishStatus.PUBLISHED,
      'Big screen, Barça scarves on every wall.',
    ],
    [
      'cafe',
      'Camp Nou Café Saigon',
      'Ho Chi Minh City',
      'District 3',
      10.78393,
      106.68669,
      PublishStatus.PUBLISHED,
      null,
    ],
    [
      'penya',
      'Penya Barça Thảo Điền',
      'Ho Chi Minh City',
      'Thu Duc City',
      10.80305,
      106.73215,
      PublishStatus.PUBLISHED,
      'Official supporters club screenings.',
    ],
    [
      'draft',
      'Draft Venue (must be hidden)',
      'Ho Chi Minh City',
      null,
      10.77,
      106.7,
      PublishStatus.DRAFT,
      null,
    ],
    [
      'withdrawn',
      'Withdrawn Venue (must be hidden)',
      'Ho Chi Minh City',
      'District 7',
      10.73,
      106.72,
      PublishStatus.WITHDRAWN,
      null,
    ],
    [
      'hanoi',
      'Culé House Hà Nội',
      'Hanoi',
      'Hoan Kiem',
      21.02851,
      105.85217,
      PublishStatus.PUBLISHED,
      null,
    ],
  ];
  const venue: Record<string, string> = {};
  for (const [
    key,
    name,
    city,
    area,
    latitude,
    longitude,
    status,
    description,
  ] of venueDefs) {
    const v = await prisma.venue.create({
      data: {
        name,
        address: `${name} street address, ${area ?? city}`,
        city,
        area,
        latitude,
        longitude,
        description,
        phone: key === 'corner' ? '+84 28 0000 0000' : null,
        status,
        createdById: adminId,
      },
    });
    venue[key] = v.id;
  }

  // Reviews (FR-14): one per user per venue. The HIDDEN one must not appear or count.
  const [fan1, fan2, fan3] = fans;
  const reviews: {
    venue: string;
    userId: string;
    rating: number;
    content: string | null;
    hidden?: boolean;
  }[] = [
    {
      venue: 'corner',
      userId: fan1.id,
      rating: 5,
      content: 'Big screen, great atmosphere for El Clásico.',
    },
    { venue: 'corner', userId: fan2.id, rating: 4, content: null },
    {
      venue: 'corner',
      userId: fan3.id,
      rating: 1,
      content: 'Hidden by a moderator.',
      hidden: true,
    },
    {
      venue: 'penya',
      userId: fan2.id,
      rating: 4,
      content: 'Friendly crowd, arrive early.',
    },
    // Camp Nou Café has no reviews: avgRating null, reviewCount 0
  ];
  for (const [i, r] of reviews.entries()) {
    await prisma.venueReview.create({
      data: {
        venueId: venue[r.venue],
        userId: r.userId,
        rating: r.rating,
        content: r.content,
        status: r.hidden ? UgcStatus.HIDDEN : UgcStatus.VISIBLE,
        createdAt: new Date(Date.now() - (i + 1) * DAY_MS),
      },
    });
  }
  // Counters are derived from VISIBLE reviews only (same rule the write side will follow).
  for (const key of Object.keys(venue)) {
    const visible = reviews.filter((r) => r.venue === key && !r.hidden);
    const avg = visible.length
      ? visible.reduce((s, r) => s + r.rating, 0) / visible.length
      : null;
    await prisma.venue.update({
      where: { id: venue[key] },
      data: {
        reviewCount: visible.length,
        avgRating: avg === null ? null : Math.round(avg * 10) / 10,
      },
    });
  }

  // Watch parties (FR-12) start 30 minutes before kick-off.
  const party = async (
    venueKey: string,
    matchKey: string,
    title: string,
    status: PublishStatus,
    attendees: { id: string }[] = [],
    capacity: number | null = null,
  ) =>
    prisma.watchParty.create({
      data: {
        venueId: venue[venueKey],
        matchId: match[matchKey].id,
        title,
        organizerName: 'Penya Barcelonista Vietnam',
        startsAt: new Date(
          match[matchKey].kickoffAt.getTime() - 30 * 60 * 1000,
        ),
        capacity,
        attendeeCount: attendees.length, // kept equal to the attendance rows
        status,
        createdById: adminId,
        attendances: { create: attendees.map((u) => ({ userId: u.id })) },
      },
    });

  await party(
    'corner',
    'villarreal',
    'Villarreal vs Barça at the Corner',
    PublishStatus.PUBLISHED,
    [fan1, fan2],
    80,
  );
  await party(
    'corner',
    'inter',
    'Champions League night: Barça vs Inter',
    PublishStatus.PUBLISHED,
    [fan1],
  );
  await party(
    'penya',
    'inter',
    'Penya screening: Barça vs Inter',
    PublishStatus.PUBLISHED,
  );
  await party(
    'hanoi',
    'villarreal',
    'Hanoi culés watch Villarreal vs Barça',
    PublishStatus.PUBLISHED,
    [fan3],
  );
  // Hidden from the list for different reasons:
  await party(
    'corner',
    'clasico',
    'Clásico party (already started)',
    PublishStatus.PUBLISHED,
    [fan1],
  );
  await party(
    'cafe',
    'athletic',
    'Draft party (must be hidden)',
    PublishStatus.DRAFT,
  );
  // fan1 registered before it was withdrawn: they still see it, marked as cancelled (FR-26).
  await party(
    'cafe',
    'athletic',
    'Withdrawn party (cancelled)',
    PublishStatus.WITHDRAWN,
    [fan1],
  );
  await party(
    'withdrawn',
    'inter',
    'Party at a withdrawn venue',
    PublishStatus.PUBLISHED,
    [fan2],
  );
}

// ===================== Community (Phase 5.2) =====================

async function seedCommunity(
  fans: { id: string }[],
  match: Record<string, SeededMatch>,
) {
  // Match discussions are recreated with the seeded matches; topic discussions belong to the seed.
  // Comments cascade from discussions.
  await prisma.discussion.deleteMany({ where: { type: DiscussionType.TOPIC } });

  const [fan1, fan2, fan3] = fans;
  const now = Date.now();
  const at = (hoursAgo: number) => new Date(now - hoursAgo * HOUR_MS);

  /** Creates one comment; createdAt = updatedAt unless the comment was edited later. */
  const comment = (
    discussionId: string,
    userId: string,
    content: string,
    hoursAgo: number,
    opts: {
      parentId?: string;
      status?: UgcStatus;
      editedHoursAgo?: number;
    } = {},
  ) =>
    prisma.comment.create({
      data: {
        discussionId,
        userId,
        content,
        parentId: opts.parentId ?? null,
        clientRequestId: crypto.randomUUID(),
        status: opts.status ?? UgcStatus.VISIBLE,
        createdAt: at(hoursAgo),
        updatedAt: at(opts.editedHoursAgo ?? hoursAgo),
      },
    });

  // Clásico thread: every visibility case the API must handle.
  const clasico = await prisma.discussion.findUniqueOrThrow({
    where: { matchId: match.clasico.id },
  });
  const c1 = await comment(clasico.id, fan1.id, 'What a Clásico!', 44);
  await comment(
    clasico.id,
    fan2.id,
    'Lamine was unreal in stoppage time.',
    43,
    { parentId: c1.id },
  );
  await comment(clasico.id, fan3.id, 'Hidden reply (insult).', 42, {
    parentId: c1.id,
    status: UgcStatus.HIDDEN,
  });
  await comment(clasico.id, fan2.id, 'Raphinha penalty was clear.', 40, {
    editedHoursAgo: 39,
  });
  // Deleted by its author but it has a visible reply: shown as a placeholder without text.
  const c3 = await comment(
    clasico.id,
    fan3.id,
    'Deleted text (must not be shown).',
    38,
    { status: UgcStatus.DELETED },
  );
  await comment(clasico.id, fan1.id, 'Agreed with the comment above.', 37, {
    parentId: c3.id,
  });
  // Hidden by a moderator and without replies: not listed at all.
  await comment(clasico.id, fan3.id, 'Hidden comment (spam).', 36, {
    status: UgcStatus.HIDDEN,
  });
  await comment(
    clasico.id,
    fan1.id,
    'See you at the Corner for Villarreal!',
    30,
  );

  // The cancelled cup match has a closed discussion: new comments answer 409 DISCUSSION_CLOSED.
  await prisma.discussion.update({
    where: { matchId: match['valencia-cup'].id },
    data: { isOpen: false },
  });

  // Topic discussions (FR-20)
  const captain = await prisma.discussion.create({
    data: {
      type: DiscussionType.TOPIC,
      title: 'Who should be the next Barça captain?',
      createdAt: at(72),
    },
  });
  await comment(captain.id, fan2.id, 'Pedri, no doubt.', 70);
  await comment(captain.id, fan3.id, 'Araújo leads by example.', 65);
  await prisma.discussion.create({
    data: {
      type: DiscussionType.TOPIC,
      title: 'Best La Masia graduate ever?',
      createdAt: at(48),
    },
  });
  const archived = await prisma.discussion.create({
    data: {
      type: DiscussionType.TOPIC,
      title: 'Season review (closed)',
      isOpen: false,
      createdAt: at(200),
    },
  });
  await comment(archived.id, fan1.id, 'Great season overall.', 199);
}

// ===================== Polls (Phase 5.3) =====================

async function seedPolls(
  adminId: string,
  fans: { id: string }[],
  match: Record<string, SeededMatch>,
) {
  // Polls are admin content: the seed owns them all. Options and votes cascade.
  await prisma.poll.deleteMany();

  const [fan1, fan2, fan3] = fans;
  const now = Date.now();

  /**
   * Creates a poll; votes maps option index -> voters.
   * vote_count is set from the same data, so the counters match the vote rows.
   */
  const poll = async (
    question: string,
    status: PollStatus,
    labels: string[],
    votes: Record<number, { id: string }[]> = {},
    extra: {
      matchId?: string;
      closesAt?: Date;
      hoursAgo?: number;
      kind?: PollKind;
    } = {},
  ) => {
    const kind = extra.kind ?? PollKind.MANUAL;
    const created = await prisma.poll.create({
      data: {
        question,
        status,
        kind,
        matchId: extra.matchId ?? null,
        closesAt: extra.closesAt ?? null,
        // D-06: polls of the community job have no creator
        createdById: kind === PollKind.MANUAL ? adminId : null,
        createdAt: new Date(now - (extra.hoursAgo ?? 0) * HOUR_MS),
        options: {
          create: labels.map((label, i) => ({
            label,
            sortOrder: i + 1,
            voteCount: votes[i]?.length ?? 0,
          })),
        },
      },
      include: { options: { orderBy: { sortOrder: 'asc' } } },
    });
    await prisma.pollVote.createMany({
      data: Object.entries(votes).flatMap(([i, voters]) =>
        voters.map((u) => ({
          pollId: created.id,
          optionId: created.options[Number(i)].id,
          userId: u.id,
        })),
      ),
    });
  };

  // Open, linked to the Clásico, fan1 has not voted yet. Shaped like the community job's
  // player-of-the-match poll (D-06), so the job does not open a second one for the Clásico.
  await poll(
    'Player of the match: FC Barcelona 3–1 Real Madrid',
    PollStatus.OPEN,
    ['Lamine Yamal', 'Raphinha', 'Pedri', 'Robert Lewandowski'],
    { 0: [fan2, fan3] },
    {
      matchId: match.clasico.id,
      closesAt: new Date(now + 1 * DAY_MS),
      hoursAgo: 40,
      kind: PollKind.MATCH_MOTM,
    },
  );
  // Open without a closing time and without votes.
  await poll(
    'Best home kit of the decade?',
    PollStatus.OPEN,
    ['2014/15', '2018/19', '2024/25'],
    {},
    { hoursAgo: 20 },
  );
  // Closed: final results visible to everyone (a prediction poll, closed at kick-off).
  await poll(
    'FC Barcelona vs Real Madrid: who wins?',
    PollStatus.CLOSED,
    ['FC Barcelona win', 'Draw', 'Real Madrid win'],
    { 0: [fan1, fan2], 1: [fan3] },
    {
      matchId: match.clasico.id,
      hoursAgo: 60,
      kind: PollKind.MATCH_PREDICTION,
    },
  );
  // The upcoming matches get their prediction polls from the community job (every 10 minutes
  // and at start-up), or at once with POST /api/v1/admin/polls/auto.
  // Still OPEN in the table but its closing time has passed: treated as closed.
  await poll(
    'Score prediction vs Sevilla?',
    PollStatus.OPEN,
    ['0-1', '0-2', '1-1'],
    { 1: [fan1] },
    {
      matchId: match.sevilla.id,
      closesAt: new Date(now - HOUR_MS),
      hoursAgo: 220,
    },
  );
  await poll('Draft poll (must be hidden)', PollStatus.DRAFT, ['Yes', 'No']);
}

// ===================== Reports & moderation (Phase 6.1) =====================

async function seedReports(moderatorId: string, fans: { id: string }[]) {
  // Runs last: it points at comments and reviews created above. Decisions cascade.
  await prisma.report.deleteMany();
  const [fan1, fan2, fan3] = fans;

  const commentId = async (content: string) =>
    (await prisma.comment.findFirstOrThrow({ where: { content } })).id;
  const reviewId = async (venueName: string, userId: string) =>
    (
      await prisma.venueReview.findFirstOrThrow({
        where: { userId, venue: { name: venueName } },
      })
    ).id;

  const penalty = await commentId('Raphinha penalty was clear.');
  // Pending: two users reported the same comment. Deciding one resolves both (C-09).
  await prisma.report.create({
    data: {
      reporterId: fan1.id,
      commentId: penalty,
      reason: ReportReason.ABUSE,
      note: 'Mocks other fans.',
    },
  });
  await prisma.report.create({
    data: {
      reporterId: fan3.id,
      commentId: penalty,
      reason: ReportReason.SPAM,
    },
  });
  // Pending: a review.
  await prisma.report.create({
    data: {
      reporterId: fan2.id,
      reviewId: await reviewId('Blaugrana Corner', fan1.id),
      reason: ReportReason.MISINFORMATION,
      note: 'The screen is small.',
    },
  });

  // History: already resolved reports with their decisions.
  const resolved = async (
    data: Prisma.ReportUncheckedCreateInput,
    action: ModerationAction,
  ) =>
    prisma.report.create({
      data: {
        ...data,
        status:
          action === ModerationAction.HIDE
            ? ReportStatus.ACTIONED
            : ReportStatus.DISMISSED,
        decision: { create: { moderatorId, action, note: 'Seeded decision.' } },
      },
    });
  await resolved(
    {
      reporterId: fan1.id,
      commentId: await commentId('Hidden comment (spam).'),
      reason: ReportReason.SPAM,
    },
    ModerationAction.HIDE,
  );
  await resolved(
    {
      reporterId: fan2.id,
      reviewId: await reviewId('Blaugrana Corner', fan3.id),
      reason: ReportReason.ABUSE,
    },
    ModerationAction.HIDE,
  );
  await resolved(
    {
      reporterId: fan3.id,
      commentId: await commentId('What a Clásico!'),
      reason: ReportReason.OFF_TOPIC,
    },
    ModerationAction.DISMISS,
  );
}

async function main() {
  const { admin, moderator, fans } = await seedStaff();
  await seedContent(admin.id);
  const match = await seedMatches(admin.id);
  await seedVenues(admin.id, fans, match);
  await seedCommunity(fans, match);
  await seedPolls(admin.id, fans, match);
  await seedReports(moderator.id, fans);
  console.log('Seed done.');
}

main()
  .catch((err) => {
    console.error(err);
    process.exitCode = 1;
  })
  .finally(() => prisma.$disconnect());
