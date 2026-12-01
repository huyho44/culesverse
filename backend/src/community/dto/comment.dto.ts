import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { DiscussionType } from '@prisma/client';
import { Transform } from 'class-transformer';
import {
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

/** GET /discussions?type=TOPIC  (FR-20). Match discussions are opened from the match page. */
export class DiscussionListQueryDto extends PaginationQueryDto {
  @ApiPropertyOptional({ enum: DiscussionType, default: DiscussionType.TOPIC })
  @IsOptional()
  @IsEnum(DiscussionType)
  type: DiscussionType = DiscussionType.TOPIC;
}

/** POST /discussions/:discussionId/comments  (contract C-07) */
export class CreateCommentDto {
  /**
   * Generated once by the app when the user presses Send and reused for every retry,
   * so a retry after a lost response never creates a second comment (FR-18, UC-27 3b).
   */
  @ApiProperty({
    format: 'uuid',
    example: '0d8f5c3a-7b1e-4e62-9a0f-2c6d4b8e1f37',
  })
  @IsUUID()
  clientRequestId: string;

  /** 1–2000 characters after trimming; whitespace-only text is rejected (FR-18). */
  @ApiProperty({
    minLength: 1,
    maxLength: 2000,
    example: 'What a second half tonight!',
  })
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(2000)
  content: string;

  /** Present for a reply: a visible top-level comment of the same discussion (FR-19). */
  @ApiPropertyOptional({ format: 'uuid', nullable: true })
  @IsOptional()
  @IsUUID()
  parentId?: string | null;
}

/** PATCH /comments/:commentId  (FR-19: edit own comment) */
export class UpdateCommentDto {
  @ApiProperty({ minLength: 1, maxLength: 2000 })
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(2000)
  content: string;
}
