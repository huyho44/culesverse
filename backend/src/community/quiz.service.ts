import { Injectable } from '@nestjs/common';
import { Prisma } from '@prisma/client';
import { toDateOnly, vietnamToday } from '../common/dates.js';
import { AppException } from '../common/errors/app.exception.js';
import { ErrorCode } from '../common/errors/error-codes.js';
import { isUniqueViolation } from '../common/errors/prisma-errors.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { pickDailyQuestions, Rng } from './daily-quiz-rules.js';
import { QuizAttemptDto } from './dto/quiz-attempt.dto.js';
import { gradeQuiz } from './quiz-grading.js';

const alreadyAttempted = () =>
  AppException.conflict(
    ErrorCode.ALREADY_ATTEMPTED,
    'You have already taken this quiz.',
  );

/** What the app may see of a quiz. isCorrect is deliberately NOT selected. */
const PUBLIC_QUIZ_SELECT = {
  id: true,
  quizDate: true,
  questions: {
    orderBy: { sortOrder: 'asc' },
    select: {
      id: true,
      prompt: true,
      // quiz_options has no order column: random UUIDs give a stable, mixed order,
      // so the correct answer is not always in the same place.
      options: {
        orderBy: { id: 'asc' },
        select: { id: true, label: true },
      },
    },
  },
} satisfies Prisma.QuizSelect;

type PublicQuizRow = Prisma.QuizGetPayload<{
  select: typeof PUBLIC_QUIZ_SELECT;
}>;

/**
 * FR-22 with change log D-06/A-13: the daily quiz. Every day (Vietnam date) has one quiz of
 * questions drawn from the question bank, the same for everyone. One attempt per user per
 * quiz (UNIQUE (quiz_id, user_id)), and only today's quiz can be taken.
 */
@Injectable()
export class QuizService {
  /** Random source for the question pick; replaced in tests. */
  rng: Rng = Math.random;

  constructor(private readonly prisma: PrismaService) {}

  /**
   * GET /quizzes/today. The quiz is made by the first request of the day, so it needs no
   * scheduled job. 404 only while the bank has no active question.
   * myAttempt (with the answers and explanations) only for a caller who has taken it.
   */
  async today(userId?: string) {
    const quiz = await this.findOrCreateToday();
    if (!quiz) throw AppException.notFound('Quiz');

    const attempt = userId
      ? await this.prisma.quizAttempt.findUnique({
          where: { quizId_userId: { quizId: quiz.id, userId } },
          select: { score: true, total: true, submittedAt: true },
        })
      : null;

    return {
      id: quiz.id,
      quizDate: toDateOnly(quiz.quizDate),
      questions: quiz.questions,
      myAttempt: attempt
        ? { ...attempt, review: await this.review(quiz.id) }
        : null,
    };
  }

  /** POST /quizzes/:quizId/attempts: grades the answers and stores the score. */
  async submit(quizId: string, userId: string, dto: QuizAttemptDto) {
    const quiz = await this.prisma.quiz.findFirst({
      // Story quizzes (before D-06) are no longer shown, so they cannot be taken either.
      where: { id: quizId, quizDate: { not: null } },
      select: {
        id: true,
        quizDate: true,
        questions: {
          orderBy: { sortOrder: 'asc' },
          select: {
            id: true,
            explanation: true,
            options: { select: { id: true, isCorrect: true } },
          },
        },
      },
    });
    if (!quiz) throw AppException.notFound('Quiz');
    if (quiz.quizDate!.getTime() !== vietnamToday().getTime()) {
      throw AppException.conflict(
        ErrorCode.QUIZ_CLOSED,
        'Only today’s quiz can be taken.',
      );
    }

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
      // The correct answers and explanations (FR-22) are revealed only now,
      // after the attempt is stored.
      return { quizId, ...attempt, results: graded.results };
    } catch (err) {
      // Two submissions arrived together: the unique constraint let only one through.
      if (isUniqueViolation(err)) throw alreadyAttempted();
      throw err;
    }
  }

  /** Today's quiz, made from the bank if it does not exist yet; null if the bank is empty. */
  private async findOrCreateToday(): Promise<PublicQuizRow | null> {
    const day = vietnamToday();
    const existing = await this.prisma.quiz.findUnique({
      where: { quizDate: day },
      select: PUBLIC_QUIZ_SELECT,
    });
    if (existing) return existing;

    const bank = await this.prisma.quizBankQuestion.findMany({
      where: { isActive: true },
      select: { id: true, difficulty: true, lastUsedOn: true },
    });
    const ids = pickDailyQuestions(bank, this.rng);
    if (ids.length === 0) return null;

    const picked = await this.prisma.quizBankQuestion.findMany({
      where: { id: { in: ids } },
      select: {
        id: true,
        prompt: true,
        explanation: true,
        options: { select: { label: true, isCorrect: true } },
      },
    });
    const byId = new Map(picked.map((q) => [q.id, q]));

    try {
      return await this.prisma.$transaction(async (tx) => {
        const quiz = await tx.quiz.create({
          data: {
            quizDate: day,
            questions: {
              // A copy of each question: later edits of the bank never change this quiz.
              create: ids.map((id, i) => {
                const q = byId.get(id)!;
                return {
                  prompt: q.prompt,
                  explanation: q.explanation,
                  sortOrder: i + 1,
                  bankQuestionId: q.id,
                  options: {
                    create: q.options.map((o) => ({
                      label: o.label,
                      isCorrect: o.isCorrect,
                    })),
                  },
                };
              }),
            },
          },
          select: PUBLIC_QUIZ_SELECT,
        });
        await tx.quizBankQuestion.updateMany({
          where: { id: { in: ids } },
          data: { lastUsedOn: day },
        });
        return quiz;
      });
    } catch (err) {
      // Two first requests of the day at once: UNIQUE (quiz_date) let one through; use it.
      if (!isUniqueViolation(err)) throw err;
      return this.prisma.quiz.findUnique({
        where: { quizDate: day },
        select: PUBLIC_QUIZ_SELECT,
      });
    }
  }

  /** Per question: the correct option and the explanation, in question order. */
  private async review(quizId: string) {
    const questions = await this.prisma.quizQuestion.findMany({
      where: { quizId },
      orderBy: { sortOrder: 'asc' },
      select: {
        id: true,
        explanation: true,
        options: { where: { isCorrect: true }, select: { id: true } },
      },
    });
    return questions.map((q) => ({
      questionId: q.id,
      correctOptionId: q.options[0]?.id ?? null,
      explanation: q.explanation,
    }));
  }
}
