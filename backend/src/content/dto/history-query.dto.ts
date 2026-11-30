import { ApiPropertyOptional } from '@nestjs/swagger';
import { HistoryCategory } from '@prisma/client';
import { IsEnum, IsOptional } from 'class-validator';

/** GET /history?category=TROPHY  (no category = all categories) */
export class HistoryQueryDto {
  @ApiPropertyOptional({ enum: HistoryCategory })
  @IsOptional()
  @IsEnum(HistoryCategory)
  category?: HistoryCategory;
}
