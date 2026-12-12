import {
  EventType,
  MatchPhase,
  MatchStatus,
  PublishStatus,
  UserRole,
} from '@prisma/client';
import { api, createTestApp, resetDatabase, TestApp } from './support/app.js';
import { Factory, hoursFromNow } from './support/factory.js';

/** FR-04 to FR-09: fixtures, match details, statistics, highlights, events/lineups, standings. */
describe('Match (e2e)', () => {
  let app: TestApp;
  let f: Factory;
  let finished: Awaited<ReturnType<Factory['match']>>;
  let upcoming: Awaited<ReturnType<Factory['match']>>;
  let live: Awaited<ReturnType<Factory['match']>>;

  beforeAll(async () => {
    app = await createTestApp();
    await resetDatabase(app);
    f = new Factory(app);
    const admin = await f.user(UserRole.ADMIN);

    finished = await f.match({
      status: MatchStatus.FINISHED,
      kickoffAt: hoursFromNow(-48),
      homeScore: 3,
      awayScore: 1,
    });
    await f.match({
      status: MatchStatus.FINISHED,
      kickoffAt: hoursFromNow(-200),
      homeScore: 0,
      awayScore: 0,
    });
    upcoming = await f.match({
      status: MatchStatus.SCHEDULED,
      kickoffAt: hoursFromNow(72),
    });
    await f.match({
      status: MatchStatus.SCHEDULED,
      kickoffAt: hoursFromNow(24),
    });
    live = await f.match({
      status: MatchStatus.LIVE,
      kickoffAt: hoursFromNow(-1),
      homeScore: 1,
      awayScore: 0,
    });

    const { id: matchId, home, away } = finished;
    await f.db.matchStatistic.createMany({
      data: [
        { matchId, teamId: home.id, statType: 'POSSESSION', value: 64 },
        { matchId, teamId: away.id, statType: 'POSSESSION', value: 36 },
        { matchId, teamId: home.id, statType: 'CORNERS', value: 6 }, // away value not supplied
        { matchId, teamId: home.id, statType: 'RED_CARDS', value: 0 }, // a supplied zero
      ],
    });
    await f.db.matchEvent.createMany({
      data: [
        {
          matchId,
          teamId: home.id,
          minute: 90,
          extraMinute: 3,
          type: EventType.GOAL,
          playerName: 'Late',
        },
        {
          matchId,
          teamId: home.id,
          minute: 12,
          type: EventType.GOAL,
          playerName: 'Early',
        },
        {
          matchId,
          teamId: away.id,
          minute: 90,
          type: EventType.YELLOW_CARD,
          playerName: 'Ninety',
        },
      ],
    });
    await f.db.lineup.create({
      data: {
        matchId,
        teamId: home.id,
        formation: '4-3-3',
        players: {
          create: [
            {
              playerName: 'Striker',
              shirtNumber: 9,
              position: 'F',
              isStarter: true,
            },
            {
              playerName: 'Keeper',
              shirtNumber: 1,
              position: 'G',
              isStarter: true,
            },
            {
              playerName: 'Sub',
              shirtNumber: 16,
              position: 'M',
              isStarter: false,
            },
          ],
        },
      },
    });
    await f.db.highlight.createMany({
      data: [
        {
          title: 'Published',
          sourceName: 'LaLiga',
          videoUrl: 'https://example.com/a',
          status: PublishStatus.PUBLISHED,
        },
        {
          title: 'Draft',
          sourceName: 'LaLiga',
          videoUrl: 'https://example.com/b',
          status: PublishStatus.DRAFT,
        },
      ].map((h) => ({ ...h, matchId, createdById: admin.id })),
    });
    await f.db.standing.create({
      data: {
        competitionId: finished.competition.id,
        teamId: home.id,
        position: 1,
        played: 10,
        won: 8,
        drawn: 1,
        lost: 1,
        goalsFor: 25,
        goalsAgainst: 8,
        points: 25,
        updatedAt: new Date(),
      },
    });
  });
  afterAll(() => app.close());

  it('FR-04 AC: each tab shows only its status; upcoming soonest first, completed newest first', async () => {
    const up = await api(app).get('/matches?status=upcoming').expect(200);
    expect(up.body.items.map((m: { status: string }) => m.status)).toEqual([
      'SCHEDULED',
      'SCHEDULED',
    ]);
    expect(
      new Date(up.body.items[0].kickoffAt) <
        new Date(up.body.items[1].kickoffAt),
    ).toBe(true);

    const done = await api(app).get('/matches?status=completed').expect(200);
    expect(done.body.items[0]).toMatchObject({
      id: finished.id,
      score: { home: 3, away: 1 },
    });

    const live = await api(app).get('/matches?status=live').expect(200);
    expect(live.body.items).toHaveLength(1);
  });

  it('C-02: status is required and must be upcoming, live or completed (400)', async () => {
    await api(app).get('/matches?status=finished').expect(400);
    await api(app).get('/matches').expect(400);
  });

  it('FR-05 AC: a score not supplied yet is null, never 0-0; the page links to its discussion', async () => {
    const res = await api(app).get(`/matches/${upcoming.id}`).expect(200);
    expect(res.body.score).toBeNull();
    expect(res.body.discussionId).toBe(upcoming.discussionId);
  });

  it('FR-06 AC / C-03: a statistic not supplied is null, never 0; a supplied 0 stays 0', async () => {
    const res = await api(app)
      .get(`/matches/${finished.id}/statistics`)
      .expect(200);
    expect(res.body.available).toBe(true);
    expect(res.body.statistics).toEqual([
      { type: 'POSSESSION', home: 64, away: 36 },
      { type: 'CORNERS', home: 6, away: null },
      { type: 'RED_CARDS', home: 0, away: null },
    ]);
  });

  it('FR-06 AC: a match that has not started says statistics are not available yet', async () => {
    const res = await api(app)
      .get(`/matches/${upcoming.id}/statistics`)
      .expect(200);
    expect(res.body).toEqual({
      matchId: upcoming.id,
      available: false,
      statistics: [],
    });
  });

  it('FR-07 AC: only published highlights are listed', async () => {
    const res = await api(app)
      .get(`/matches/${finished.id}/highlights`)
      .expect(200);
    expect(res.body.items.map((h: { title: string }) => h.title)).toEqual([
      'Published',
    ]);
  });

  it('A-16: the completed list counts published highlights only, like the match page', async () => {
    const list = await api(app).get('/matches?status=completed').expect(200);
    expect(list.body.items[0]).toMatchObject({
      id: finished.id,
      highlightCount: 1,
    });
    const page = await api(app).get(`/matches/${finished.id}`).expect(200);
    expect(page.body.highlightCount).toBe(1);
  });

  it('A-16: a guest may not run the highlight import', async () => {
    await api(app).post('/admin/highlight-import').expect(401);
  });

  it('FR-08 AC: events in match order; lineup separates starters and substitutes', async () => {
    const events = await api(app)
      .get(`/matches/${finished.id}/events`)
      .expect(200);
    expect(
      events.body.events.map((e: { playerName: string }) => e.playerName),
    ).toEqual(['Early', 'Ninety', 'Late']);

    const lineups = await api(app)
      .get(`/matches/${finished.id}/lineups`)
      .expect(200);
    expect(lineups.body.lineups[0]).toMatchObject({
      formation: '4-3-3',
      starters: [{ playerName: 'Keeper' }, { playerName: 'Striker' }],
      substitutes: [{ playerName: 'Sub' }],
    });
  });

  it('FR-08 AC: missing data is shown as unavailable', async () => {
    const res = await api(app)
      .get(`/matches/${upcoming.id}/lineups`)
      .expect(200);
    expect(res.body.available).toBe(false);
  });

  it('FR-09 AC: shows a table; a competition without standings is unavailable', async () => {
    const table = await api(app)
      .get(`/competitions/${finished.competition.id}/standings`)
      .expect(200);
    expect(table.body).toMatchObject({
      available: true,
      rows: [{ position: 1, points: 25, goalDifference: 17 }],
    });

    const cup = await f.match({
      status: MatchStatus.FINISHED,
      hasStandings: false,
    });
    const none = await api(app)
      .get(`/competitions/${cup.competition.id}/standings`)
      .expect(200);
    expect(none.body.available).toBe(false);
  });

  describe('Match centre (change log D-05 / A-12)', () => {
    it('a live match card has its phase and minute with stoppage time; a finished one has none', async () => {
      await f.db.match.update({
        where: { id: live.id },
        data: { phase: MatchPhase.FIRST_HALF, elapsed: 45, elapsedExtra: 2 },
      });
      const res = await api(app).get('/matches?status=live').expect(200);
      expect(res.body.items[0]).toMatchObject({
        id: live.id,
        phase: 'FIRST_HALF',
        liveMinute: { elapsed: 45, extra: 2 },
        penalties: null,
        competition: { logoUrl: null },
      });

      const done = await api(app).get(`/matches/${finished.id}`).expect(200);
      expect(done.body.liveMinute).toBeNull();
    });

    it('the match page lists the scorers under their team in match order', async () => {
      const res = await api(app).get(`/matches/${finished.id}`).expect(200);
      expect(
        res.body.goals.home.map((g: { playerName: string }) => g.playerName),
      ).toEqual(['Early', 'Late']);
      expect(res.body.goals.home[1]).toMatchObject({
        minute: 90,
        extraMinute: 3,
      });
      expect(res.body.goals.away).toEqual([]); // the yellow card is not a goal
    });

    it("lineup players carry a photo and a starter's place on the pitch", async () => {
      await f.db.lineupPlayer.updateMany({
        where: { playerName: 'Keeper' },
        data: { grid: '1:1', photoUrl: 'https://example.com/keeper.png' },
      });
      const res = await api(app)
        .get(`/matches/${finished.id}/lineups`)
        .expect(200);
      expect(res.body.lineups[0].starters[0]).toEqual({
        playerName: 'Keeper',
        shirtNumber: 1,
        position: 'G',
        photoUrl: 'https://example.com/keeper.png',
        grid: '1:1',
      });
      expect(res.body.lineups[0].substitutes[0].grid).toBeNull();
    });

    it('H2H lists earlier meetings newest first with a summary seen from the home team', async () => {
      const { home, away, kickoffAt } = finished;
      const before = (days: number) =>
        new Date(kickoffAt.getTime() - days * 24 * 60 * 60 * 1000);
      const meeting = (
        ref: string,
        homeTeamId: string,
        awayTeamId: string,
        score: [number, number],
        at: Date,
        penalties: [number, number] | null = null,
      ) => ({
        providerRef: ref,
        homeTeamId,
        awayTeamId,
        homeScore: score[0],
        awayScore: score[1],
        homePenalties: penalties?.[0] ?? null,
        awayPenalties: penalties?.[1] ?? null,
        competitionName: 'LaLiga',
        season: '2025',
        kickoffAt: at,
      });
      await f.db.headToHead.createMany({
        data: [
          meeting('h1', home.id, away.id, [2, 0], before(100)), // home team won
          meeting('h2', away.id, home.id, [1, 1], before(30), [3, 4]), // draw, on penalties
          meeting('h3', away.id, home.id, [2, 1], before(200)), // away team won
          meeting('h4', home.id, away.id, [5, 0], before(-10)), // after this match: not listed
        ],
      });

      const res = await api(app).get(`/matches/${finished.id}/h2h`).expect(200);
      expect(res.body.available).toBe(true);
      expect(res.body.summary).toEqual({
        played: 3,
        homeWins: 1,
        draws: 1,
        awayWins: 1,
      });
      expect(res.body.meetings.map((m: { score: object }) => m.score)).toEqual([
        { home: 1, away: 1 },
        { home: 2, away: 0 },
        { home: 2, away: 1 },
      ]);
      expect(res.body.meetings[0]).toMatchObject({
        competition: { name: 'LaLiga', logoUrl: null },
        homeTeam: { id: away.id },
        penalties: { home: 3, away: 4 },
      });
    });

    it('H2H without earlier meetings is unavailable, not an error; an unknown match is 404', async () => {
      const res = await api(app).get(`/matches/${upcoming.id}/h2h`).expect(200);
      expect(res.body).toEqual({
        matchId: upcoming.id,
        available: false,
        summary: { played: 0, homeWins: 0, draws: 0, awayWins: 0 },
        meetings: [],
      });
      await api(app)
        .get('/matches/00000000-0000-4000-8000-000000000000/h2h')
        .expect(404);
    });
  });
});
