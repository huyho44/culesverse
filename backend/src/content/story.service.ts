import { Injectable } from '@nestjs/common';
import { Prisma, PublishStatus } from '@prisma/client';
import { toDateOnly, vietnamToday } from '../common/dates.js';
import { AppException } from '../common/errors/app.exception.js';
import { PrismaService } from '../prisma/prisma.service.js';

/**
 * What we load with a story. isCorrect is deliberately NOT selected:
 * the answers must never reach the app (Phase 5 grades the quiz on the server).
 */
const STORY_INCLUDE = {
  quiz: {
    select: {
      id: true,
      questions: {
        orderBy: { sortOrder: 'asc' },
        select: {
          id: true,
          prompt: true,
          options: {
            orderBy: { id: 'asc' },
            select: { id: true, label: true },
          },
        },
      },
    },
  },
} satisfies Prisma.StoryInclude;

type StoryWithQuiz = Prisma.StoryGetPayload<{ include: typeof STORY_INCLUDE }>;

@Injectable()
export class StoryService {
  constructor(private readonly prisma: PrismaService) {}

  /** The newest published story whose date has arrived (Vietnam time). */
  async getToday(userId?: string) {
    const story = await this.prisma.story.findFirst({
      where: {
        status: PublishStatus.PUBLISHED,
        publishDate: { lte: vietnamToday() },
      },
      orderBy: { publishDate: 'desc' },
      include: STORY_INCLUDE,
    });
    if (!story) throw AppException.notFound('Story');
    return this.toDto(story, userId);
  }

  /** A story by id. Future stories stay hidden until their date. */
  async get(id: string, userId?: string) {
    const story = await this.prisma.story.findFirst({
      where: {
        id,
        status: PublishStatus.PUBLISHED,
        publishDate: { lte: vietnamToday() },
      },
      include: STORY_INCLUDE,
    });
    if (!story) throw AppException.notFound('Story');
    return this.toDto(story, userId);
  }

  /** myAttempt is null for guests and for users who have not taken the quiz yet. */
  private async toDto(story: StoryWithQuiz, userId?: string) {
    const attempt =
      userId && story.quiz
        ? await this.prisma.quizAttempt.findUnique({
            where: { quizId_userId: { quizId: story.quiz.id, userId } },
            select: { score: true, total: true, submittedAt: true },
          })
        : null;

    // Only someone who has already taken the quiz gets the correct answers and the
    // explanations back (FR-22), so they can review them after reopening the app.
    // Everyone else gets myAttempt: null and nothing that gives the answers away.
    const myAttempt =
      attempt && story.quiz
        ? { ...attempt, review: await this.review(story.quiz.id) }
        : null;

    return {
      id: story.id,
      title: story.title,
      body: story.body,
      imageUrl: story.imageUrl,
      publishDate: toDateOnly(story.publishDate),
      quiz: story.quiz,
      myAttempt,
    };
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
