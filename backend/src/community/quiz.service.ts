import { Injectable } from '@nestjs/common';
import { PublishStatus } from '@prisma/client';
import { vietnamToday } from '../common/dates.js';
import { AppException } from '../common/errors/app.exception.js';
import { ErrorCode } from '../common/errors/error-codes.js';
import { isUniqueViolation } from '../common/errors/prisma-errors.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { QuizAttemptDto } from './dto/quiz-attempt.dto.js';
import { gradeQuiz } from './quiz-grading.js';

const alreadyAttempted = () =>
  AppException.conflict(
    ErrorCode.ALREADY_ATTEMPTED,
    'You have already taken this quiz.',
  );

/**
 * FR-22: a signed-in user submits the quiz of a story and gets the score.
 * One attempt per user per quiz (UNIQUE (quiz_id, user_id), a team decision beyond FR-22).
 */
@Injectable()
export class QuizService {
  constructor(private readonly prisma: PrismaService) {}

  async submit(quizId: string, userId: string, dto: QuizAttemptDto) {
    // Same visibility rule as GET /stories: published and its date has arrived.
    const quiz = await this.prisma.quiz.findFirst({
      where: {
        id: quizId,
        story: {
          status: PublishStatus.PUBLISHED,
          publishDate: { lte: vietnamToday() },
        },
      },
      select: {
        id: true,
        questions: {
          orderBy: { sortOrder: 'asc' },
          select: {
            id: true,
            options: { select: { id: true, isCorrect: true } },
          },
        },
      },
    });
    if (!quiz) throw AppException.notFound('Quiz');

    // Checked before grading, so a retried submission gets 409 rather than a validation error.
    const earlier = await this.prisma.quizAttempt.findUnique({
      where: { quizId_userId: { quizId, userId } },
      select: { id: true },
    });
    if (earlier) throw alreadyAttempted();

    const graded = gradeQuiz(quiz.questions, dto.answers);
    if (!graded.ok) {
      throw AppException.badRequest(
        'Answer every question once, with one of its options.',
        graded.errors,
      );
    }

    try {
      const attempt = await this.prisma.quizAttempt.create({
        data: { quizId, userId, score: graded.score, total: graded.total },
        select: { score: true, total: true, submittedAt: true },
      });
      // The correct answers are revealed only now, after the attempt is stored.
      // Explanations: the schema has no column for them yet (FR-22 says "any supplied").
      return { quizId, ...attempt, results: graded.results };
    } catch (err) {
      // Two submissions arrived together: the unique constraint let only one through.
      if (isUniqueViolation(err)) throw alreadyAttempted();
      throw err;
    }
  }
}
