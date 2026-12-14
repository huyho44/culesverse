import { MatchStatus, UserRole } from '@prisma/client';
import { api, createTestApp, resetDatabase, TestApp } from './support/app.js';
import { Factory, hoursFromNow } from './support/factory.js';

/** FR-25 to FR-27 content management, NFR-06 administrator role. */
describe('Administration (e2e)', () => {
  let app: TestApp;
  let f: Factory;
  let admin: Awaited<ReturnType<Factory['user']>>;

  beforeAll(async () => {
    app = await createTestApp();
    await resetDatabase(app);
    f = new Factory(app);
    admin = await f.user(UserRole.ADMIN);
  });
  afterAll(() => app.close());

  const as = () => api(app, admin.token);

  it('NFR-06: members and moderators cannot manage content; nothing is stored', async () => {
    const [member, moderator] = [
      await f.user(),
      await f.user(UserRole.MODERATOR),
    ];
    for (const token of [member.token, moderator.token]) {
      await api(app, token)
        .post('/admin/news')
        .send({ title: 'x', publisher: 'y' })
        .expect(403);
      await api(app, token).get('/admin/news').expect(403);
      await api(app, token).get('/admin/quiz-questions').expect(403);
      await api(app, token).post('/admin/polls/auto').expect(403);
    }
    expect(await f.db.newsItem.count()).toBe(0);
  });

  it('A-11: only an administrator can run the club sync; a provider problem is 503 and writes nothing', async () => {
    const member = await f.user();
    await api(app, member.token).post('/admin/sync/club').expect(403);
    // The e2e config has no FOOTBALL_API_KEY, so the provider refuses before any call.
    const res = await as().post('/admin/sync/club').expect(503);
    expect(res.body.error.code).toBe('SERVICE_UNAVAILABLE');
    expect(await f.db.player.count()).toBe(0);
  });

  it('A-12: only an administrator can run the H2H sync; with no opponents it calls nothing', async () => {
    const member = await f.user();
    await api(app, member.token).post('/admin/sync/h2h').expect(403);
    // No imported match of the club this season: nothing is due, so the provider is not called.
    const res = await as().post('/admin/sync/h2h').expect(200);
    expect(res.body).toEqual({
      opponents: 0,
      due: 0,
      synced: 0,
      stoppedBy: null,
    });
  });

  describe('FR-25 news, history, highlights', () => {
    it('AC: an item needs a title and source; it is public only once published; withdrawing removes it', async () => {
      await as().post('/admin/news').send({ title: 'No source' }).expect(400);

      const draft = await as()
        .post('/admin/news')
        .send({ title: 'Pedri renews', publisher: 'FC Barcelona' })
        .expect(201);
      expect(draft.body.status).toBe('DRAFT');
      await api(app).get(`/news/${draft.body.id}`).expect(404);

      await as()
        .patch(`/admin/news/${draft.body.id}`)
        .send({ status: 'PUBLISHED', isOfficial: true })
        .expect(200);
      const feed = await api(app).get('/news').expect(200);
      expect(feed.body.items[0]).toMatchObject({
        id: draft.body.id,
        isOfficial: true,
        publishedAt: expect.any(String),
      });

      await as()
        .patch(`/admin/news/${draft.body.id}`)
        .send({ status: 'WITHDRAWN' })
        .expect(200);
      await api(app).get(`/news/${draft.body.id}`).expect(404);
    });

    it('AC: match content must reference an existing match', async () => {
      const res = await as()
        .post('/admin/highlights')
        .send({
          matchId: '00000000-0000-4000-8000-000000000000',
          title: 'x',
          sourceName: 'y',
          videoUrl: 'https://example.com/v',
        })
        .expect(400);
      expect(res.body.error.details).toEqual([
        { field: 'matchId', issue: 'NOT_FOUND' },
      ]);
    });

    it('AC: a published highlight appears on its match page', async () => {
      const match = await f.match({
        status: MatchStatus.FINISHED,
        kickoffAt: hoursFromNow(-24),
      });
      const h = await as()
        .post('/admin/highlights')
        .send({
          matchId: match.id,
          title: 'All goals',
          sourceName: 'LaLiga',
          videoUrl: 'https://example.com/v',
        })
        .expect(201);
      await as()
        .patch(`/admin/highlights/${h.body.id}`)
        .send({ status: 'PUBLISHED' })
        .expect(200);
      const res = await api(app)
        .get(`/matches/${match.id}/highlights`)
        .expect(200);
      expect(res.body.items.map((i: { title: string }) => i.title)).toEqual([
        'All goals',
      ]);
    });

    it('drafts are listed for the administrator only', async () => {
      await as()
        .post('/admin/history')
        .send({
          category: 'TROPHY',
          title: 'Draft trophy',
          description: 'x',
          source: 'FC Barcelona',
        })
        .expect(201);
      const res = await as().get('/admin/history?status=DRAFT').expect(200);
      expect(res.body.items.map((i: { title: string }) => i.title)).toEqual([
        'Draft trophy',
      ]);
      expect((await api(app).get('/history').expect(200)).body.items).toEqual(
        [],
      );
    });

    it('AC: a history entry needs a source, is browsable once published, and withdrawing removes it', async () => {
      const entry = {
        category: 'TROPHY',
        title: 'Wembley 1992',
        eventDate: '1992-05-20',
        description: 'The first European Cup.',
      };
      const refused = await as().post('/admin/history').send(entry).expect(400);
      expect(refused.body.error.details[0].field).toBe('source');

      const { id } = (
        await as()
          .post('/admin/history')
          .send({ ...entry, source: 'FC Barcelona' })
          .expect(201)
      ).body;
      const titles = async () =>
        (await api(app).get('/history').expect(200)).body.items.map(
          (i: { title: string }) => i.title,
        );
      const patch = (body: object) =>
        as().patch(`/admin/history/${id}`).send(body);
      expect(await titles()).toEqual([]);
      await patch({ status: 'PUBLISHED' }).expect(200);
      expect(await titles()).toEqual(['Wembley 1992']);
      await patch({ source: null }).expect(400); // the source cannot be cleared either
      await patch({ status: 'WITHDRAWN' }).expect(200);
      expect(await titles()).toEqual([]);
    });
  });

  describe('FR-26 venues and watch parties', () => {
    it('AC: a venue with name, city and address can be published and is then browsable', async () => {
      await as()
        .post('/admin/venues')
        .send({
          name: 'No address',
          city: 'Hanoi',
          latitude: 21,
          longitude: 105,
        })
        .expect(400);
      const v = await as()
        .post('/admin/venues')
        .send({
          name: 'Culé House',
          address: '1 Hang Bai',
          city: 'Hanoi',
          latitude: 21.03,
          longitude: 105.85,
        })
        .expect(201);
      expect(
        (await api(app).get('/venues?city=Hanoi').expect(200)).body.items,
      ).toEqual([]);
      await as()
        .patch(`/admin/venues/${v.body.id}`)
        .send({ status: 'PUBLISHED' })
        .expect(200);
      expect(
        (await api(app).get('/venues?city=Hanoi').expect(200)).body.items[0].id,
      ).toBe(v.body.id);
    });

    it('A-15: an uploaded venue photo is shown to everyone, and can be replaced and removed', async () => {
      const venue = await f.venue(admin.id);
      const path = `/admin/venues/${venue.id}/photo`;
      const jpeg = Buffer.from([0xff, 0xd8, 0xff, 0xe0, 1, 2, 3]);
      const photoUrl = async () =>
        (await api(app).get(`/venues/${venue.id}`).expect(200)).body
          .imageUrl as string | null;

      const first = await as()
        .put(path)
        .attach('photo', jpeg, 'bar.jpg')
        .expect(200);
      expect(first.body.imageUrl).toMatch(
        new RegExp(`^/api/v1/venues/${venue.id}/photo\\?v=\\d+$`),
      );
      expect(await photoUrl()).toBe(first.body.imageUrl);

      // a guest can load it, with the type of the real content
      const served = await api(app)
        .get(first.body.imageUrl.replace('/api/v1', ''))
        .expect(200)
        .expect('Content-Type', 'image/jpeg')
        .expect('X-Content-Type-Options', 'nosniff');
      expect(served.headers['cache-control']).toContain('immutable');
      expect(Buffer.compare(served.body, jpeg)).toBe(0);

      const second = await as()
        .put(path)
        .attach('photo', jpeg, 'bar.jpg')
        .expect(200);
      expect(second.body.imageUrl).not.toBe(first.body.imageUrl);
      expect(await f.db.venuePhoto.count()).toBe(1); // replaced, not added

      // changing other fields keeps the photo
      await as()
        .patch(`/admin/venues/${venue.id}`)
        .send({ phone: '123' })
        .expect(200);
      expect(await photoUrl()).toBe(second.body.imageUrl);

      await as().delete(path).expect(204);
      await as().delete(path).expect(204); // idempotent
      expect(await photoUrl()).toBeNull();
      await api(app).get(`/venues/${venue.id}/photo`).expect(404);
    });

    it('A-15: a photo upload is refused for members, non-pictures, large files and unknown venues', async () => {
      const venue = await f.venue(admin.id);
      const path = `/admin/venues/${venue.id}/photo`;
      const jpeg = Buffer.from([0xff, 0xd8, 0xff, 0xe0]);
      const member = await f.user();

      await api(app, member.token)
        .put(path)
        .attach('photo', jpeg, 'a.jpg')
        .expect(403);
      const html = await as()
        .put(path)
        .attach('photo', Buffer.from('<html>'), {
          filename: 'a.jpg',
          contentType: 'image/jpeg', // the claim is not trusted
        })
        .expect(400);
      expect(html.body.error.details).toEqual([
        { field: 'photo', issue: 'UNSUPPORTED_TYPE' },
      ]);
      await as().put(path).expect(400);
      await as()
        .put(path)
        .attach('photo', Buffer.alloc(2 * 1024 * 1024 + 1, 0xff), 'big.jpg')
        .expect(413);
      await as()
        .put('/admin/venues/00000000-0000-4000-8000-000000000000/photo')
        .attach('photo', jpeg, 'a.jpg')
        .expect(404);
      expect(await f.db.venuePhoto.count()).toBe(0);
    });

    it('AC: a watch party must reference an existing match and venue', async () => {
      const venue = await f.venue(admin.id);
      const res = await as()
        .post('/admin/watch-parties')
        .send({
          venueId: venue.id,
          matchId: '00000000-0000-4000-8000-000000000000',
          title: 'x',
          startsAt: hoursFromNow(24).toISOString(),
        })
        .expect(400);
      expect(res.body.error.details).toEqual([
        { field: 'matchId', issue: 'NOT_FOUND' },
      ]);
    });

    it('AC: withdrawing removes a party from browsing; registered users see it as cancelled', async () => {
      const venue = await f.venue(admin.id);
      const match = await f.match();
      const p = await as()
        .post('/admin/watch-parties')
        .send({
          venueId: venue.id,
          matchId: match.id,
          title: 'Watch together',
          startsAt: hoursFromNow(24).toISOString(),
        })
        .expect(201);
      await as()
        .patch(`/admin/watch-parties/${p.body.id}`)
        .send({ status: 'PUBLISHED' })
        .expect(200);
      const fan = await f.user();
      await api(app, fan.token)
        .put(`/watch-parties/${p.body.id}/attendance`)
        .expect(200);

      await as()
        .patch(`/admin/watch-parties/${p.body.id}`)
        .send({ status: 'WITHDRAWN' })
        .expect(200);
      const list = await api(app).get('/watch-parties').expect(200);
      expect(
        list.body.items.some((i: { id: string }) => i.id === p.body.id),
      ).toBe(false);
      const seen = await api(app, fan.token)
        .get(`/watch-parties/${p.body.id}`)
        .expect(200);
      expect(seen.body.cancelled).toBe(true);
      await api(app).get(`/watch-parties/${p.body.id}`).expect(404);
    });
  });

  describe('FR-27 polls, stories and quizzes', () => {
    it('AC: a poll needs at least two options; it can be opened and closed, keeping its results', async () => {
      await as()
        .post('/admin/polls')
        .send({ question: 'One option?', options: ['Only'] })
        .expect(400);
      const poll = await as()
        .post('/admin/polls')
        .send({ question: 'Best kit?', options: ['Home', 'Away'] })
        .expect(201);
      await as()
        .patch(`/admin/polls/${poll.body.id}`)
        .send({ status: 'OPEN' })
        .expect(200);

      const fan = await f.user();
      await api(app, fan.token)
        .post(`/polls/${poll.body.id}/votes`)
        .send({ optionId: poll.body.options[0].id })
        .expect(201);

      const closed = await as()
        .patch(`/admin/polls/${poll.body.id}`)
        .send({ status: 'CLOSED' })
        .expect(200);
      expect(
        closed.body.options.map((o: { voteCount: number }) => o.voteCount),
      ).toEqual([1, 0]);
      const late = await f.user();
      await api(app, late.token)
        .post(`/polls/${poll.body.id}/votes`)
        .send({ optionId: poll.body.options[1].id })
        .expect(409);
      await as()
        .patch(`/admin/polls/${poll.body.id}`)
        .send({ status: 'OPEN' })
        .expect(409); // closed stays closed
    });

    it('AC: a quiz question without a correct answer is rejected; stories are published without a quiz (A-13)', async () => {
      const bad = await as()
        .post('/admin/quiz-questions')
        .send({
          prompt: 'Q?',
          difficulty: 'EASY',
          options: [
            { label: 'a', isCorrect: false },
            { label: 'b', isCorrect: false },
          ],
        })
        .expect(400);
      expect(bad.body.error.details).toEqual([
        { field: 'options', issue: 'ONE_CORRECT_ANSWER' },
      ]);

      const created = await as()
        .post('/admin/quiz-questions')
        .send({
          prompt: 'Founded in?',
          difficulty: 'EASY',
          topic: 'founding',
          explanation: '29 November 1899.',
          options: [
            { label: '1899', isCorrect: true },
            { label: '1902', isCorrect: false },
          ],
        })
        .expect(201);
      expect(created.body).toMatchObject({
        isActive: true,
        lastUsedOn: null,
        options: [
          { label: '1899', isCorrect: true },
          { label: '1902', isCorrect: false },
        ],
      });
      const retired = await as()
        .patch(`/admin/quiz-questions/${created.body.id}`)
        .send({ isActive: false })
        .expect(200);
      expect(retired.body.isActive).toBe(false);
      const list = await as()
        .get('/admin/quiz-questions?active=false')
        .expect(200);
      expect(list.body.items.map((q: { id: string }) => q.id)).toContain(
        created.body.id,
      );

      const day = new Date(Date.now() + 7 * 3600e3).toISOString().slice(0, 10);
      const story = await as()
        .post('/admin/stories')
        .send({ title: 'No quiz', body: 'Text', publishDate: day })
        .expect(201);
      expect(story.body).not.toHaveProperty('quiz');
      await as()
        .patch(`/admin/stories/${story.body.id}`)
        .send({ status: 'PUBLISHED' })
        .expect(200);
      await api(app).get(`/stories/${story.body.id}`).expect(200);
      // the old "quiz" field is no longer accepted
      await as()
        .post('/admin/stories')
        .send({ title: 'x', body: 'y', publishDate: day, quiz: null })
        .expect(400);
    });
  });
  describe('A-21 users, audit log and dashboard', () => {
    it('NFR-06: only administrators manage accounts, read the full log and the dashboard', async () => {
      const [member, moderator] = [
        await f.user(),
        await f.user(UserRole.MODERATOR),
      ];
      for (const token of [member.token, moderator.token]) {
        await api(app, token).get('/admin/users').expect(403);
        await api(app, token).get('/admin/audit-log').expect(403);
        await api(app, token).get('/admin/dashboard').expect(403);
        await api(app, token)
          .patch(`/admin/users/${member.id}`)
          .send({ status: 'SUSPENDED' })
          .expect(403);
      }
      await api(app, member.token).get('/moderation/audit-log').expect(403);
      expect(
        (await f.db.user.findUniqueOrThrow({ where: { id: member.id } }))
          .status,
      ).toBe('ACTIVE');
    });

    it('finds accounts by part of the name or e-mail, any case', async () => {
      const target = await f.user(UserRole.USER, 'Ronaldinho Gaucho');
      const res = await as().get('/admin/users?q=ronaldINHO').expect(200);
      expect(res.body.items.map((u: { id: string }) => u.id)).toEqual([
        target.id,
      ]);
      expect(res.body.items[0]).not.toHaveProperty('passwordHash');
    });

    it('suspending refuses the tokens already handed out and revokes the sessions', async () => {
      const target = await f.user();
      await f.db.refreshToken.create({
        data: {
          userId: target.id,
          tokenHash: `hash-${target.id}`,
          expiresAt: hoursFromNow(24),
        },
      });
      await api(app, target.token).get('/me').expect(200);
      await as()
        .patch(`/admin/users/${target.id}`)
        .send({ status: 'SUSPENDED' })
        .expect(200);
      const res = await api(app, target.token).get('/me').expect(403);
      expect(res.body.error.message).toMatch(/suspended/);
      // Public pages still open, as a guest.
      await api(app, target.token).get('/news').expect(200);
      expect(
        await f.db.refreshToken.count({
          where: { userId: target.id, revokedAt: null },
        }),
      ).toBe(0);

      await as()
        .patch(`/admin/users/${target.id}`)
        .send({ status: 'ACTIVE' })
        .expect(200);
      await api(app, target.token).get('/me').expect(200);
    });

    it('a new role applies to the next request, without signing in again', async () => {
      const target = await f.user();
      await api(app, target.token).get('/moderation/reports').expect(403);
      await as()
        .patch(`/admin/users/${target.id}`)
        .send({ role: 'MODERATOR' })
        .expect(200);
      await api(app, target.token).get('/moderation/reports').expect(200);
    });

    it('an administrator cannot change their own account; null is refused', async () => {
      await as()
        .patch(`/admin/users/${admin.id}`)
        .send({ role: 'USER' })
        .expect(409);
      const other = await f.user();
      await as()
        .patch(`/admin/users/${other.id}`)
        .send({ role: null })
        .expect(400);
      expect(
        (await f.db.user.findUniqueOrThrow({ where: { id: admin.id } })).role,
      ).toBe(UserRole.ADMIN);
    });

    it('every successful write is logged with who, what and when; a refused one is not', async () => {
      const before = await f.db.auditLog.count();
      const created = await as()
        .post('/admin/news')
        .send({ title: 'Logged article', publisher: 'FC Barcelona' })
        .expect(201);
      await as().post('/admin/news').send({ title: '' }).expect(400);
      expect(await f.db.auditLog.count()).toBe(before + 1);

      const res = await as().get('/admin/audit-log?limit=1').expect(200);
      expect(res.body.items[0]).toMatchObject({
        area: 'ADMIN',
        action: 'CREATE',
        targetType: 'news',
        targetId: created.body.id,
        summary: 'Logged article',
        actor: { id: admin.id, role: 'ADMIN' },
      });
    });

    it('moderators read only the moderation part of the log', async () => {
      const moderator = await f.user(UserRole.MODERATOR);
      await f.db.auditLog.create({
        data: {
          actorId: moderator.id,
          area: 'MODERATION',
          action: 'HIDE',
          targetType: 'reports',
        },
      });
      const res = await api(app, moderator.token)
        .get('/moderation/audit-log')
        .expect(200);
      expect(res.body.items.length).toBeGreaterThan(0);
      expect(
        res.body.items.every((e: { area: string }) => e.area === 'MODERATION'),
      ).toBe(true);
    });

    it('the dashboard counts the work waiting in one request', async () => {
      const res = await as().get('/admin/dashboard').expect(200);
      expect(res.body).toMatchObject({
        news: { drafts: expect.any(Number), scheduled: expect.any(Number) },
        quiz: {
          active: { EASY: expect.any(Number), HARD: expect.any(Number) },
        },
        users: { admins: expect.any(Number) },
      });
      expect(Array.isArray(res.body.recentActivity)).toBe(true);
    });
  });
});
