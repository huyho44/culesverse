import { Injectable } from '@nestjs/common';
import { PublishStatus, Story } from '@prisma/client';
import { toDateOnly, vietnamToday } from '../common/dates.js';
import { AppException } from '../common/errors/app.exception.js';
import { PrismaService } from '../prisma/prisma.service.js';

/**
 * FR-22: the daily story, for reading. Since change log D-06 the quiz is no longer part of
 * the story: it is the daily quiz (GET /quizzes/today), drawn from the question bank.
 */
@Injectable()
export class StoryService {
  constructor(private readonly prisma: PrismaService) {}

  /** The newest published story whose date has arrived (Vietnam time). */
  async getToday() {
    const story = await this.prisma.story.findFirst({
      where: {
        status: PublishStatus.PUBLISHED,
        publishDate: { lte: vietnamToday() },
      },
      orderBy: { publishDate: 'desc' },
    });
    if (!story) throw AppException.notFound('Story');
    return toDto(story);
  }

  /** A story by id. Future stories stay hidden until their date. */
  async get(id: string) {
    const story = await this.prisma.story.findFirst({
      where: {
        id,
        status: PublishStatus.PUBLISHED,
        publishDate: { lte: vietnamToday() },
      },
    });
    if (!story) throw AppException.notFound('Story');
    return toDto(story);
  }
}

function toDto(story: Story) {
  return {
    id: story.id,
    title: story.title,
    body: story.body,
    imageUrl: story.imageUrl,
    publishDate: toDateOnly(story.publishDate),
  };
}
