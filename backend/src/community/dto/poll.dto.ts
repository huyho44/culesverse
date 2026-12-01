import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { IsIn, IsOptional, IsUUID } from 'class-validator';
import { PaginationQueryDto } from '../../common/pagination/pagination.js';

/** Drafts are never public, so only these two can be asked for. */
export const POLL_LIST_STATUSES = ['OPEN', 'CLOSED'] as const;
export type PollListStatus = (typeof POLL_LIST_STATUSES)[number];

/** GET /polls?status=OPEN|CLOSED  (no status = both) */
export class PollListQueryDto extends PaginationQueryDto {
  @ApiPropertyOptional({ enum: POLL_LIST_STATUSES })
  @IsOptional()
  @IsIn(POLL_LIST_STATUSES)
  status?: PollListStatus;
}

/** POST /polls/:pollId/votes */
export class VoteDto {
  @ApiProperty({ format: 'uuid' })
  @IsUUID()
  optionId: string;
}
