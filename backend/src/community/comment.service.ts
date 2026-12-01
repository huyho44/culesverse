import { Injectable } from '@nestjs/common';
import { Prisma, UgcStatus } from '@prisma/client';
import { AppException } from '../common/errors/app.exception.js';
import { ErrorCode } from '../common/errors/error-codes.js';
import { isUniqueViolation } from '../common/errors/prisma-errors.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { toCommentDto } from './comment.mapper.js';
import { COMMENT_SELECT } from './discussion.service.js';
import { CreateCommentDto, UpdateCommentDto } from './dto/comment.dto.js';

const discussionClosed = () =>
  AppException.conflict(
    ErrorCode.DISCUSSION_CLOSED,
    'This discussion is closed to new comments.',
  );

/** FR-18, FR-19, FR-20: writing comments. Every rule here applies to match and topic discussions alike. */
@Injectable()
export class CommentService {
  constructor(private readonly prisma: PrismaService) {}

  /**
   * Contract C-07. Returns created = false when this clientRequestId was already used by the
   * caller: the controller then answers 200 with the comment created the first time (safe retry).
   */
  async create(discussionId: string, userId: string, dto: CreateCommentDto) {
    // 1. A retry is checked first, so it still succeeds if the discussion closed in between.
    const earlier = await this.findByRequestId(userId, dto.clientRequestId);
    if (earlier) return this.retried(earlier, discussionId);

    // 2. Business rules
    const discussion = await this.prisma.discussion.findUnique({
      where: { id: discussionId },
      select: { isOpen: true },
    });
    if (!discussion) throw AppException.notFound('Discussion');
    if (!discussion.isOpen) throw discussionClosed();

    if (dto.parentId) {
      // Replies are one level deep: the parent must be a visible top-level comment here.
      const parent = await this.prisma.comment.findFirst({
        where: {
          id: dto.parentId,
          discussionId,
          parentId: null,
          status: UgcStatus.VISIBLE,
        },
        select: { id: true },
      });
      if (!parent) {
        throw AppException.badRequest(
          'You can only reply to a visible top-level comment.',
          [{ field: 'parentId', issue: 'INVALID_PARENT' }],
        );
      }
    }

    // 3. Create. createdAt = updatedAt, so editedAt stays null until a real edit.
    const now = new Date();
    try {
      const comment = await this.prisma.comment.create({
        data: {
          discussionId,
          userId,
          parentId: dto.parentId ?? null,
          content: dto.content,
          clientRequestId: dto.clientRequestId,
          createdAt: now,
          updatedAt: now,
        },
        select: COMMENT_SELECT,
      });
      return { created: true, comment: toCommentDto(comment) };
    } catch (err) {
      // Two copies of the same request arrived together: UNIQUE (user_id, client_request_id)
      // let only one insert through. The other one returns that comment.
      if (!isUniqueViolation(err)) throw err;
      const winner = await this.findByRequestId(userId, dto.clientRequestId);
      if (!winner) throw err;
      return this.retried(winner, discussionId);
    }
  }

  /** FR-19: the author edits the text of their own visible comment. */
  async update(commentId: string, userId: string, dto: UpdateCommentDto) {
    const comment = await this.findOwnVisible(commentId, userId);
    if (!comment.discussion.isOpen) throw discussionClosed();

    const updated = await this.prisma.comment.update({
      where: { id: commentId },
      data: { content: dto.content }, // @updatedAt moves forward, which sets editedAt
      select: COMMENT_SELECT,
    });
    return toCommentDto(updated);
  }

  /**
   * FR-19: the author deletes their own comment. The row is kept with status DELETED
   * (moderation history stays intact); the text disappears from public view.
   * Idempotent: deleting an already deleted comment changes nothing.
   */
  async remove(commentId: string, userId: string): Promise<void> {
    const comment = await this.prisma.comment.findUnique({
      where: { id: commentId },
      select: { userId: true, status: true },
    });
    // A comment hidden by a moderator is not visible, so it cannot be found either.
    if (!comment || comment.status === UgcStatus.HIDDEN) {
      throw AppException.notFound('Comment');
    }
    if (comment.userId !== userId) {
      throw AppException.forbidden('You can only delete your own comment.');
    }
    if (comment.status === UgcStatus.DELETED) return;

    await this.prisma.comment.update({
      where: { id: commentId },
      data: { status: UgcStatus.DELETED },
    });
  }

  // ----- Used by the Moderation module (report Table 4.5.1: "It asks the Community and
  // ----- Venue modules to hide content"), so Moderation never writes this table itself.

  /** FR-23: only a comment that is visible to users can be reported. */
  async isReportable(commentId: string): Promise<boolean> {
    const count = await this.prisma.comment.count({
      where: { id: commentId, status: UgcStatus.VISIBLE },
    });
    return count > 0;
  }

  /** FR-24 / C-09: hides a comment inside the moderator's transaction. */
  async hide(tx: Prisma.TransactionClient, commentId: string) {
    const comment = await tx.comment.update({
      where: { id: commentId },
      data: { status: UgcStatus.HIDDEN },
      select: { status: true },
    });
    return comment.status;
  }

  private findByRequestId(userId: string, clientRequestId: string) {
    return this.prisma.comment.findUnique({
      where: { userId_clientRequestId: { userId, clientRequestId } },
      select: COMMENT_SELECT,
    });
  }

  /** The earlier comment is returned only if the retry targets the same discussion. */
  private retried(
    earlier: Parameters<typeof toCommentDto>[0],
    discussionId: string,
  ) {
    if (earlier.discussionId !== discussionId) {
      throw AppException.conflict(
        ErrorCode.CONFLICT,
        'This clientRequestId was already used for a comment in another discussion.',
      );
    }
    return { created: false, comment: toCommentDto(earlier) };
  }

  /** 404 if missing or not visible, 403 if it belongs to someone else (NFR-06). */
  private async findOwnVisible(commentId: string, userId: string) {
    const comment = await this.prisma.comment.findFirst({
      where: { id: commentId, status: UgcStatus.VISIBLE },
      select: { userId: true, discussion: { select: { isOpen: true } } },
    });
    if (!comment) throw AppException.notFound('Comment');
    if (comment.userId !== userId) {
      throw AppException.forbidden('You can only edit your own comment.');
    }
    return comment;
  }
}
