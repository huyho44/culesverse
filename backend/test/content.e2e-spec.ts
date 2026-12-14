import {
  HistoryCategory,
  PlayerPosition,
  PublishStatus,
  QuizDifficulty,
  TransferDirection,
  UserRole,
} from '@prisma/client';
import { api, createTestApp, resetDatabase, TestApp } from './support/app.js';
import { Factory, hoursFromNow } from './support/factory.js';

/** FR-01 news, FR-02 history, FR-03 club (+ squad, players, transfers: A-11), FR-22 daily story and daily quiz. */
describe('Content (e2e)', () => {
  let app: TestApp;
  let f: Factory;
  let adminId: string;

  beforeAll(async () => {
    app = await createTestApp();
    await resetDatabase(app);
    f = new Factory(app);
    adminId = (await f.user(UserRole.ADMIN)).id;
  });
  afterAll(() => app.close());

  describe('FR-01 news', () => {
    beforeAll(async () => {
      await f.db.newsItem.createMany({
        data: [
          {
            title: 'Older',
            publisher: 'FC Barcelona',
            publishedAt: hoursFromNow(-48),
            isOfficial: true,
          },
          { title: 'Newer', publisher: 'Sport', publishedAt: hoursFromNow(-1) },
          { title: 'No publisher or date', publisher: null, publishedAt: null },
          {
            title: 'Draft',
            publisher: 'x',
            publishedAt: hoursFromNow(-2),
            status: PublishStatus.DRAFT,
          },
          {
            title: 'Withdrawn',
            publisher: 'x',
            publishedAt: hoursFromNow(-3),
            status: PublishStatus.WITHDRAWN,
          },
          // Published for a later time: hidden until then (scheduled publishing).
          { title: 'Scheduled', publisher: 'x', publishedAt: hoursFromNow(5) },
        ].map((n) => ({
          status: PublishStatus.PUBLISHED,
          createdById: adminId,
          ...n,
        })),
      });
    });

    it('AC: lists published items only, newest first, with publisher, date and official label', async () => {
      const res = await api(app).get('/news').expect(200);
      expect(res.body.items.map((i: { title: string }) => i.title)).toEqual([
        'Newer',
        'Older',
        'No publisher or date',
      ]);
      expect(res.body.items[1]).toMatchObject({
        publisher: 'FC Barcelona',
        isOfficial: true,
      });
    });

    it('NFR-04: a missing publisher or date is null (shown as unavailable), never left out', async () => {
      const res = await api(app).get('/news').expect(200);
      expect(res.body.items[2]).toMatchObject({
        publisher: null,
        publishedAt: null,
      });
    });

    it('pages with a cursor without repeating items', async () => {
      const first = await api(app).get('/news?limit=2').expect(200);
      const second = await api(app)
        .get(`/news?limit=2&cursor=${first.body.nextCursor}`)
        .expect(200);
      expect(second.body.items.map((i: { title: string }) => i.title)).toEqual([
        'No publisher or date',
      ]);
      expect(second.body.nextCursor).toBeNull();
    });

    it('a scheduled item is hidden from the list and its page until its time', async () => {
      const scheduled = await f.db.newsItem.findFirstOrThrow({
        where: { title: 'Scheduled' },
      });
      await api(app).get(`/news/${scheduled.id}`).expect(404);
      await f.db.newsItem.update({
        where: { id: scheduled.id },
        data: { publishedAt: hoursFromNow(-100) },
      });
      await api(app).get(`/news/${scheduled.id}`).expect(200);
      await f.db.newsItem.update({
        where: { id: scheduled.id },
        data: { status: PublishStatus.DRAFT },
      });
    });

    it('a draft or withdrawn item is "no longer available" (404)', async () => {
      const draft = await f.db.newsItem.findFirstOrThrow({
        where: { title: 'Draft' },
      });
      await api(app).get(`/news/${draft.id}`).expect(404);
    });
  });

  describe('FR-02 history and FR-03 club', () => {
    beforeAll(async () => {
      await f.db.historyEntry.createMany({
        data: [
          {
            category: HistoryCategory.MILESTONE,
            title: 'Camp Nou',
            eventDate: new Date('1957-09-24'),
            description: 'x',
          },
          {
            category: HistoryCategory.MILESTONE,
            title: 'Founded',
            eventDate: new Date('1899-11-29'),
            description: 'x',
            source: 'Club archive',
          },
          {
            category: HistoryCategory.LEGEND,
            title: 'Cruyff',
            periodLabel: '1973–1978',
            description: 'x',
          },
          {
            category: HistoryCategory.LEGEND,
            title: 'Kubala',
            periodLabel: '1950–1961',
            description: 'x',
          },
        ].map((h) => ({
          status: PublishStatus.PUBLISHED,
          createdById: adminId,
          ...h,
        })),
      });
      await f.db.clubProfile.create({
        data: { id: 1, name: 'FC Barcelona', foundedYear: 1899 },
      });
    });

    it('AC: a category shows only its items, milestones in chronological order, with source', async () => {
      const res = await api(app).get('/history?category=MILESTONE').expect(200);
      expect(res.body.items).toEqual([
        expect.objectContaining({
          title: 'Founded',
          eventDate: '1899-11-29',
          source: 'Club archive',
        }),
        expect.objectContaining({ title: 'Camp Nou', eventDate: '1957-09-24' }),
      ]);
    });

    it('legends have a period instead of a date: oldest period first', async () => {
      const res = await api(app).get('/history?category=LEGEND').expect(200);
      expect(res.body.items).toEqual([
        expect.objectContaining({ title: 'Kubala', eventDate: null }),
        expect.objectContaining({ title: 'Cruyff', periodLabel: '1973–1978' }),
      ]);
    });

    it('FR-03 AC: shows the club overview', async () => {
      const res = await api(app).get('/club').expect(200);
      expect(res.body).toMatchObject({
        name: 'FC Barcelona',
        foundedYear: 1899,
      });
    });
  });

  describe('Club information: squad, players, transfers (change log A-11)', () => {
    let pedriId: string;
    const SEASON = 2026; // FOOTBALL_SEASON default

    beforeAll(async () => {
      const synced = { syncedAt: new Date() };
      const stat = (
        competitionRef: string,
        n: { appearances: number; goals: number | null; rating?: number },
      ) => ({
        season: SEASON,
        competitionRef,
        competitionName:
          competitionRef === '140:2026' ? 'La Liga' : 'UEFA Champions League',
        ...n,
      });
      const pedri = await f.db.player.create({
        data: {
          providerRef: '1',
          name: 'Pedri',
          shirtNumber: 8,
          position: PlayerPosition.MIDFIELDER,
          birthDate: new Date('2002-11-25'),
          inSquad: true,
          ...synced,
          stats: {
            create: [
              stat('140:2026', { appearances: 12, goals: 3, rating: 7.5 }),
              stat('2:2026', { appearances: 4, goals: null, rating: 6.5 }),
            ],
          },
        },
      });
      pedriId = pedri.id;
      await f.db.player.create({
        data: {
          providerRef: '2',
          name: 'Joan García',
          shirtNumber: 1,
          position: PlayerPosition.GOALKEEPER,
          inSquad: true,
          ...synced,
        },
      });
      // Left in the summer window after scoring: not in the squad, still a season leader.
      await f.db.player.create({
        data: {
          providerRef: '3',
          name: 'Gone',
          position: PlayerPosition.ATTACKER,
          inSquad: false,
          ...synced,
          stats: { create: [stat('140:2026', { appearances: 5, goals: 7 })] },
        },
      });
      await f.db.transfer.createMany({
        data: [1, 2, 3].map((n) => ({
          providerKey: `t${n}`,
          playerRef: String(n),
          playerName: `Player ${n}`,
          date: new Date(`2026-0${n}-01`),
          type: n === 2 ? null : 'Loan',
          direction: n === 3 ? TransferDirection.OUT : TransferDirection.IN,
          otherTeamName: `Team ${n}`,
        })),
      });
    });

    it('lists the squad by position with season totals, position counts and leaders', async () => {
      const res = await api(app).get('/club/squad').expect(200);
      expect(res.body.season).toBe(SEASON);
      expect(res.body.players.map((p: { name: string }) => p.name)).toEqual([
        'Joan García', // goalkeepers first
        'Pedri',
      ]);
      expect(res.body.players[1]).toMatchObject({
        appearances: 16,
        goals: 3, // the missing UCL value is not counted as 0, the total stays 3
        rating: 7.25,
      });
      expect(res.body.players[0]).toMatchObject({
        appearances: null,
        goals: null,
      });
      expect(res.body.positions).toEqual([
        { position: 'GOALKEEPER', count: 1 },
        { position: 'DEFENDER', count: 0 },
        { position: 'MIDFIELDER', count: 1 },
        { position: 'ATTACKER', count: 0 },
      ]);
      expect(
        res.body.leaders.goals.map((l: { name: string }) => l.name),
      ).toEqual(['Gone', 'Pedri']);
    });

    it('shows a player with one row per competition; an unknown id is 404', async () => {
      const res = await api(app).get(`/club/players/${pedriId}`).expect(200);
      expect(res.body).toMatchObject({
        name: 'Pedri',
        birthDate: '2002-11-25',
        totals: { appearances: 16, goals: 3 },
      });
      expect(res.body.competitions).toEqual([
        expect.objectContaining({ competitionName: 'La Liga', rating: 7.5 }),
        expect.objectContaining({
          competitionName: 'UEFA Champions League',
          goals: null,
        }),
      ]);
      await api(app)
        .get('/club/players/00000000-0000-4000-8000-000000000000')
        .expect(404);
    });

    it('lists transfers newest first, by direction, page by page', async () => {
      const first = await api(app).get('/club/transfers?limit=2').expect(200);
      expect(first.body.items.map((t: { date: string }) => t.date)).toEqual([
        '2026-03-01',
        '2026-02-01',
      ]);
      expect(first.body.items[1].type).toBeNull();
      const second = await api(app)
        .get(`/club/transfers?limit=2&cursor=${first.body.nextCursor}`)
        .expect(200);
      expect(second.body).toMatchObject({
        items: [expect.objectContaining({ date: '2026-01-01' })],
        nextCursor: null,
      });

      const out = await api(app)
        .get('/club/transfers?direction=OUT')
        .expect(200);
      expect(out.body.items).toEqual([
        expect.objectContaining({ playerName: 'Player 3', direction: 'OUT' }),
      ]);
      await api(app).get('/club/transfers?direction=SIDEWAYS').expect(400);
    });
  });

  describe('FR-22 daily story and daily quiz (change log D-06 / A-13)', () => {
    const vnToday = () =>
      new Date(new Date(Date.now() + 7 * 3600e3).toISOString().slice(0, 10));

    beforeAll(async () => {
      await f.db.story.create({
        data: {
          title: 'Today',
          body: 'Story text',
          publishDate: vnToday(),
          status: PublishStatus.PUBLISHED,
          createdById: adminId,
        },
      });
      // Bank: 2 easy, 2 medium, 1 hard, and one inactive question that is never picked.
      const bank: [QuizDifficulty, string, boolean][] = [
        [QuizDifficulty.EASY, 'E1', true],
        [QuizDifficulty.EASY, 'E2', true],
        [QuizDifficulty.MEDIUM, 'M1', true],
        [QuizDifficulty.MEDIUM, 'M2', true],
        [QuizDifficulty.HARD, 'H1', true],
        [QuizDifficulty.HARD, 'Retired', false],
      ];
      for (const [difficulty, prompt, isActive] of bank) {
        await f.db.quizBankQuestion.create({
          data: {
            difficulty,
            prompt,
            isActive,
            explanation: prompt === 'E1' ? 'Because 1899.' : null,
            createdById: adminId,
            options: {
              create: [
                { label: 'right', isCorrect: true, sortOrder: 1 },
                { label: 'wrong', isCorrect: false, sortOrder: 2 },
              ],
            },
          },
        });
      }
    });

    /** The correct (or wrong) option of each question of today's quiz, read from the database. */
    async function answers(quizId: string, pick: 'right' | 'wrong') {
      const questions = await f.db.quizQuestion.findMany({
        where: { quizId },
        orderBy: { sortOrder: 'asc' },
        include: { options: true },
      });
      return questions.map((q) => ({
        questionId: q.id,
        optionId: q.options.find((o) => o.isCorrect === (pick === 'right'))!.id,
      }));
    }

    it('AC: guests can read the story; it no longer carries a quiz', async () => {
      const res = await api(app).get('/stories/today').expect(200);
      expect(res.body.title).toBe('Today');
      expect(res.body).not.toHaveProperty('quiz');
    });

    it('today’s quiz is made from the bank once a day: 5 questions, easy first, never the answers', async () => {
      const first = await api(app).get('/quizzes/today').expect(200);
      expect(first.body.questions).toHaveLength(5);
      expect(
        first.body.questions.map((q: { prompt: string }) => q.prompt),
      ).toEqual(expect.arrayContaining(['E1', 'E2', 'M1', 'M2', 'H1']));
      expect(first.body.questions[0].prompt).toMatch(/^E/);
      expect(first.body.questions[4].prompt).toBe('H1');
      expect(first.body.myAttempt).toBeNull();
      expect(JSON.stringify(first.body)).not.toMatch(
        /isCorrect|explanation|correctOptionId/,
      );

      // Same quiz for everyone, and the used questions are marked.
      const second = await api(app).get('/quizzes/today').expect(200);
      expect(second.body.id).toBe(first.body.id);
      expect(
        await f.db.quiz.count({ where: { quizDate: { not: null } } }),
      ).toBe(1);
      expect(
        await f.db.quizBankQuestion.count({ where: { lastUsedOn: null } }),
      ).toBe(1); // only the inactive one
    });

    it('taking the quiz requires sign-in', async () => {
      const quiz = await api(app).get('/quizzes/today').expect(200);
      await api(app)
        .post(`/quizzes/${quiz.body.id}/attempts`)
        .send({ answers: await answers(quiz.body.id, 'right') })
        .expect(401);
    });

    it('an unanswered question produces a validation message', async () => {
      const user = await f.user();
      const quiz = await api(app).get('/quizzes/today').expect(200);
      const res = await api(app, user.token)
        .post(`/quizzes/${quiz.body.id}/attempts`)
        .send({ answers: (await answers(quiz.body.id, 'right')).slice(0, 4) })
        .expect(400);
      expect(res.body.error.details).toEqual([
        { field: 'answers', issue: 'MISSING_ANSWER' },
      ]);
    });

    it('AC: a registered user gets the score and the supplied explanations; one attempt only', async () => {
      const user = await f.user();
      const quiz = await api(app).get('/quizzes/today').expect(200);
      const right = await answers(quiz.body.id, 'right');
      const wrong = await answers(quiz.body.id, 'wrong');
      const res = await api(app, user.token)
        .post(`/quizzes/${quiz.body.id}/attempts`)
        .send({ answers: [...right.slice(0, 3), ...wrong.slice(3)] })
        .expect(201);
      expect(res.body).toMatchObject({ score: 3, total: 5 });
      const e1 = quiz.body.questions.findIndex(
        (q: { prompt: string }) => q.prompt === 'E1',
      );
      expect(res.body.results[e1].explanation).toBe('Because 1899.');

      await api(app, user.token)
        .post(`/quizzes/${quiz.body.id}/attempts`)
        .send({ answers: right })
        .expect(409);

      const again = await api(app, user.token)
        .get('/quizzes/today')
        .expect(200);
      expect(again.body.myAttempt).toMatchObject({ score: 3, total: 5 });
      expect(again.body.myAttempt.review[e1].explanation).toBe('Because 1899.');
    });

    it('A-13: an earlier day’s quiz can no longer be taken (409 QUIZ_CLOSED)', async () => {
      const yesterday = await f.db.quiz.create({
        data: {
          quizDate: new Date(vnToday().getTime() - 24 * 3600e3),
          questions: {
            create: {
              prompt: 'Old',
              sortOrder: 1,
              options: { create: [{ label: 'a', isCorrect: true }] },
            },
          },
        },
        include: { questions: { include: { options: true } } },
      });
      const user = await f.user();
      const res = await api(app, user.token)
        .post(`/quizzes/${yesterday.id}/attempts`)
        .send({
          answers: [
            {
              questionId: yesterday.questions[0].id,
              optionId: yesterday.questions[0].options[0].id,
            },
          ],
        })
        .expect(409);
      expect(res.body.error.code).toBe('QUIZ_CLOSED');
    });
  });
});
