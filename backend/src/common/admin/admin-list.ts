import { ApiPropertyOptional } from '@nestjs/swagger';
import { PublishStatus } from '@prisma/client';
import { IsEnum, IsOptional } from 'class-validator';
import { AppException } from '../errors/app.exception.js';
import { decodeCursor, PaginationQueryDto } from '../pagination/pagination.js';

/**
 * Admin lists: GET /admin/<resource>?status=DRAFT&limit=20&cursor=...
 * Unlike the public lists they include drafts and withdrawn items, so the admin app can find
 * and edit them. Not part of the original endpoint catalog (logged in the change log).
 */
export class AdminListQueryDto extends PaginationQueryDto {
  @ApiPropertyOptional({
    enum: PublishStatus,
    description: 'Omit to list every status',
  })
  @IsOptional()
  @IsEnum(PublishStatus)
  status?: PublishStatus;
}

const invalidCursor = () =>
  AppException.badRequest('Invalid cursor.', [
    { field: 'cursor', issue: 'INVALID' },
  ]);

/**
 * Most admin lists are "newest first": ORDER BY created_at DESC, id DESC.
 * Returns the condition for "rows after the cursor", or {} for the first page.
 * Its shape fits the where input of every model with createdAt and id.
 */
export function afterCreatedAt(cursor: string | undefined) {
  if (!cursor) return {};
  const c = decodeCursor<{ c: string; id: string }>(cursor);
  const createdAt = new Date(String(c.c));
  if (typeof c.id !== 'string' || Number.isNaN(createdAt.getTime())) {
    throw invalidCursor();
  }
  return {
    OR: [{ createdAt: { lt: createdAt } }, { createdAt, id: { lt: c.id } }],
  };
}

/** Cursor value for afterCreatedAt. */
export const createdAtCursor = (last: { createdAt: Date; id: string }) => ({
  c: last.createdAt.toISOString(),
  id: last.id,
});

/** The same, for tables ordered by another column (stories by publishDate, highlights by publishedAt). */
export function decodeAdminCursor<T extends Record<string, unknown>>(
  cursor: string,
  isValid: (c: T) => boolean,
): T {
  const c = decodeCursor<T>(cursor);
  if (!isValid(c)) throw invalidCursor();
  return c;
}
