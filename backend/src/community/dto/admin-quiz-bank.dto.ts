import { ApiProperty, ApiPropertyOptional, PartialType } from '@nestjs/swagger';
import { QuizDifficulty } from '@prisma/client';
import { Transform, Type } from 'class-transformer';
import {
  ArrayMaxSize,
  ArrayMinSize,
  IsBoolean,
  IsEnum,
  IsNotEmpty,
  IsOptional,
  IsString,
  MaxLength,
  ValidateNested,
} from 'class-validator';
import { PaginationQueryDto } from '../../common/pagination/pagination.js';

const trim = ({ value }: { value: unknown }) =>
  typeof value === 'string' ? value.trim() : value;
const toBoolean = ({ value }: { value: unknown }) =>
  value === 'true' ? true : value === 'false' ? false : value;

export class QuizBankOptionInputDto {
  @ApiProperty({ maxLength: 200, example: 'Joan Gamper' })
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  label: string;

  @ApiProperty()
  @IsBoolean()
  isCorrect: boolean;
}

/** POST /admin/quiz-questions (FR-27 with change log A-13: the daily quiz question bank). */
export class CreateQuizQuestionDto {
  @ApiProperty({ maxLength: 300, example: 'Who founded FC Barcelona in 1899?' })
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(300)
  prompt: string;

  /** FR-22: shown with the result after the user submits the quiz. */
  @ApiPropertyOptional({
    maxLength: 500,
    nullable: true,
    example:
      'Joan Gamper placed an advert in Los Deportes calling for players.',
  })
  @IsOptional()
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(500)
  explanation?: string | null;

  /** Free label to group questions, e.g. "founding", "legends", "trophies". */
  @ApiPropertyOptional({ maxLength: 50, nullable: true, example: 'founding' })
  @IsOptional()
  @Transform(trim)
  @IsString()
  @IsNotEmpty()
  @MaxLength(50)
  topic?: string | null;

  @ApiProperty({ enum: QuizDifficulty })
  @IsEnum(QuizDifficulty)
  difficulty: QuizDifficulty;

  /** 2-6 options in display order; exactly one is correct (FR-27). */
  @ApiProperty({ type: [QuizBankOptionInputDto] })
  @ArrayMinSize(2)
  @ArrayMaxSize(6)
  @ValidateNested({ each: true })
  @Type(() => QuizBankOptionInputDto)
  options: QuizBankOptionInputDto[];
}

/**
 * PATCH /admin/quiz-questions/:id. options replaces the whole set. Always allowed: a daily
 * quiz keeps its own copy, so an edit only affects quizzes made later.
 * isActive: false takes a question out of the daily pick (nothing is deleted).
 */
export class UpdateQuizQuestionDto extends PartialType(CreateQuizQuestionDto, {
  skipNullProperties: false,
}) {
  @ApiPropertyOptional()
  @IsOptional()
  @IsBoolean()
  isActive?: boolean;
}

/** GET /admin/quiz-questions?difficulty=&active= */
export class AdminQuizQuestionListQueryDto extends PaginationQueryDto {
  @ApiPropertyOptional({ enum: QuizDifficulty })
  @IsOptional()
  @IsEnum(QuizDifficulty)
  difficulty?: QuizDifficulty;

  @ApiPropertyOptional({ type: Boolean })
  @IsOptional()
  @Transform(toBoolean)
  @IsBoolean()
  active?: boolean;
}
