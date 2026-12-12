import { Injectable } from '@nestjs/common';
import { Prisma } from '@prisma/client';
import { AppException } from '../common/errors/app.exception.js';
import { myPartyWhere, myReviewWhere } from '../common/my-activity.js';
import {
  decodeCursor,
  PaginationQueryDto,
  toPage,
} from '../common/pagination/pagination.js';
import { MATCH_SUMMARY_SELECT, toMatchSummary } from '../match/match.mapper.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { MyWatchPartiesQueryDto } from './dto/my-activity.dto.js';
import { partyVisibility } from './venue.mapper.js';

/** Cursor of both lists: the time the list is sorted by (ISO string) and the row's id. */
type TimeCursor = { t: string; id: string };

const VENUE_SELECT = {
  id: true,
  name: true,
  area: true,
  city: true,
  imageUrl: true,
} satisfies Prisma.VenueSelect;

/** "Your watch parties" and "Your venue reviews" on the Profile tab (FR-13, FR-14, change log A-19). */
@Injectable()
export class MyActivityService {
  constructor(private readonly prisma: PrismaService) {}

  /**
   * Parties the user registered for. UPCOMING: soonest first; PAST: latest first.
   * Items have the shape of GET /watch-parties plus "cancelled" (FR-26: registered users
   * still see a withdrawn party, marked as cancelled).
   */
  async watchParties(
    userId: string,
    query: MyWatchPartiesQueryDto,
    now: Date = new Date(),
  ) {
    const upcoming = query.period === 'UPCOMING';
    const order: Prisma.SortOrder = upcoming ? 'asc' : 'desc';
    const beyond = upcoming ? 'gt' : 'lt';
    const after = query.cursor ? parseCursor(query.cursor) : undefined;
    const mine = myPartyWhere(userId);

    const rows = await this.prisma.watchParty.findMany({
      where: {
        ...mine.watchParty,
        attendances: { some: { userId: mine.userId } },
        startsAt: upcoming ? { gt: now } : { lte: now },
        ...(after && {
          OR: [
            { startsAt: { [beyond]: after.time } },
            { startsAt: after.time, id: { [beyond]: after.id } },
          ],
        }),
      },
      orderBy: [{ startsAt: order }, { id: order }],
      take: query.limit + 1,
      select: {
        id: true,
        title: true,
        startsAt: true,
        capacity: true,
        attendeeCount: true,
        status: true,
        venue: { select: { ...VENUE_SELECT, status: true } },
        match: { select: MATCH_SUMMARY_SELECT },
      },
    });

    const page = toPage(rows, query.limit, (last) => ({
      t: last.startsAt.toISOString(),
      id: last.id,
    }));
    return {
      items: page.items.map(({ status, venue, match, ...party }) => {
        const { status: venueStatus, ...shownVenue } = venue;
        return {
          ...party,
          cancelled: partyVisibility(status, venueStatus, true) === 'cancelled',
          venue: shownVenue,
          match: toMatchSummary(match),
        };
      }),
      nextCursor: page.nextCursor,
    };
  }

  /** The user's reviews, newest first. status = HIDDEN tells the author that a moderator hid it. */
  async reviews(userId: string, query: PaginationQueryDto) {
    const after = query.cursor ? parseCursor(query.cursor) : undefined;
    const rows = await this.prisma.venueReview.findMany({
      where: {
        ...myReviewWhere(userId),
        ...(after && {
          OR: [
            { createdAt: { lt: after.time } },
            { createdAt: after.time, id: { lt: after.id } },
          ],
        }),
      },
      orderBy: [{ createdAt: 'desc' }, { id: 'desc' }],
      take: query.limit + 1,
      select: {
        id: true,
        rating: true,
        content: true,
        status: true,
        createdAt: true,
        venue: { select: VENUE_SELECT },
      },
    });
    return toPage(rows, query.limit, (last) => ({
      t: last.createdAt.toISOString(),
      id: last.id,
    }));
  }
}

function parseCursor(cursor: string): { time: Date; id: string } {
  const c = decodeCursor<TimeCursor>(cursor);
  const time = new Date(String(c.t));
  if (typeof c.id !== 'string' || Number.isNaN(time.getTime())) {
    throw AppException.badRequest('Invalid cursor.', [
      { field: 'cursor', issue: 'INVALID' },
    ]);
  }
  return { time, id: c.id };
}
