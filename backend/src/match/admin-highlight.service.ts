import { Injectable } from '@nestjs/common';
import { PublishStatus } from '@prisma/client';
import {
  fieldsOf,
  assertNotEmpty,
  missingReference,
  publishedAtFor,
} from '../common/admin/admin-helpers.js';
import { AppException } from '../common/errors/app.exception.js';
import { PrismaService } from '../prisma/prisma.service.js';
import {
  CreateHighlightDto,
  UpdateHighlightDto,
} from './dto/admin-highlight.dto.js';

/** FR-25: highlights are the match content an administrator manages. */
@Injectable()
export class AdminHighlightService {
  constructor(private readonly prisma: PrismaService) {}

  async create(adminId: string, dto: CreateHighlightDto) {
    await this.ensureMatch(dto.matchId);
    return this.prisma.highlight.create({
      data: {
        ...fieldsOf(dto),
        status: PublishStatus.DRAFT,
        createdById: adminId,
      },
    });
  }

  async update(id: string, dto: UpdateHighlightDto) {
    assertNotEmpty(dto);
    const current = await this.prisma.highlight.findUnique({
      where: { id },
      select: { publishedAt: true },
    });
    if (!current) throw AppException.notFound('Highlight');
    if (dto.matchId) await this.ensureMatch(dto.matchId);

    return this.prisma.highlight.update({
      where: { id },
      data: {
        ...fieldsOf(dto),
        // the first time it is published, publishedAt is set (used to order highlights)
        publishedAt: publishedAtFor(dto.status, current.publishedAt, undefined),
      },
    });
  }

  /** 400 with field "matchId", not a foreign-key error (FR-25 "rejected with a validation message"). */
  private async ensureMatch(matchId: string) {
    const count = await this.prisma.match.count({ where: { id: matchId } });
    if (count === 0) throw missingReference('matchId', 'match');
  }
}
