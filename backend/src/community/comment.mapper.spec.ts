import { UgcStatus } from '@prisma/client';
import { CommentRow, toCommentDto, toThreadDto } from './comment.mapper.js';

const posted = new Date('2026-11-29T22:14:03Z');
const row = (overrides: Partial<CommentRow> = {}): CommentRow => ({
  id: 'c1',
  discussionId: 'd1',
  parentId: null,
  content: 'What a second half tonight!',
  status: UgcStatus.VISIBLE,
  createdAt: posted,
  updatedAt: posted,
  user: { id: 'u1', displayName: 'CuleHCM', avatarUrl: null },
  ...overrides,
});

describe('toCommentDto (C-07)', () => {
  it('shows author, text and posting time of a visible comment (FR-17)', () => {
    expect(toCommentDto(row())).toEqual({
      id: 'c1',
      discussionId: 'd1',
      parentId: null,
      status: UgcStatus.VISIBLE,
      author: { id: 'u1', displayName: 'CuleHCM', avatarUrl: null },
      content: 'What a second half tonight!',
      createdAt: posted,
      editedAt: null,
    });
  });

  it('sets editedAt only after a later update (FR-19 edit)', () => {
    const edited = new Date('2026-11-29T23:00:00Z');
    expect(toCommentDto(row({ updatedAt: edited })).editedAt).toEqual(edited);
  });

  it('removes text and author of a deleted or hidden comment (FR-19 delete)', () => {
    for (const status of [UgcStatus.DELETED, UgcStatus.HIDDEN]) {
      const dto = toCommentDto(row({ status }));
      expect(dto.content).toBeNull();
      expect(dto.author).toBeNull();
      expect(dto.status).toBe(status);
    }
  });
});

describe('toThreadDto (replies nested, oldest first)', () => {
  it('keeps only visible replies', () => {
    const thread = toThreadDto({
      ...row(),
      replies: [
        row({ id: 'r1', parentId: 'c1' }),
        row({ id: 'r2', parentId: 'c1', status: UgcStatus.HIDDEN }),
        row({ id: 'r3', parentId: 'c1', status: UgcStatus.DELETED }),
      ],
    });
    expect(thread.replies.map((r) => r.id)).toEqual(['r1']);
  });

  it('keeps a deleted parent as a placeholder so its replies still make sense', () => {
    const thread = toThreadDto({
      ...row({ status: UgcStatus.DELETED }),
      replies: [row({ id: 'r1', parentId: 'c1' })],
    });
    expect(thread.content).toBeNull();
    expect(thread.replies).toHaveLength(1);
  });
});
