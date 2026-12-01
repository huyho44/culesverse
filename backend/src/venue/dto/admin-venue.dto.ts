import { ApiProperty, ApiPropertyOptional, PartialType } from '@nestjs/swagger';
import { PublishStatus } from '@prisma/client';
import { Transform, Type } from 'class-transformer';
import {
  IsDate,
  IsEnum,
  IsInt,
  IsLatitude,
  IsLongitude,
  IsNotEmpty,
  IsOptional,
  IsString,
  IsUrl,
  IsUUID,
  MaxLength,
  Min,
} from 'class-validator';
import { trim } from './venue-list-query.dto.js';

const HTTPS = { protocols: ['https'], require_protocol: true };
const PATCH = { skipNullProperties: false };

/** POST /admin/venues. FR-26: "a venue can be published with a name, city, and address". */
export class CreateVenueDto {
  @ApiProperty({ maxLength: 150 })
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(150)
  name: string;

  @ApiProperty({ maxLength: 300 })
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(300)
  address: string;

  @ApiProperty({ maxLength: 100, example: 'Ho Chi Minh City' })
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(100)
  city: string;

  @ApiPropertyOptional({
    maxLength: 100,
    nullable: true,
    example: 'District 1',
  })
  @IsOptional()
  @Transform(trim)
  @IsString()
  @MaxLength(100)
  area?: string | null;

  /** Used by the app for directions (FR-11) and distance sorting on the device. */
  @ApiProperty({ example: 10.776889 })
  @IsLatitude()
  latitude: number;

  @ApiProperty({ example: 106.700806 })
  @IsLongitude()
  longitude: number;

  @ApiPropertyOptional({ maxLength: 30, nullable: true })
  @IsOptional()
  @IsString()
  @MaxLength(30)
  phone?: string | null;

  @ApiPropertyOptional({ nullable: true })
  @IsOptional()
  @IsString()
  description?: string | null;

  @ApiPropertyOptional({ nullable: true })
  @IsOptional()
  @IsUrl(HTTPS)
  imageUrl?: string | null;
}

/** PATCH /admin/venues/:id – also publishes or withdraws: {"status": "WITHDRAWN"} */
export class UpdateVenueDto extends PartialType(CreateVenueDto, PATCH) {
  @ApiPropertyOptional({ enum: PublishStatus })
  @IsOptional()
  @IsEnum(PublishStatus)
  status?: PublishStatus;
}

/** POST /admin/watch-parties. FR-26: must reference an existing match and venue. */
export class CreateWatchPartyDto {
  @ApiProperty({ format: 'uuid' })
  @IsUUID()
  venueId: string;

  @ApiProperty({ format: 'uuid' })
  @IsUUID()
  matchId: string;

  @ApiProperty({ maxLength: 150 })
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(150)
  title: string;

  @ApiPropertyOptional({ nullable: true })
  @IsOptional()
  @IsString()
  description?: string | null;

  @ApiPropertyOptional({ maxLength: 100, nullable: true })
  @IsOptional()
  @Transform(trim)
  @IsString()
  @MaxLength(100)
  organizerName?: string | null;

  /** ISO 8601 with a time zone, stored in UTC (NFR-04). Must be in the future. */
  @ApiProperty({ example: '2026-12-06T19:30:00Z' })
  @Type(() => Date)
  @IsDate()
  startsAt: Date;

  /** Shown to users; not enforced, since attendance is a non-binding intention (FR-13). */
  @ApiPropertyOptional({ minimum: 1, nullable: true })
  @IsOptional()
  @IsInt()
  @Min(1)
  capacity?: number | null;
}

/** PATCH /admin/watch-parties/:id. WITHDRAWN = cancelled for registered users (FR-26). */
export class UpdateWatchPartyDto extends PartialType(
  CreateWatchPartyDto,
  PATCH,
) {
  @ApiPropertyOptional({ enum: PublishStatus })
  @IsOptional()
  @IsEnum(PublishStatus)
  status?: PublishStatus;
}
