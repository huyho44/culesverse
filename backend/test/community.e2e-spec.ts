import { randomUUID } from 'node:crypto';
import {
  DiscussionType,
  PollStatus,
  UgcStatus,
  UserRole,
} from '@prisma/client';
import { api, createTestApp, resetDatabase, TestApp } from './support/app.js';
import { Factory } from './support/factory.js';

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
          author: { id: author.id, displayName: 'CuleHCM' },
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
});
