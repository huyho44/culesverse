import {
  MatchStatus,
  PublishStatus,
  UgcStatus,
  UserRole,
} from '@prisma/client';
import { api, createTestApp, resetDatabase, TestApp } from './support/app.js';
import { Factory, hoursFromNow } from './support/factory.js';

/** FR-10 to FR-14: venues, details, watch parties, attendance (C-05), reviews (C-06). */
describe('Venue (e2e)', () => {
  let app: TestApp;
  let f: Factory;
  let adminId: string;
  let matchId: string;
  let screening: { id: string }; // venue that screens the match
  let other: { id: string };
  let party: { id: string };

  beforeAll(async () => {
    app = await createTestApp();
    await resetDatabase(app);
    f = new Factory(app);
    adminId = (await f.user(UserRole.ADMIN)).id;
    matchId = (
      await f.match({
        status: MatchStatus.SCHEDULED,
        kickoffAt: hoursFromNow(30),
      })
    ).id;

    other = await f.venue(adminId); // "Venue 00x" names: other sorts first by name
    screening = await f.venue(adminId);
    await f.venue(adminId, 'Hanoi');
    await f.venue(adminId, 'Ho Chi Minh City', PublishStatus.DRAFT);
    party = await f.watchParty(adminId, screening.id, matchId);
  });
  afterAll(() => app.close());

  describe('FR-10 / FR-11 venues', () => {
    it('AC: a city shows only its published venues', async () => {
      const res = await api(app)
        .get('/venues?city=ho chi minh city')
        .expect(200);
      expect(res.body.items.map((v: { id: string }) => v.id).sort()).toEqual(
        [other.id, screening.id].sort(),
      );
    });

    it('AC / C-04: selecting a match lists the venues screening it first', async () => {
      const res = await api(app)
        .get(`/venues?city=Ho Chi Minh City&matchId=${matchId}`)
        .expect(200);
      expect(res.body.items[0]).toMatchObject({
        id: screening.id,
        screensSelectedMatch: true,
        nextScreening: { watchPartyId: party.id, matchId },
      });
      expect(res.body.items[1]).toMatchObject({
        id: other.id,
        screensSelectedMatch: false,
        nextScreening: null,
      });
    });

    it('A-14: the venue and watch party lists include the venue photo (null when there is none)', async () => {
      const imageUrl = 'https://example.com/venue.jpg';
      await f.db.venue.update({
        where: { id: screening.id },
        data: { imageUrl },
      });
      const venues = await api(app)
        .get('/venues?city=Ho Chi Minh City')
        .expect(200);
      const photoOf = (id: string) =>
        venues.body.items.find((v: { id: string }) => v.id === id).imageUrl;
      expect(photoOf(screening.id)).toBe(imageUrl);
      expect(photoOf(other.id)).toBeNull();
      const parties = await api(app).get('/watch-parties').expect(200);
      expect(parties.body.items[0].venue.imageUrl).toBe(imageUrl);
    });

    it('C-04: the city is required; the device location is never needed', async () => {
      const res = await api(app).get('/venues').expect(400);
      expect(
        res.body.error.details.map((d: { field: string }) => d.field),
      ).toContain('city');
    });

    it('FR-11 AC: details include the address, coordinates for directions and screenings', async () => {
      const res = await api(app).get(`/venues/${screening.id}`).expect(200);
      expect(res.body).toMatchObject({
        address: expect.any(String),
        latitude: 10.77,
        longitude: 106.7,
      });
      expect(res.body.screenings).toHaveLength(1);
    });
  });

  describe('FR-12 / FR-13 watch parties and attendance (C-05)', () => {
    it('FR-12 AC: lists only upcoming published parties; withdrawn and started ones are hidden', async () => {
      await f.watchParty(adminId, other.id, matchId, {
        status: PublishStatus.WITHDRAWN,
      });
      await f.watchParty(adminId, other.id, matchId, {
        startsAt: hoursFromNow(-1),
      });
      const res = await api(app).get('/watch-parties').expect(200);
      expect(res.body.items.map((p: { id: string }) => p.id)).toEqual([
        party.id,
      ]);
    });

    it('FR-13 AC: a guest sees the count but must sign in to register', async () => {
      const res = await api(app).get(`/watch-parties/${party.id}`).expect(200);
      expect(res.body).toMatchObject({ attendeeCount: 0, attending: null });
      await api(app).put(`/watch-parties/${party.id}/attendance`).expect(401);
    });

    it('FR-13 AC: registering twice counts once; cancelling decreases the count by one', async () => {
      const [a, b] = [await f.user(), await f.user()];
      await api(app, a.token)
        .put(`/watch-parties/${party.id}/attendance`)
        .expect(200);
      const again = await api(app, a.token)
        .put(`/watch-parties/${party.id}/attendance`)
        .expect(200);
      expect(again.body).toEqual({
        watchPartyId: party.id,
        attending: true,
        attendeeCount: 1,
      });

      await api(app, b.token)
        .put(`/watch-parties/${party.id}/attendance`)
        .expect(200);
      const cancel = await api(app, a.token)
        .delete(`/watch-parties/${party.id}/attendance`)
        .expect(200);
      expect(cancel.body).toEqual({
        watchPartyId: party.id,
        attending: false,
        attendeeCount: 1,
      });
      await api(app, a.token)
        .delete(`/watch-parties/${party.id}/attendance`)
        .expect(200); // idempotent
    });

    it('FR-13 AC: only the total is public, never the list of attendees', async () => {
      const res = await api(app).get(`/watch-parties/${party.id}`).expect(200);
      expect(JSON.stringify(res.body)).not.toMatch(
        /attendances|email|displayName/,
      );
    });

    it('C-05: a party that has started no longer accepts changes (409 PARTY_STARTED)', async () => {
      const started = await f.watchParty(adminId, screening.id, matchId, {
        startsAt: hoursFromNow(-0.5),
      });
      const user = await f.user();
      const res = await api(app, user.token)
        .put(`/watch-parties/${started.id}/attendance`)
        .expect(409);
      expect(res.body.error.code).toBe('PARTY_STARTED');
    });
  });

  describe('FR-14 reviews (C-06)', () => {
    let author: Awaited<ReturnType<Factory['user']>>;
    let reviewId: string;

    it('AC: a valid review appears in the list and updates the average rating', async () => {
      author = await f.user();
      const res = await api(app, author.token)
        .post(`/venues/${other.id}/reviews`)
        .send({ rating: 4, content: 'Great screen' })
        .expect(201);
      expect(res.headers.location).toBe(`/api/v1/reviews/${res.body.id}`);
      expect(res.body.venue).toEqual({ avgRating: 4, reviewCount: 1 });
      reviewId = res.body.id;
      const list = await api(app)
        .get(`/venues/${other.id}/reviews`)
        .expect(200);
      expect(list.body.items[0]).toMatchObject({
        rating: 4,
        author: { id: author.id },
      });
    });

    it('AC: a second submission is refused and the existing review is edited instead', async () => {
      const again = await api(app, author.token)
        .post(`/venues/${other.id}/reviews`)
        .send({ rating: 1 })
        .expect(409);
      expect(again.body.error.code).toBe('ALREADY_REVIEWED');
      const edit = await api(app, author.token)
        .patch(`/reviews/${reviewId}`)
        .send({ rating: 2 })
        .expect(200);
      expect(edit.body.venue).toEqual({ avgRating: 2, reviewCount: 1 });
    });

    it('a missing rating or whitespace-only text creates no review', async () => {
      const user = await f.user();
      await api(app, user.token)
        .post(`/venues/${other.id}/reviews`)
        .send({ content: 'no rating' })
        .expect(400);
      await api(app, user.token)
        .post(`/venues/${other.id}/reviews`)
        .send({ rating: 5, content: '   ' })
        .expect(400);
      expect(await f.db.venueReview.count({ where: { userId: user.id } })).toBe(
        0,
      );
    });

    it('NFR-06: another member cannot edit the review; nothing changes', async () => {
      const intruder = await f.user();
      await api(app, intruder.token)
        .patch(`/reviews/${reviewId}`)
        .send({ rating: 5 })
        .expect(403);
      expect(
        (await f.db.venueReview.findUniqueOrThrow({ where: { id: reviewId } }))
          .rating,
      ).toBe(2);
    });

    it('AC: hidden reviews are excluded from the list and from the average', async () => {
      const hidden = await f.user();
      await f.db.venueReview.create({
        data: {
          venueId: other.id,
          userId: hidden.id,
          rating: 5,
          status: UgcStatus.HIDDEN,
        },
      });
      const list = await api(app)
        .get(`/venues/${other.id}/reviews`)
        .expect(200);
      expect(list.body.items).toHaveLength(1);
      // a new visible review triggers the recalculation, which ignores the hidden one
      const third = await f.user();
      const res = await api(app, third.token)
        .post(`/venues/${other.id}/reviews`)
        .send({ rating: 4 })
        .expect(201);
      expect(res.body.venue).toEqual({ avgRating: 3, reviewCount: 2 });
      // A-14: the stars breakdown follows the same rule (the hidden 5 is not counted)
      const detail = await api(app).get(`/venues/${other.id}`).expect(200);
      expect(detail.body.ratingCounts).toEqual([
        { rating: 5, count: 0 },
        { rating: 4, count: 1 },
        { rating: 3, count: 0 },
        { rating: 2, count: 1 },
        { rating: 1, count: 0 },
      ]);
    });

    it('AC: a venue with no visible reviews shows an empty list', async () => {
      const res = await api(app)
        .get(`/venues/${screening.id}/reviews`)
        .expect(200);
      expect(res.body).toEqual({ items: [], nextCursor: null });
    });
  });
});
