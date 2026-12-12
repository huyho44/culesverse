import { randomUUID } from 'node:crypto';
import {
  DiscussionType,
  MatchStatus,
  PollKind,
  PollStatus,
  UgcStatus,
  UserRole,
} from '@prisma/client';
import { api, createTestApp, resetDatabase, TestApp } from './support/app.js';
import { Factory, hoursFromNow } from './support/factory.js';
import { AutoPollService } from '../src/community/auto-poll.service.js';

/** FR-17 to FR-21: match and topic discussions, comments (C-07), replies, polls. */
describe('Community (e2e)', () => {
  let app: TestApp;
  let f: Factory;
  let discussionId: string;
  let author: Awaited<ReturnType<Factory['user']>>;

  beforeAll(async () => {
    app = await createTestApp();
    await resetDatabase(app);
    f = new Factory(app);
    author = await f.user(UserRole.USER, 'CuleHCM');
    discussionId = (await f.match()).discussionId;
  });
  afterAll(() => app.close());

  const post = (token: string, body: object, id = discussionId) =>
    api(app, token).post(`/discussions/${id}/comments`).send(body);

  describe('FR-17 / FR-18 match comments', () => {
    it('FR-17 AC: shows visible comments with author name and time; hidden ones are not shown', async () => {
      await f.comment(discussionId, author.id, 'Visible comment');
      await f.comment(
        discussionId,
        author.id,
        'Hidden comment',
        UgcStatus.HIDDEN,
      );
      const res = await api(app)
        .get(`/discussions/${discussionId}/comments`)
        .expect(200);
      expect(res.body.items).toEqual([
        expect.objectContaining({
          content: 'Visible comment',
          author: { id: author.id, displayName: 'CuleHCM', avatarUrl: null },
          createdAt: expect.any(String),
        }),
      ]);
    });

    it('FR-18 AC: a retried submission creates at most one comment (C-07 clientRequestId)', async () => {
      const body = {
        clientRequestId: randomUUID(),
        content: 'What a second half!',
      };
      const first = await post(author.token, body).expect(201);
      const retry = await post(author.token, body).expect(200);
      expect(retry.body.id).toBe(first.body.id);
      expect(
        await f.db.comment.count({
          where: { clientRequestId: body.clientRequestId },
        }),
      ).toBe(1);
    });

    it('FR-18 AC: whitespace-only text creates no comment', async () => {
      const res = await post(author.token, {
        clientRequestId: randomUUID(),
        content: '   ',
      }).expect(400);
      expect(res.body.error.details).toEqual([
        { field: 'content', issue: 'IS_NOT_EMPTY' },
      ]);
    });

    it('a closed discussion accepts no comments (409 DISCUSSION_CLOSED)', async () => {
      const closed = await f.db.discussion.create({
        data: { type: DiscussionType.TOPIC, title: 'Closed', isOpen: false },
      });
      const res = await post(
        author.token,
        { clientRequestId: randomUUID(), content: 'Late' },
        closed.id,
      ).expect(409);
      expect(res.body.error.code).toBe('DISCUSSION_CLOSED');
    });
  });

  describe('FR-19 replies, editing and deleting', () => {
    let topId: string;

    it('AC: a reply appears under its parent', async () => {
      topId = (
        await post(author.token, {
          clientRequestId: randomUUID(),
          content: 'Parent',
        }).expect(201)
      ).body.id;
      const other = await f.user();
      await post(other.token, {
        clientRequestId: randomUUID(),
        content: 'Reply',
        parentId: topId,
      }).expect(201);
      const res = await api(app)
        .get(`/discussions/${discussionId}/comments`)
        .expect(200);
      const parent = res.body.items.find((c: { id: string }) => c.id === topId);
      expect(parent.replies.map((r: { content: string }) => r.content)).toEqual(
        ['Reply'],
      );
    });

    it("AC: editing or deleting another member's comment is denied", async () => {
      const intruder = await f.user();
      await api(app, intruder.token)
        .patch(`/comments/${topId}`)
        .send({ content: 'hacked' })
        .expect(403);
      await api(app, intruder.token).delete(`/comments/${topId}`).expect(403);
    });

    it('AC: an edit updates the comment; deleting removes its text from public view', async () => {
      const edited = await api(app, author.token)
        .patch(`/comments/${topId}`)
        .send({ content: 'Edited' })
        .expect(200);
      expect(edited.body).toMatchObject({
        content: 'Edited',
        editedAt: expect.any(String),
      });

      await api(app, author.token).delete(`/comments/${topId}`).expect(204);
      const res = await api(app)
        .get(`/discussions/${discussionId}/comments`)
        .expect(200);
      const parent = res.body.items.find((c: { id: string }) => c.id === topId);
      expect(parent).toMatchObject({
        status: 'DELETED',
        content: null,
        author: null,
      }); // kept for its reply
    });
  });

  it('FR-20 AC: topic discussions are listed and follow the same rules', async () => {
    const topic = await f.db.discussion.create({
      data: { type: DiscussionType.TOPIC, title: 'Next captain?' },
    });
    const list = await api(app).get('/discussions?type=TOPIC').expect(200);
    expect(list.body.items.map((d: { title: string }) => d.title)).toContain(
      'Next captain?',
    );
    await post(
      author.token,
      { clientRequestId: randomUUID(), content: '  ' },
      topic.id,
    ).expect(400);
    await post(
      author.token,
      { clientRequestId: randomUUID(), content: 'Pedri' },
      topic.id,
    ).expect(201);
  });

  it('A-13: topics are ordered by latest activity and show the newest comment', async () => {
    const quiet = await f.db.discussion.create({
      data: {
        type: DiscussionType.TOPIC,
        title: 'Quiet topic',
        createdAt: hoursFromNow(-1),
      },
    });
    const busy = await f.db.discussion.create({
      data: {
        type: DiscussionType.TOPIC,
        title: 'Busy topic',
        createdAt: hoursFromNow(-48),
      },
    });
    await post(
      author.token,
      {
        clientRequestId: randomUUID(),
        content: 'Fresh   comment\non an old topic',
      },
      busy.id,
    ).expect(201);

    // The topic of the FR-20 test above was also commented on earlier: compare positions.
    const list = await api(app)
      .get('/discussions?type=TOPIC&limit=50')
      .expect(200);
    const ids = list.body.items.map((d: { id: string }) => d.id);
    expect(ids[0]).toBe(busy.id); // newest comment of all
    expect(ids.indexOf(quiet.id)).toBeGreaterThan(0);
    expect(list.body.items[0].latestComment).toMatchObject({
      authorName: 'CuleHCM',
      excerpt: 'Fresh comment on an old topic',
    });
    expect(
      list.body.items.find((d: { id: string }) => d.id === quiet.id),
    ).toMatchObject({ latestComment: null, lastCommentAt: null, match: null });

    // Page by page with the cursor: same order, no repeats.
    const page1 = await api(app)
      .get('/discussions?type=TOPIC&limit=1')
      .expect(200);
    const page2 = await api(app)
      .get(`/discussions?type=TOPIC&limit=1&cursor=${page1.body.nextCursor}`)
      .expect(200);
    expect([page1.body.items[0].id, page2.body.items[0].id]).toEqual(
      ids.slice(0, 2),
    );
    await api(app).get('/discussions?type=TOPIC&cursor=nonsense').expect(400);
  });

  it('A-13: match threads list live, then the next week soonest first, then past matches, with the match card', async () => {
    const live = await f.match({
      status: MatchStatus.LIVE,
      kickoffAt: hoursFromNow(-1),
      homeScore: 1,
      awayScore: 0,
    });
    const soon = await f.match({ kickoffAt: hoursFromNow(30) });
    const later = await f.match({ kickoffAt: hoursFromNow(24 * 5) });
    const tooFar = await f.match({ kickoffAt: hoursFromNow(24 * 20) });
    const past = await f.match({
      status: MatchStatus.FINISHED,
      kickoffAt: hoursFromNow(-72),
      homeScore: 2,
      awayScore: 2,
    });

    const res = await api(app)
      .get('/discussions?type=MATCH&limit=50')
      .expect(200);
    const ids = res.body.items.map((d: { id: string }) => d.id);
    const pos = (m: { discussionId: string }) => ids.indexOf(m.discussionId);
    expect(pos(live)).toBe(0);
    expect(pos(soon)).toBeLessThan(pos(later));
    expect(pos(later)).toBeLessThan(pos(past));
    expect(ids).not.toContain(tooFar.discussionId);

    expect(res.body.items[0].match).toMatchObject({
      id: live.id,
      status: 'LIVE',
      score: { home: 1, away: 0 },
      homeTeam: { name: live.home.name },
      competition: { name: live.competition.name },
      backgroundUrl: null,
    });
  });

  describe('FR-21 polls', () => {
    it('AC: one vote per user; results are shown after voting; a repeated vote changes nothing', async () => {
      const admin = await f.user(UserRole.ADMIN);
      const poll = await f.poll(admin.id, PollStatus.OPEN);
      const voter = await f.user();

      const before = await api(app, voter.token)
        .get('/polls?status=OPEN')
        .expect(200);
      expect(before.body.items[0]).toMatchObject({
        resultsVisible: false,
        totalVotes: null,
      });

      const vote = await api(app, voter.token)
        .post(`/polls/${poll.id}/votes`)
        .send({ optionId: poll.options[0].id })
        .expect(201);
      expect(vote.body).toMatchObject({
        myVote: poll.options[0].id,
        totalVotes: 1,
      });

      const again = await api(app, voter.token)
        .post(`/polls/${poll.id}/votes`)
        .send({ optionId: poll.options[1].id })
        .expect(409);
      expect(again.body.error.code).toBe('ALREADY_VOTED');
      expect(
        (
          await f.db.pollOption.findMany({
            orderBy: { sortOrder: 'asc' },
            where: { pollId: poll.id },
          })
        ).map((o) => o.voteCount),
      ).toEqual([1, 0]);
    });

    it('AC: a closed poll shows final results to everyone and accepts no votes', async () => {
      const admin = await f.user(UserRole.ADMIN);
      const poll = await f.poll(admin.id, PollStatus.CLOSED);
      const res = await api(app).get('/polls?status=CLOSED').expect(200);
      expect(
        res.body.items.find((p: { id: string }) => p.id === poll.id),
      ).toMatchObject({ resultsVisible: true, totalVotes: 0 });
      const voter = await f.user();
      const vote = await api(app, voter.token)
        .post(`/polls/${poll.id}/votes`)
        .send({ optionId: poll.options[0].id })
        .expect(409);
      expect(vote.body.error.code).toBe('POLL_CLOSED');
    });
  });

  describe('D-06 polls opened by the community job', () => {
    it('opens one prediction poll per match of the next week, however often it runs', async () => {
      const job = app.get(AutoPollService);
      const match = await f.match({ kickoffAt: hoursFromNow(24 * 3) });
      const far = await f.match({ kickoffAt: hoursFromNow(24 * 9) });

      const first = await job.run();
      expect(first.predictionsOpened).toBeGreaterThanOrEqual(1);
      expect((await job.run()).predictionsOpened).toBe(0);

      const polls = await f.db.poll.findMany({
        where: { matchId: { in: [match.id, far.id] } },
        include: { options: { orderBy: { sortOrder: 'asc' } } },
      });
      expect(polls).toHaveLength(1);
      expect(polls[0]).toMatchObject({
        kind: PollKind.MATCH_PREDICTION,
        status: PollStatus.OPEN,
        createdById: null,
        closesAt: match.kickoffAt,
        question: `${match.home.name} vs ${match.away.name}: who wins?`,
      });
      expect(polls[0].options.map((o) => o.label)).toEqual([
        `${match.home.name} win`,
        'Draw',
        `${match.away.name} win`,
      ]);

      // The public list says who made it and carries the match card.
      const list = await api(app)
        .get('/polls?status=OPEN&limit=50')
        .expect(200);
      expect(
        list.body.items.find((p: { id: string }) => p.id === polls[0].id),
      ).toMatchObject({
        kind: 'MATCH_PREDICTION',
        match: { id: match.id, homeTeam: { name: match.home.name } },
      });

      // A new kick-off time moves the closing time; a postponement closes the poll.
      const newKickoff = hoursFromNow(24 * 4);
      await f.db.match.update({
        where: { id: match.id },
        data: { kickoffAt: newKickoff },
      });
      await job.run();
      expect(
        (await f.db.poll.findUniqueOrThrow({ where: { id: polls[0].id } }))
          .closesAt,
      ).toEqual(newKickoff);
      await f.db.match.update({
        where: { id: match.id },
        data: { status: MatchStatus.POSTPONED },
      });
      await job.run();
      expect(
        (await f.db.poll.findUniqueOrThrow({ where: { id: polls[0].id } }))
          .status,
      ).toBe(PollStatus.CLOSED);
    });

    it('opens a player-of-the-match poll from our lineup once the match is finished', async () => {
      const job = app.get(AutoPollService);
      const match = await f.match({
        status: MatchStatus.FINISHED,
        kickoffAt: hoursFromNow(-3),
        homeScore: 2,
        awayScore: 0,
      });
      // Our club is FOOTBALL_TEAM_ID (529 by default): make the home team ours.
      await f.db.team.update({
        where: { id: match.home.id },
        data: { providerRef: '529' },
      });
      expect((await job.run()).motmOpened).toBe(0); // no lineup yet: try again later

      await f.db.lineup.create({
        data: {
          matchId: match.id,
          teamId: match.home.id,
          players: {
            create: [
              {
                playerName: 'Keeper',
                position: 'G',
                isStarter: true,
                shirtNumber: 1,
              },
              {
                playerName: 'Winger',
                position: 'F',
                isStarter: true,
                shirtNumber: 11,
              },
              {
                playerName: 'Sub',
                position: 'F',
                isStarter: false,
                shirtNumber: 19,
              },
            ],
          },
        },
      });
      await f.db.matchEvent.create({
        data: {
          matchId: match.id,
          teamId: match.home.id,
          minute: 77,
          type: 'GOAL',
          playerName: 'Sub',
        },
      });
      expect((await job.run()).motmOpened).toBe(1);
      expect((await job.run()).motmOpened).toBe(0);

      const poll = await f.db.poll.findFirstOrThrow({
        where: { matchId: match.id, kind: PollKind.MATCH_MOTM },
        include: { options: { orderBy: { sortOrder: 'asc' } } },
      });
      expect(poll.question).toBe(
        `Player of the match: ${match.home.name} 2–0 ${match.away.name}`,
      );
      expect(poll.options.map((o) => o.label)).toEqual([
        'Sub',
        'Winger',
        'Keeper',
      ]);
      expect(poll.closesAt).toEqual(
        new Date(match.kickoffAt.getTime() + 3 * 24 * 3600e3),
      );
    });

    it('A-13: only an administrator can run the job by hand', async () => {
      const admin = await f.user(UserRole.ADMIN);
      const res = await api(app, admin.token)
        .post('/admin/polls/auto')
        .expect(200);
      expect(res.body).toEqual({
        predictionsOpened: expect.any(Number),
        predictionsUpdated: expect.any(Number),
        motmOpened: expect.any(Number),
      });
    });
  });
});
