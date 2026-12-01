import { Body, Controller, Param, Post } from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import type { AuthUser } from '../common/auth/auth-user.js';
import { CurrentUser } from '../common/auth/decorators.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { QuizAttemptDto } from './dto/quiz-attempt.dto.js';
import { QuizService } from './quiz.service.js';

/** Reading the story and its questions is GET /stories/today (public); answering needs sign-in. */
@ApiTags('Polls & quizzes')
@ApiBearerAuth()
@Controller('quizzes')
export class QuizController {
  constructor(private readonly quizzes: QuizService) {}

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
