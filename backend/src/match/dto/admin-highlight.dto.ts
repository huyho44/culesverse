import { ApiProperty, ApiPropertyOptional, PartialType } from '@nestjs/swagger';
import { PublishStatus } from '@prisma/client';
import { Transform } from 'class-transformer';
import {
  IsBoolean,
  IsEnum,
  IsInt,
  IsNotEmpty,
  IsOptional,
  IsString,
  IsUrl,
  IsUUID,
  MaxLength,
  Min,
} from 'class-validator';
import { AdminListQueryDto } from '../../common/admin/admin-list.js';

const trim = ({ value }: { value: unknown }) =>
  typeof value === 'string' ? value.trim() : value;
const HTTPS = { protocols: ['https'], require_protocol: true };

/** POST /admin/highlights. FR-25: match content must reference an existing match. */
export class CreateHighlightDto {
  @ApiProperty({ format: 'uuid' })
  @IsUUID()
  matchId: string;

  @ApiProperty({ maxLength: 200 })
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  title: string;

  @ApiPropertyOptional({ maxLength: 500, nullable: true })
  @IsOptional()
  @Transform(trim)
  @IsString()
  @MaxLength(500)
  description?: string | null;

  /** The authorized source (FR-07), shown next to the video. */
  @ApiProperty({ maxLength: 100, example: 'LaLiga official channel' })
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(100)
  sourceName: string;

  @ApiProperty({ example: 'https://www.youtube.com/watch?v=...' })
  @IsUrl(HTTPS)
  videoUrl: string;

  /** false = the app opens the authorized external source instead of its own player. */
  @ApiPropertyOptional({ default: false })
  @IsOptional()
  @IsBoolean()
  playableInApp?: boolean;

  @ApiPropertyOptional({ nullable: true })
  @IsOptional()
  @IsUrl(HTTPS)
  thumbnailUrl?: string | null;

  @ApiPropertyOptional({ minimum: 1, nullable: true })
  @IsOptional()
  @IsInt()
  @Min(1)
  durationSec?: number | null;
}

/** PATCH /admin/highlights/:id. null is still validated, so required fields cannot be cleared. */
export class UpdateHighlightDto extends PartialType(CreateHighlightDto, {
  skipNullProperties: false,
}) {
  @ApiPropertyOptional({ enum: PublishStatus })
  @IsOptional()
  @IsEnum(PublishStatus)
  status?: PublishStatus;
}

/** GET /admin/highlights?matchId=...&status=... */
export class AdminHighlightListQueryDto extends AdminListQueryDto {
  @ApiPropertyOptional({ format: 'uuid' })
  @IsOptional()
  @IsUUID()
  matchId?: string;
}
