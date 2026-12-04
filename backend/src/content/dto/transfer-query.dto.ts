import { ApiPropertyOptional } from '@nestjs/swagger';
import { TransferDirection } from '@prisma/client';
import { IsEnum, IsOptional } from 'class-validator';
import { PaginationQueryDto } from '../../common/pagination/pagination.js';

/** GET /club/transfers?direction=IN&limit=20&cursor=...  (no direction = both) */
export class TransferQueryDto extends PaginationQueryDto {
  @ApiPropertyOptional({ enum: TransferDirection })
  @IsOptional()
  @IsEnum(TransferDirection)
  direction?: TransferDirection;
}
