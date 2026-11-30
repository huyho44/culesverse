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
    const myAttempt =
      userId && story.quiz
        ? await this.prisma.quizAttempt.findUnique({
            where: { quizId_userId: { quizId: story.quiz.id, userId } },
            select: { score: true, total: true, submittedAt: true },
          })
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
}
