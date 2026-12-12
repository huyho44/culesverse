import { api, createTestApp, resetDatabase, TestApp } from './support/app.js';
import { Factory } from './support/factory.js';

/** FR-15 (register, sign in, sign out), FR-16 (profile), NFR-06 (access control). */
describe('Identity (e2e)', () => {
  let app: TestApp;
  let f: Factory;

  beforeAll(async () => {
    app = await createTestApp();
    await resetDatabase(app);
    f = new Factory(app);
  });
  afterAll(() => app.close());

  const credentials = { email: 'cule@example.com', password: 'Visca1899!' };

  it('FR-15: registers an account and never returns the password hash', async () => {
    const res = await api(app)
      .post('/auth/register')
      .send({ ...credentials, displayName: 'CuleHCM' })
      .expect(201);
    expect(res.body).toMatchObject({
      email: 'cule@example.com',
      displayName: 'CuleHCM',
      role: 'USER',
    });
    expect(JSON.stringify(res.body)).not.toContain('password');
  });

  it('FR-15: refuses a second account with the same email (409 EMAIL_TAKEN)', async () => {
    const res = await api(app)
      .post('/auth/register')
      .send({ ...credentials, displayName: 'Other' })
      .expect(409);
    expect(res.body.error.code).toBe('EMAIL_TAKEN');
  });

  it('C-01: signs in and returns a token pair and the user', async () => {
    const res = await api(app)
      .post('/auth/login')
      .send(credentials)
      .expect(200);
    expect(res.body).toMatchObject({
      accessToken: expect.any(String),
      accessTokenExpiresIn: 900,
      refreshToken: expect.any(String),
      user: { displayName: 'CuleHCM', role: 'USER' },
    });
  });

  it('C-01: gives the same answer for a wrong password and an unknown email', async () => {
    const wrong = await api(app)
      .post('/auth/login')
      .send({ ...credentials, password: 'wrong-password' })
      .expect(401);
    const unknown = await api(app)
      .post('/auth/login')
      .send({ email: 'nobody@example.com', password: 'whatever1' })
      .expect(401);
    expect(wrong.body.error).toEqual(unknown.body.error);
    expect(wrong.body.error.code).toBe('INVALID_CREDENTIALS');
  });

  it('rotates the refresh token, and a reused one is refused', async () => {
    const login = await api(app)
      .post('/auth/login')
      .send(credentials)
      .expect(200);
    const first = login.body.refreshToken;

    const rotated = await api(app)
      .post('/auth/refresh')
      .send({ refreshToken: first })
      .expect(200);
    expect(rotated.body.refreshToken).not.toBe(first);

    await api(app)
      .post('/auth/refresh')
      .send({ refreshToken: first })
      .expect(401);
    // Reuse detection revoked every session, including the rotated token
    await api(app)
      .post('/auth/refresh')
      .send({ refreshToken: rotated.body.refreshToken })
      .expect(401);
  });

  it('FR-15: signing out revokes the refresh token', async () => {
    const login = await api(app)
      .post('/auth/login')
      .send(credentials)
      .expect(200);
    await api(app, login.body.accessToken)
      .post('/auth/logout')
      .send({ refreshToken: login.body.refreshToken })
      .expect(204);
    await api(app)
      .post('/auth/refresh')
      .send({ refreshToken: login.body.refreshToken })
      .expect(401);
  });

  it('locks sign-in after 5 failures in 15 minutes (429 RATE_LIMITED)', async () => {
    const email = 'locked@example.com';
    for (let i = 0; i < 5; i++) {
      await api(app)
        .post('/auth/login')
        .send({ email, password: 'wrong-pass' })
        .expect(401);
    }
    const res = await api(app)
      .post('/auth/login')
      .send({ email, password: 'wrong-pass' })
      .expect(429);
    expect(res.body.error.code).toBe('RATE_LIMITED');
  });

  it('FR-16: reads and edits only the signed-in user profile', async () => {
    const user = await f.user();
    await api(app).get('/me').expect(401);

    const res = await api(app, user.token)
      .patch('/me')
      .send({ displayName: '  New Name  ', city: 'Hanoi' })
      .expect(200);
    expect(res.body).toMatchObject({
      id: user.id,
      displayName: 'New Name',
      city: 'Hanoi',
    });

    // A role in the body is not a profile field: rejected, nothing changes (NFR-06)
    await api(app, user.token).patch('/me').send({ role: 'ADMIN' }).expect(400);
  });

  it('FR-16: an empty city removes it', async () => {
    const user = await f.user();
    await api(app, user.token).patch('/me').send({ city: 'Hue' }).expect(200);
    const res = await api(app, user.token)
      .patch('/me')
      .send({ city: ' ' })
      .expect(200);
    expect(res.body).toMatchObject({
      city: null,
      displayName: user.displayName,
    });
  });

  describe('FR-16 / A-18: profile picture', () => {
    const jpeg = Buffer.from([0xff, 0xd8, 0xff, 0xe0, 1, 2, 3]);

    it('is uploaded, shown next to comments, replaced and removed', async () => {
      const user = await f.user();
      const { discussionId } = await f.match();
      await f.comment(discussionId, user.id, 'Hello');
      const authorPicture = async () =>
        (await api(app).get(`/discussions/${discussionId}/comments`)).body
          .items[0].author.avatarUrl;
      expect(await authorPicture()).toBeNull();

      const saved = await api(app, user.token)
        .put('/me/avatar')
        .attach('photo', jpeg, 'me.jpg')
        .expect(200);
      expect(saved.body).toMatchObject({
        id: user.id,
        avatarUrl: expect.stringContaining(`/users/${user.id}/avatar?v=`),
      });
      expect(JSON.stringify(saved.body)).not.toContain('password');
      expect(await authorPicture()).toBe(saved.body.avatarUrl);

      // A guest can load it; the type comes from the content, whatever the file is called
      const picture = await api(app)
        .get(saved.body.avatarUrl.replace('/api/v1', ''))
        .expect(200)
        .expect('Content-Type', 'image/jpeg')
        .expect('X-Content-Type-Options', 'nosniff');
      expect(picture.body).toEqual(jpeg);

      const png = Buffer.from([0x89, 0x50, 0x4e, 0x47, 5]);
      await api(app, user.token)
        .put('/me/avatar')
        .attach('photo', png, 'me.jpg')
        .expect(200);
      await api(app)
        .get(`/users/${user.id}/avatar`)
        .expect(200)
        .expect('Content-Type', 'image/png');

      await api(app, user.token).delete('/me/avatar').expect(204);
      await api(app, user.token).delete('/me/avatar').expect(204);
      await api(app).get(`/users/${user.id}/avatar`).expect(404);
      expect(await authorPicture()).toBeNull();
    });

    it('is refused when it is missing, not a picture, too large, or sent by a guest', async () => {
      const user = await f.user();
      const put = () => api(app, user.token).put('/me/avatar');
      await put().expect(400);
      const html = await put()
        .attach('photo', Buffer.from('<script>'), 'me.jpg')
        .expect(400);
      expect(html.body.error.details).toEqual([
        { field: 'photo', issue: 'UNSUPPORTED_TYPE' },
      ]);
      const large = Buffer.concat([jpeg, Buffer.alloc(512 * 1024)]);
      await put().attach('photo', large, 'me.jpg').expect(413);
      await api(app).put('/me/avatar').expect(401);
      const me = await api(app, user.token).get('/me').expect(200);
      expect(me.body.avatarUrl).toBeNull();
    });

    it('cannot be set to a link on another server', async () => {
      const user = await f.user();
      await api(app, user.token)
        .patch('/me')
        .send({ avatarUrl: 'https://example.com/track.png' })
        .expect(400);
    });
  });

  it('Section 5.2.2: an invalid token gets 401 in the single error format', async () => {
    const res = await api(app, 'not-a-jwt').get('/me').expect(401);
    expect(res.body).toEqual({
      error: { code: 'UNAUTHENTICATED', message: expect.any(String) },
      requestId: expect.any(String),
    });
  });
});
