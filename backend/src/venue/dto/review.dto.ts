import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { Transform } from 'class-transformer';
import {
  IsInt,
  IsNotEmpty,
  IsOptional,
  IsString,
  Max,
  MaxLength,
  Min,
  ValidateIf,
} from 'class-validator';
import { trim } from './venue-list-query.dto.js';

/** POST /venues/:venueId/reviews  (contract C-06) */
export class CreateReviewDto {
  @ApiProperty({ minimum: 1, maximum: 5, example: 5 })
  @IsInt()
  @Min(1)
  @Max(5)
  rating: number;

  /**
   * Optional, but if text is sent it must not be blank (FR-14: "whitespace-only text produces
   * a validation message"). "   " is trimmed to "" and rejected by IsNotEmpty.
   * null also means "no text".
   */
  @ApiPropertyOptional({
    maxLength: 1000,
    nullable: true,
    example: 'Big screen, great atmosphere for El Clásico.',
  })
  @IsOptional()
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(1000)
  content?: string | null;
}

/**
 * PATCH /reviews/:reviewId – only the fields sent are changed.
 * content: null removes the text; leaving a field out keeps its current value.
 */
export class UpdateReviewDto {
  @ApiPropertyOptional({ minimum: 1, maximum: 5 })
  // undefined = keep, but null is not a rating: unlike IsOptional, ValidateIf rejects null
  @ValidateIf((_, value) => value !== undefined)
  @IsInt()
  @Min(1)
  @Max(5)
  rating?: number;

  @ApiPropertyOptional({ maxLength: 1000, nullable: true })
  @IsOptional()
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(1000)
  content?: string | null;
}
