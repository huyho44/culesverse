import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { Transform } from 'class-transformer';
import {
  IsNotEmpty,
  IsOptional,
  IsString,
  IsUUID,
  MaxLength,
} from 'class-validator';
import { PaginationQueryDto } from '../../common/pagination/pagination.js';

export const trim = ({ value }: { value: unknown }) =>
  typeof value === 'string' ? value.trim() : value;

/**
 * GET /venues?city=...&matchId=...  (contract C-04)
 * Only a city is sent: the device location never leaves the phone (NFR-07, NFR-12).
 */
export class VenueListQueryDto extends PaginationQueryDto {
  @ApiProperty({ example: 'Ho Chi Minh City', maxLength: 100 })
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(100)
  city: string;

  @ApiPropertyOptional({
    format: 'uuid',
    description: 'Venues screening this match are listed first',
  })
  @IsOptional()
  @IsUUID()
  matchId?: string;
}
