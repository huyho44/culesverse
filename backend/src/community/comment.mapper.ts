import { UgcStatus } from '@prisma/client';
import type { Author } from '../common/author.js';

/** Pure helpers for comments, unit tested in comment.mapper.spec.ts. */

export interface CommentRow {
  id: string;
  discussionId: string;
  parentId: string | null;
  content: string;
  status: UgcStatus;
  createdAt: Date;
  updatedAt: Date;
  user: Author;
}

/**
 * The comment shape of contract C-07.
 * - editedAt: set only when the text was changed after posting (comments are created with
 *   createdAt = updatedAt, so any later update means an edit).
 * - A comment that is no longer visible keeps its place in a thread (so its replies still make
 *   sense) but loses its text and author: FR-19 "deleting a comment removes its text from public view".
 */
export function toCommentDto(c: CommentRow) {
  if (c.status !== UgcStatus.VISIBLE) {
    return {
      id: c.id,
      discussionId: c.discussionId,
      parentId: c.parentId,
      status: c.status, // DELETED (by its author) or HIDDEN (by a moderator)
      author: null,
      content: null,
      createdAt: c.createdAt,
      editedAt: null,
    };
  }
  return {
    id: c.id,
    discussionId: c.discussionId,
    parentId: c.parentId,
    status: c.status,
    author: c.user,
    content: c.content,
    createdAt: c.createdAt,
    editedAt:
      c.updatedAt.getTime() > c.createdAt.getTime() ? c.updatedAt : null,
  };
}

/** A top-level comment with its replies, as GET /discussions/:id/comments returns it. */
export function toThreadDto(top: CommentRow & { replies: CommentRow[] }) {
  return {
    ...toCommentDto(top),
    // Only visible replies are shown; a hidden or deleted reply has nothing under it.
    replies: top.replies
      .filter((r) => r.status === UgcStatus.VISIBLE)
      .map(toCommentDto),
  };
}
