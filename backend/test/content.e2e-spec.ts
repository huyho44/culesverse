import { HistoryCategory, PublishStatus, UserRole } from '@prisma/client';
import { api, createTestApp, resetDatabase, TestApp } from './support/app.js';
import { Factory, hoursFromNow } from './support/factory.js';

/** FR-01 news, FR-02 history, FR-03 club, FR-22 daily story and quiz. */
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

    it('FR-03 AC: shows the club overview', async () => {
      const res = await api(app).get('/club').expect(200);
      expect(res.body).toMatchObject({
        name: 'FC Barcelona',
        foundedYear: 1899,
      });
    });
  });

  describe('FR-22 daily story and quiz', () => {
    let quizId: string;
    let questions: {
      id: string;
      options: { id: string; isCorrect: boolean }[];
    }[];

    beforeAll(async () => {
      const story = await f.db.story.create({
        data: {
          title: 'Today',
          body: 'Story text',
          publishDate: new Date(
            new Date(Date.now() + 7 * 3600e3).toISOString().slice(0, 10),
          ),
          status: PublishStatus.PUBLISHED,
          createdById: adminId,
          quiz: {
            create: {
              questions: {
                create: [1, 2].map((n) => ({
                  prompt: `Q${n}`,
                  sortOrder: n,
                  explanation: n === 1 ? 'Because 1899.' : null,
                  options: {
                    create: [
                      { label: 'right', isCorrect: true },
                      { label: 'wrong', isCorrect: false },
                    ],
                  },
                })),
              },
            },
          },
        },
        include: {
          quiz: {
            include: {
              questions: {
                include: { options: true },
                orderBy: { sortOrder: 'asc' },
              },
            },
          },
        },
      });
      quizId = story.quiz!.id;
      questions = story.quiz!.questions;
    });

    const answers = (pick: 'right' | 'wrong') =>
      questions.map((q) => ({
        questionId: q.id,
        optionId: q.options.find((o) => o.isCorrect === (pick === 'right'))!.id,
      }));

    it('AC: guests can read the story; the quiz never contains the answers', async () => {
      const res = await api(app).get('/stories/today').expect(200);
      expect(res.body.title).toBe('Today');
      expect(JSON.stringify(res.body)).not.toMatch(
        /isCorrect|explanation|correctOptionId/,
      );
    });

    it('taking the quiz requires sign-in', async () => {
      await api(app)
        .post(`/quizzes/${quizId}/attempts`)
        .send({ answers: answers('right') })
        .expect(401);
    });

    it('an unanswered question produces a validation message', async () => {
      const user = await f.user();
      const res = await api(app, user.token)
        .post(`/quizzes/${quizId}/attempts`)
        .send({ answers: answers('right').slice(0, 1) })
        .expect(400);
      expect(res.body.error.details).toEqual([
        { field: 'answers', issue: 'MISSING_ANSWER' },
      ]);
    });

    it('AC: a registered user gets the score and the supplied explanations; one attempt only', async () => {
      const user = await f.user();
      const res = await api(app, user.token)
        .post(`/quizzes/${quizId}/attempts`)
        .send({ answers: [answers('right')[0], answers('wrong')[1]] })
        .expect(201);
      expect(res.body).toMatchObject({ score: 1, total: 2 });
      expect(
        res.body.results.map(
          (r: { explanation: string | null }) => r.explanation,
        ),
      ).toEqual(['Because 1899.', null]);

      await api(app, user.token)
        .post(`/quizzes/${quizId}/attempts`)
        .send({ answers: answers('right') })
        .expect(409);

      const story = await api(app, user.token)
        .get('/stories/today')
        .expect(200);
      expect(story.body.myAttempt).toMatchObject({ score: 1, total: 2 });
      expect(story.body.myAttempt.review[0].explanation).toBe('Because 1899.');
    });
  });
});
