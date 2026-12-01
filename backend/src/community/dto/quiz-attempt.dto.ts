import { ApiProperty } from '@nestjs/swagger';
import { Type } from 'class-transformer';
import {
  ArrayMaxSize,
  ArrayMinSize,
  IsArray,
  IsUUID,
  ValidateNested,
} from 'class-validator';

export class QuizAnswerDto {
  @ApiProperty({ format: 'uuid' })
  @IsUUID()
  questionId: string;

  @ApiProperty({ format: 'uuid' })
  @IsUUID()
  optionId: string;
}

/** POST /quizzes/:quizId/attempts  (FR-22) */
export class QuizAttemptDto {
  /**
   * One answer per question. @ValidateNested + @Type are both needed: without @Type,
   * class-transformer keeps plain objects and the rules of QuizAnswerDto never run.
   */
  @ApiProperty({ type: [QuizAnswerDto] })
  @IsArray()
  @ArrayMinSize(1)
  @ArrayMaxSize(50)
  @ValidateNested({ each: true })
  @Type(() => QuizAnswerDto)
  answers: QuizAnswerDto[];
}
