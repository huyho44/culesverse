import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { ModerationAction, ReportReason, ReportStatus } from '@prisma/client';
import { Transform } from 'class-transformer';
import {
  IsEnum,
  IsIn,
  IsNotEmpty,
  IsOptional,
  IsString,
  IsUUID,
  MaxLength,
} from 'class-validator';
import { PaginationQueryDto } from '../../common/pagination/pagination.js';

const trim = ({ value }: { value: unknown }) =>
  typeof value === 'string' ? value.trim() : value;

export const REPORT_TARGET_TYPES = ['COMMENT', 'REVIEW'] as const;
export type ReportTargetType = (typeof REPORT_TARGET_TYPES)[number];

/** POST /reports  (contract C-08) */
export class CreateReportDto {
  @ApiProperty({ enum: REPORT_TARGET_TYPES })
  @IsIn(REPORT_TARGET_TYPES)
  targetType: ReportTargetType;

  @ApiProperty({ format: 'uuid' })
  @IsUUID()
  targetId: string;

  @ApiProperty({ enum: ReportReason })
  @IsEnum(ReportReason)
  reason: ReportReason;

  @ApiPropertyOptional({ maxLength: 500, example: 'Insults another user.' })
  @IsOptional()
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(500)
  note?: string;
}

/** GET /moderation/reports?status=PENDING  (FR-24; PENDING when omitted) */
export class ReportQueueQueryDto extends PaginationQueryDto {
  @ApiPropertyOptional({ enum: ReportStatus, default: ReportStatus.PENDING })
  @IsOptional()
  @IsEnum(ReportStatus)
  status: ReportStatus = ReportStatus.PENDING;
}

/** POST /moderation/reports/:reportId/decision  (contract C-09) */
export class DecisionDto {
  @ApiProperty({ enum: ModerationAction })
  @IsEnum(ModerationAction)
  action: ModerationAction;

  @ApiPropertyOptional({
    maxLength: 500,
    example: 'Personal insult, violates community rules.',
  })
  @IsOptional()
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(500)
  note?: string;
}
