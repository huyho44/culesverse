import { Body, Controller, Get, Param, Post } from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import type { AuthUser } from '../common/auth/auth-user.js';
import { CurrentUser, Public } from '../common/auth/decorators.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { QuizAttemptDto } from './dto/quiz-attempt.dto.js';
import { QuizService } from './quiz.service.js';

/** The daily quiz (FR-22, change log A-13): reading it is public, answering needs sign-in. */
@ApiTags('Polls & quizzes')
@ApiBearerAuth()
@Controller('quizzes')
export class QuizController {
  constructor(private readonly quizzes: QuizService) {}

  /**
   * GET /api/v1/quizzes/today -> { id, quizDate, questions (without answers), myAttempt }.
   * Declared before ":quizId" routes, so "today" is never read as an id.
   */
  @Public()
  @Get('today')
  today(@CurrentUser() user?: AuthUser) {
    return this.quizzes.today(user?.id);
  }

  /** POST /api/v1/quizzes/:quizId/attempts -> 201 { quizId, score, total, submittedAt, results } */
  @Post(':quizId/attempts')
  submit(
    @Param('quizId', ParseIdPipe) quizId: string,
    @CurrentUser() user: AuthUser,
    @Body() dto: QuizAttemptDto,
  ) {
    return this.quizzes.submit(quizId, user.id, dto);
  }
}
