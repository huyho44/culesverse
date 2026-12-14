import { auditEntry } from './audit-rules.js';

const ID = '1b9d6bcd-bbfd-4b2d-9b5d-ab8dfbbd4bed';

describe('auditEntry (A-21)', () => {
  it('logs nothing for a read or for a route outside administration', () => {
    expect(
      auditEntry({ method: 'GET', path: 'admin/news', body: {}, response: {} }),
    ).toBeNull();
    expect(
      auditEntry({
        method: 'POST',
        path: 'polls/x/votes',
        body: {},
        response: {},
      }),
    ).toBeNull();
  });

  it('names a created item after its title and keeps its id', () => {
    expect(
      auditEntry({
        method: 'POST',
        path: 'admin/news',
        body: { title: 'x' },
        response: { id: ID, title: 'Pedri renews' },
      }),
    ).toEqual({
      area: 'ADMIN',
      action: 'CREATE',
      targetType: 'news',
      targetId: ID,
      summary: 'Pedri renews',
    });
  });

  it('a status, a role or the quiz switch becomes the action of a PATCH', () => {
    const patch = (body: object) =>
      auditEntry({
        method: 'PATCH',
        path: `admin/x/${ID}`,
        body,
        response: { id: ID },
      })?.action;
    expect(patch({ status: 'WITHDRAWN' })).toBe('WITHDRAWN');
    expect(patch({ role: 'MODERATOR', status: 'ACTIVE' })).toBe(
      'ROLE_MODERATOR',
    );
    expect(patch({ isActive: false })).toBe('DEACTIVATED');
    expect(patch({ title: 'New' })).toBe('UPDATE');
  });

  it('a data job keeps its counts as the summary', () => {
    expect(
      auditEntry({
        method: 'POST',
        path: 'admin/sync/standings',
        body: {},
        response: { competitions: 2, updated: 40 },
      }),
    ).toMatchObject({
      action: 'SYNC_STANDINGS',
      targetType: 'sync',
      targetId: null,
      summary: '{"competitions":2,"updated":40}',
    });
    expect(
      auditEntry({
        method: 'POST',
        path: `admin/sync/matches/${ID}`,
        body: {},
        response: {},
      }),
    ).toMatchObject({ action: 'SYNC_MATCH' });
    expect(
      auditEntry({
        method: 'POST',
        path: 'admin/polls/auto',
        body: {},
        response: {},
      }),
    ).toMatchObject({ action: 'AUTO_POLLS', targetType: 'polls' });
  });

  it('moderation decisions and avatar removals are in the MODERATION area', () => {
    expect(
      auditEntry({
        method: 'POST',
        path: `moderation/reports/${ID}/decision`,
        body: { action: 'HIDE' },
        response: { reportId: ID },
      }),
    ).toEqual({
      area: 'MODERATION',
      action: 'HIDE',
      targetType: 'reports',
      targetId: ID,
      summary: null,
    });
    expect(
      auditEntry({
        method: 'DELETE',
        path: `moderation/users/${ID}/avatar`,
        body: {},
        response: undefined,
      }),
    ).toMatchObject({ area: 'MODERATION', action: 'REMOVE_AVATAR' });
  });

  it('a long name is cut to the column size', () => {
    const entry = auditEntry({
      method: 'POST',
      path: 'admin/news',
      body: {},
      response: { title: 'a'.repeat(400) },
    });
    expect(entry?.summary).toHaveLength(300);
  });
});
