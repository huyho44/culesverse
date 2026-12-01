import { AppException } from '../errors/app.exception.js';
import { encodeCursor } from '../pagination/pagination.js';
import {
  afterCreatedAt,
  createdAtCursor,
  decodeAdminCursor,
} from './admin-list.js';

describe('afterCreatedAt (admin lists, newest first)', () => {
  it('adds no condition on the first page', () => {
    expect(afterCreatedAt(undefined)).toEqual({});
  });

  it('round-trips with createdAtCursor: older rows, or same time with a smaller id', () => {
    const last = { createdAt: new Date('2026-12-01T08:00:00Z'), id: 'b' };
    expect(afterCreatedAt(encodeCursor(createdAtCursor(last)))).toEqual({
      OR: [
        { createdAt: { lt: last.createdAt } },
        { createdAt: last.createdAt, id: { lt: 'b' } },
      ],
    });
  });

  it('rejects a cursor that is not ours', () => {
    expect(() => afterCreatedAt('abc')).toThrow(AppException);
    expect(() =>
      afterCreatedAt(encodeCursor({ c: 'not a date', id: 'x' })),
    ).toThrow(AppException);
  });
});

describe('decodeAdminCursor', () => {
  it('returns the cursor when the check passes and throws otherwise', () => {
    const cursor = encodeCursor({ d: '2026-12-01', id: 'x' });
    expect(decodeAdminCursor(cursor, () => true)).toEqual({
      d: '2026-12-01',
      id: 'x',
    });
    expect(() => decodeAdminCursor(cursor, () => false)).toThrow(AppException);
  });
});
