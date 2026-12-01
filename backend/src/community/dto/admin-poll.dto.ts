import { ApiProperty, ApiPropertyOptional, PartialType } from '@nestjs/swagger';
import { PollStatus } from '@prisma/client';
import { Transform, Type } from 'class-transformer';
import {
  ArrayMaxSize,
  ArrayMinSize,
  ArrayUnique,
  IsDate,
  IsEnum,
  IsNotEmpty,
  IsOptional,
  IsString,
  IsUUID,
  MaxLength,
} from 'class-validator';
import { PaginationQueryDto } from '../../common/pagination/pagination.js';

const trim = ({ value }: { value: unknown }) =>
  typeof value === 'string' ? value.trim() : value;
const trimEach = ({ value }: { value: unknown }) =>
  Array.isArray(value)
    ? value.map((v) => (typeof v === 'string' ? v.trim() : v))
    : value;

/** POST /admin/polls. FR-27: "a poll with fewer than two options is rejected". */
export class CreatePollDto {
  @ApiProperty({ maxLength: 300, example: 'Man of the match?' })
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(300)
  question: string;

  /** Optional link to a match, so the poll can be shown on the match page. */
  @ApiPropertyOptional({ format: 'uuid', nullable: true })
  @IsOptional()
  @IsUUID()
  matchId?: string | null;

  /** After this time the poll accepts no votes, even if nobody closes it by hand. */
  @ApiPropertyOptional({ nullable: true, example: '2026-12-06T22:00:00Z' })
  @IsOptional()
  @Type(() => Date)
  @IsDate()
  closesAt?: Date | null;

  /** The option labels, in display order. */
  @ApiProperty({
    type: [String],
    minItems: 2,
    maxItems: 10,
    example: ['Lamine', 'Pedri'],
  })
  @Transform(trimEach)
  @ArrayMinSize(2)
  @ArrayMaxSize(10)
  @ArrayUnique()
  @IsString({ each: true })
  @IsNotEmpty({ each: true })
  @MaxLength(150, { each: true })
  options: string[];
}

/** PATCH /admin/polls/:id – {"status": "OPEN"} publishes, {"status": "CLOSED"} closes. */
export class UpdatePollDto extends PartialType(CreatePollDto, {
  skipNullProperties: false,
}) {
  @ApiPropertyOptional({ enum: PollStatus })
  @IsOptional()
  @IsEnum(PollStatus)
  status?: PollStatus;
}

/** GET /admin/polls?status=DRAFT|OPEN|CLOSED (omit for all) */
export class AdminPollListQueryDto extends PaginationQueryDto {
  @ApiPropertyOptional({ enum: PollStatus })
  @IsOptional()
  @IsEnum(PollStatus)
  status?: PollStatus;
}
