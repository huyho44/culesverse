import { ApiProperty, ApiPropertyOptional, PartialType } from '@nestjs/swagger';
import { HistoryCategory, PublishStatus } from '@prisma/client';
import { Transform, Type } from 'class-transformer';
import {
  IsBoolean,
  IsDate,
  IsEnum,
  IsNotEmpty,
  IsOptional,
  IsString,
  IsUrl,
  MaxLength,
} from 'class-validator';
import { IsDateOnly } from '../../common/admin/admin-helpers.js';

const trim = ({ value }: { value: unknown }) =>
  typeof value === 'string' ? value.trim() : value;
const HTTPS = { protocols: ['https'], require_protocol: true };

/**
 * Update DTOs are built with PartialType(Create, { skipNullProperties: false }):
 * every field becomes optional, but null is still validated, so a required column
 * (e.g. title) cannot be set to null, while an optional one (e.g. summary) can be cleared.
 */
const PATCH = { skipNullProperties: false };

// ===================== News (FR-25) =====================

/** POST /admin/news. FR-25: "a content item can be published with a title and source". */
export class CreateNewsDto {
  @ApiProperty({ maxLength: 200 })
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  title: string;

  @ApiPropertyOptional({ nullable: true })
  @IsOptional()
  @Transform(trim)
  @IsString()
  summary?: string | null;

  @ApiPropertyOptional({ nullable: true })
  @IsOptional()
  @IsString()
  body?: string | null;

  /** The source (FR-25 rejects a missing source). */
  @ApiProperty({ maxLength: 100, example: 'FC Barcelona' })
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(100)
  publisher: string;

  @ApiPropertyOptional({
    nullable: true,
    example: 'https://www.fcbarcelona.com/en/news/...',
  })
  @IsOptional()
  @IsUrl(HTTPS)
  sourceUrl?: string | null;

  /** When the source published it; defaults to the moment the item is published here. */
  @ApiPropertyOptional({ nullable: true, example: '2026-11-30T18:00:00Z' })
  @IsOptional()
  @Type(() => Date)
  @IsDate()
  publishedAt?: Date | null;

  /** FR-25: "An administrator can mark a news item as officially confirmed." */
  @ApiPropertyOptional({ default: false })
  @IsOptional()
  @IsBoolean()
  isOfficial?: boolean;

  @ApiPropertyOptional({ nullable: true })
  @IsOptional()
  @IsUrl(HTTPS)
  thumbnailUrl?: string | null;
}

/** PATCH /admin/news/:id – also publishes or withdraws: {"status": "PUBLISHED"} */
export class UpdateNewsDto extends PartialType(CreateNewsDto, PATCH) {
  @ApiPropertyOptional({ enum: PublishStatus })
  @IsOptional()
  @IsEnum(PublishStatus)
  status?: PublishStatus;
}

// ===================== History (FR-25) =====================

/** POST /admin/history */
export class CreateHistoryDto {
  @ApiProperty({ enum: HistoryCategory })
  @IsEnum(HistoryCategory)
  category: HistoryCategory;

  @ApiProperty({ maxLength: 200 })
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  title: string;

  @ApiPropertyOptional({ maxLength: 50, nullable: true, example: '1992' })
  @IsOptional()
  @Transform(trim)
  @IsString()
  @MaxLength(50)
  periodLabel?: string | null;

  @ApiPropertyOptional({ nullable: true, example: '1992-05-20' })
  @IsOptional()
  @IsDateOnly()
  eventDate?: string | null;

  @ApiProperty()
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  description: string;

  @ApiPropertyOptional({ nullable: true })
  @IsOptional()
  @IsUrl(HTTPS)
  imageUrl?: string | null;

  /** Where the facts come from (FR-25 rejects a missing source; FR-02 shows it). */
  @ApiProperty({ maxLength: 200, example: 'FC Barcelona (fcbarcelona.com)' })
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  source: string;
}

/** PATCH /admin/history/:id */
export class UpdateHistoryDto extends PartialType(CreateHistoryDto, PATCH) {
  @ApiPropertyOptional({ enum: PublishStatus })
  @IsOptional()
  @IsEnum(PublishStatus)
  status?: PublishStatus;
}

// ===================== Stories (FR-27) =====================

/**
 * POST /admin/stories. FR-27: "publish a story". The quiz is no longer part of a story
 * (change log A-13): questions go to the bank, POST /admin/quiz-questions.
 */
export class CreateStoryDto {
  @ApiProperty({ maxLength: 200 })
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  title: string;

  @ApiProperty()
  @IsString()
  @IsNotEmpty()
  body: string;

  @ApiPropertyOptional({ nullable: true })
  @IsOptional()
  @IsUrl(HTTPS)
  imageUrl?: string | null;

  /** The day the story becomes "today's story" (Vietnam date). */
  @ApiProperty({ example: '2026-12-02' })
  @IsDateOnly()
  publishDate: string;
}

/** PATCH /admin/stories/:id */
export class UpdateStoryDto extends PartialType(CreateStoryDto, PATCH) {
  @ApiPropertyOptional({ enum: PublishStatus })
  @IsOptional()
  @IsEnum(PublishStatus)
  status?: PublishStatus;
}
