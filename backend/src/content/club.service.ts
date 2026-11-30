import { Injectable } from '@nestjs/common';
import { HistoryEntry, PublishStatus } from '@prisma/client';
import { toDateOnly } from '../common/dates.js';
import { AppException } from '../common/errors/app.exception.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { HistoryQueryDto } from './dto/history-query.dto.js';

/** API shape of a history entry: no status / createdBy, eventDate as "YYYY-MM-DD". */
function toHistoryDto(e: HistoryEntry) {
  return {
    id: e.id,
    category: e.category,
    title: e.title,
    periodLabel: e.periodLabel,
    eventDate: toDateOnly(e.eventDate),
    description: e.description,
    imageUrl: e.imageUrl,
    source: e.source,
  };
}

@Injectable()
export class ClubService {
  constructor(private readonly prisma: PrismaService) {}

  /** The club profile is a single row (id = 1, enforced by a CHECK constraint). */
  async getProfile() {
    const club = await this.prisma.clubProfile.findUnique({ where: { id: 1 } });
    if (!club) throw AppException.notFound('Club profile');
    return club;
  }

  /**
   * History is short (tens of rows), so it is returned in one response, oldest first.
   * Entries without a date (e.g. legends) come last.
   */
  async listHistory(query: HistoryQueryDto) {
    const rows = await this.prisma.historyEntry.findMany({
      // category: undefined means "no filter" in Prisma
      where: { status: PublishStatus.PUBLISHED, category: query.category },
      orderBy: [
        { eventDate: { sort: 'asc', nulls: 'last' } },
        { title: 'asc' },
      ],
    });
    return { items: rows.map(toHistoryDto), nextCursor: null };
  }

  async getHistoryEntry(id: string) {
    const entry = await this.prisma.historyEntry.findFirst({
      where: { id, status: PublishStatus.PUBLISHED },
    });
    if (!entry) throw AppException.notFound('History entry');
    return toHistoryDto(entry);
  }
}
