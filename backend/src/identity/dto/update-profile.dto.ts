import { ApiPropertyOptional } from '@nestjs/swagger';
import { Transform } from 'class-transformer';
import { IsOptional, IsString, Length, MaxLength } from 'class-validator';

const trim = ({ value }: { value: unknown }) => (typeof value === 'string' ? value.trim() : value);

const emptyToNull = ({ value }: { value: unknown }) => (typeof value === 'string' ? value.trim() || null : value);

/**
 * PATCH /me – every field is optional; only the fields sent are changed (FR-16).
 * The picture is not here: it is uploaded with PUT /me/avatar, so no link to another server is stored.
 */
export class UpdateProfileDto {
  @ApiPropertyOptional({ example: 'CuleHCM', minLength: 2, maxLength: 50 })
  @IsOptional()
  @Transform(trim)
  @IsString()
  @Length(2, 50)
  displayName?: string;

  /** An empty text removes the city. */
  @ApiPropertyOptional({ example: 'Ho Chi Minh City' })
  @IsOptional()
  @Transform(emptyToNull)
  @IsString()
  @MaxLength(100)
  city?: string | null;
}
