import { UserRole } from '@prisma/client';
import { api, createTestApp, resetDatabase, TestApp } from './support/app.js';
import { Factory } from './support/factory.js';

/** FR-23 reports (C-08), FR-24 moderation (C-09), NFR-06 role checks. */
describe('Moderation (e2e)', () => {
  let app: TestApp;
  let f: Factory;
  let moderator: Awaited<ReturnType<Factory['user']>>;
  let reporter: Awaited<ReturnType<Factory['user']>>;
  let discussionId: string;

  beforeAll(async () => {
    app = await createTestApp();
    await resetDatabase(app);
    f = new Factory(app);
    moderator = await f.user(UserRole.MODERATOR);
    reporter = await f.user();
    discussionId = (await f.match()).discussionId;
  });
  afterAll(() => app.close());

  const report = (token: string, targetType: string, targetId: string) =>
    api(app, token)
      .post('/reports')
      .send({ targetType, targetId, reason: 'ABUSE', note: 'Insult' });

  it('FR-23 AC: a report is recorded, enters the queue and is confirmed; once per user', async () => {
    const author = await f.user();
    const comment = await f.comment(discussionId, author.id, 'Rude comment');

    const res = await report(reporter.token, 'COMMENT', comment.id).expect(201);
    expect(res.body).toEqual({
      id: expect.any(String),
      status: 'PENDING',
      createdAt: expect.any(String),
    });

    const again = await report(reporter.token, 'COMMENT', comment.id).expect(
      409,
    );
    expect(again.body.error.code).toBe('ALREADY_REPORTED');

    const queue = await api(app, moderator.token)
      .get('/moderation/reports')
      .expect(200);
    expect(queue.body.items[0]).toMatchObject({
      reason: 'ABUSE',
      status: 'PENDING',
      target: { type: 'COMMENT', id: comment.id, content: 'Rude comment' },
    });
  });

  it('FR-24 / NFR-06: an ordinary member is denied and the stored state remains unchanged', async () => {
    const pending = await f.db.report.findFirstOrThrow({
      where: { status: 'PENDING' },
    });
    await api(app, reporter.token).get('/moderation/reports').expect(403);
    await api(app, reporter.token)
      .post(`/moderation/reports/${pending.id}/decision`)
      .send({ action: 'HIDE' })
      .expect(403);
    expect(
      (await f.db.report.findUniqueOrThrow({ where: { id: pending.id } }))
        .status,
    ).toBe('PENDING');
    expect(await f.db.moderationDecision.count()).toBe(0);
  });

  it('FR-24 AC / C-09: HIDE resolves every pending report on the target and removes it from public view', async () => {
    const author = await f.user();
    const comment = await f.comment(discussionId, author.id, 'Spam link');
    const first = (
      await report(reporter.token, 'COMMENT', comment.id).expect(201)
    ).body.id;
    const other = await f.user();
    const second = (
      await report(other.token, 'COMMENT', comment.id).expect(201)
    ).body.id;

    const res = await api(app, moderator.token)
      .post(`/moderation/reports/${first}/decision`)
      .send({ action: 'HIDE', note: 'Spam' })
      .expect(200);
    expect(res.body).toMatchObject({
      reportId: first,
      status: 'ACTIONED',
      decision: { action: 'HIDE', moderatorId: moderator.id },
      target: { type: 'COMMENT', id: comment.id, status: 'HIDDEN' },
      alsoResolvedReportIds: [second],
    });

    const thread = await api(app)
      .get(`/discussions/${discussionId}/comments`)
      .expect(200);
    expect(JSON.stringify(thread.body)).not.toContain('Spam link');

    const resolved = await api(app, moderator.token)
      .post(`/moderation/reports/${second}/decision`)
      .send({ action: 'DISMISS' })
      .expect(409);
    expect(resolved.body.error.code).toBe('REPORT_RESOLVED');
  });

  it('UF-08: hiding a review removes it from the venue average', async () => {
    const admin = await f.user(UserRole.ADMIN);
    const venue = await f.venue(admin.id);
    const [a, b] = [await f.user(), await f.user()];
    await api(app, a.token)
      .post(`/venues/${venue.id}/reviews`)
      .send({ rating: 5 })
      .expect(201);
    const bad = await api(app, b.token)
      .post(`/venues/${venue.id}/reviews`)
      .send({ rating: 1, content: 'Insult' })
      .expect(201);

    const reportId = (
      await report(reporter.token, 'REVIEW', bad.body.id).expect(201)
    ).body.id;
    await api(app, moderator.token)
      .post(`/moderation/reports/${reportId}/decision`)
      .send({ action: 'HIDE' })
      .expect(200);

    const details = await api(app).get(`/venues/${venue.id}`).expect(200);
    expect(details.body).toMatchObject({ avgRating: 5, reviewCount: 1 });
  });

  it('DISMISS leaves the content visible', async () => {
    const author = await f.user();
    const comment = await f.comment(discussionId, author.id, 'Fair criticism');
    const reportId = (
      await report(reporter.token, 'COMMENT', comment.id).expect(201)
    ).body.id;
    const res = await api(app, moderator.token)
      .post(`/moderation/reports/${reportId}/decision`)
      .send({ action: 'DISMISS' })
      .expect(200);
    expect(res.body).toMatchObject({
      status: 'DISMISSED',
      target: { status: 'VISIBLE' },
    });
  });

  it('FR-24 / A-18: a moderator sees and removes an offensive picture; nobody else can', async () => {
    const author = await f.user();
    const saved = await api(app, author.token)
      .put('/me/avatar')
      .attach('photo', Buffer.from([0xff, 0xd8, 0xff]), 'me.jpg')
      .expect(200);
    const comment = await f.comment(discussionId, author.id, 'Nice goal');
    await report(reporter.token, 'COMMENT', comment.id).expect(201);

    const queue = await api(app, moderator.token)
      .get('/moderation/reports?limit=50')
      .expect(200);
    const item = queue.body.items.find(
      (i: { target: { id: string } }) => i.target.id === comment.id,
    );
    expect(item.target.author.avatarUrl).toBe(saved.body.avatarUrl);

    const remove = (token?: string) =>
      api(app, token).delete(`/moderation/users/${author.id}/avatar`);
    const admin = await f.user(UserRole.ADMIN);
    await remove().expect(401);
    await remove(reporter.token).expect(403);
    await remove(admin.token).expect(403);
    await api(app).get(`/users/${author.id}/avatar`).expect(200);

    await remove(moderator.token).expect(204);
    await api(app).get(`/users/${author.id}/avatar`).expect(404);
    const me = await api(app, author.token).get('/me').expect(200);
    expect(me.body.avatarUrl).toBeNull();

    await api(app, moderator.token)
      .delete('/moderation/users/00000000-0000-4000-8000-000000000000/avatar')
      .expect(404);
  });
});
