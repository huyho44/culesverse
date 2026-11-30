import { ApiPropertyOptional } from '@nestjs/swagger';
import { Type } from 'class-transformer';
import { IsInt, IsOptional, IsString, Max, Min } from 'class-validator';
import { AppException } from '../errors/app.exception.js';

/** ?limit=20&cursor=<opaque>  (default 20, max 50) – Section 5.2 "Conventions" */
export class PaginationQueryDto {
  @ApiPropertyOptional({ default: 20, minimum: 1, maximum: 50 })
  @IsOptional()
  @Type(() => Number)
  @IsInt()
  @Min(1)
  @Max(50)
  limit: number = 20;

  @ApiPropertyOptional({
    description: "Opaque value from the previous page's nextCursor",
  })
  @IsOptional()
  @IsString()
  cursor?: string;
}

export interface Page<T> {
  items: T[];
  nextCursor: string | null;
}

/** The app treats a cursor as an opaque string; inside it is base64url(JSON). */
export function encodeCursor(
  value: Record<string, string | number | null>,
): string {
  return Buffer.from(JSON.stringify(value), 'utf8').toString('base64url');
}

export function decodeCursor<T extends Record<string, unknown>>(
  cursor: string,
): T {
  try {
    const parsed = JSON.parse(
      Buffer.from(cursor, 'base64url').toString('utf8'),
    );
    if (parsed === null || typeof parsed !== 'object')
      throw new Error('not an object');
    return parsed as T;
  } catch {
    throw AppException.badRequest('Invalid cursor.', [
      { field: 'cursor', issue: 'INVALID' },
    ]);
  }
}

/**
 * Query limit + 1 rows, then call toPage: the extra row only tells us whether another page exists.
 *   const rows = await prisma.newsItem.findMany({ take: q.limit + 1, ... });
 *   return toPage(rows, q.limit, (last) => ({ id: last.id }));
 */
export function toPage<T>(
  rows: T[],
  limit: number,
  cursorOf: (last: T) => Record<string, string | number | null>,
): Page<T> {
  const hasMore = rows.length > limit;
  const items = hasMore ? rows.slice(0, limit) : rows;
  return {
    items,
    nextCursor: hasMore
      ? encodeCursor(cursorOf(items[items.length - 1]))
      : null,
  };
}
