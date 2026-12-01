import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { IsIn, IsOptional, IsUUID } from 'class-validator';
import { PaginationQueryDto } from '../../common/pagination/pagination.js';

/** The three tabs of the fixtures screen (FR-04). */
export const MATCH_LIST_STATUSES = ['upcoming', 'live', 'completed'] as const;
export type MatchListStatus = (typeof MATCH_LIST_STATUSES)[number];

/** GET /matches?status=completed&competitionId=...&limit=20&cursor=...  (contract C-02) */
export class MatchListQueryDto extends PaginationQueryDto {
  @ApiProperty({ enum: MATCH_LIST_STATUSES })
  @IsIn(MATCH_LIST_STATUSES)
  status: MatchListStatus;

  @ApiPropertyOptional({ format: 'uuid' })
  @IsOptional()
  @IsUUID()
  competitionId?: string;
}
