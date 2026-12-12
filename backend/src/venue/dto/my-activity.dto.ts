import { ApiPropertyOptional } from '@nestjs/swagger';
import { IsIn, IsOptional } from 'class-validator';
import { PaginationQueryDto } from '../../common/pagination/pagination.js';

export const PARTY_PERIODS = ['UPCOMING', 'PAST'] as const;
export type PartyPeriod = (typeof PARTY_PERIODS)[number];

/** GET /me/watch-parties?period=UPCOMING|PAST  (UPCOMING when omitted) */
export class MyWatchPartiesQueryDto extends PaginationQueryDto {
  @ApiPropertyOptional({ enum: PARTY_PERIODS, default: 'UPCOMING' })
  @IsOptional()
  @IsIn(PARTY_PERIODS)
  period: PartyPeriod = 'UPCOMING';
}
