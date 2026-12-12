import { Injectable } from '@nestjs/common';
import { PublishStatus } from '@prisma/client';
import { AppException } from '../common/errors/app.exception.js';
import { decodeCursor, toPage } from '../common/pagination/pagination.js';
import { MATCH_SUMMARY_SELECT, toMatchSummary } from '../match/match.mapper.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { WatchPartyListQueryDto } from './dto/watch-party-list-query.dto.js';
import { partyVisibility } from './venue.mapper.js';

/** Watch party list cursor: startsAt (ISO string) and id. */
type PartyCursor = { s: string; id: string };

@Injectable()
export class WatchPartyService {
  constructor(private readonly prisma: PrismaService) {}

  /**
   * FR-12: only upcoming published parties at published venues, soonest first.
   * Withdrawn parties, parties at withdrawn venues and parties that have started are not listed.
   */
  async list(query: WatchPartyListQueryDto) {
    const after = query.cursor ? this.parseCursor(query.cursor) : undefined;

    const rows = await this.prisma.watchParty.findMany({
      where: {
        status: PublishStatus.PUBLISHED,
        startsAt: { gt: new Date() },
        matchId: query.matchId, // undefined = every match
        venue: {
          status: PublishStatus.PUBLISHED,
          ...(query.city && {
            city: { equals: query.city, mode: 'insensitive' },
          }),
        },
        ...(after && {
          OR: [
            { startsAt: { gt: after.startsAt } },
            { startsAt: after.startsAt, id: { gt: after.id } },
          ],
        }),
      },
      orderBy: [{ startsAt: 'asc' }, { id: 'asc' }],
      take: query.limit + 1,
      select: {
        id: true,
        title: true,
        startsAt: true,
        capacity: true,
        attendeeCount: true,
        venue: {
          select: {
            id: true,
            name: true,
            area: true,
            city: true,
            imageUrl: true,
          },
        },
        match: { select: MATCH_SUMMARY_SELECT },
      },
    });

    const page = toPage(rows, query.limit, (last) => ({
      s: last.startsAt.toISOString(),
      id: last.id,
    }));
    return {
      items: page.items.map((p) => ({ ...p, match: toMatchSummary(p.match) })),
      nextCursor: page.nextCursor,
    };
  }

  /**
   * FR-12/FR-13: party details with the expected attendance count.
   * "attending" is the caller's own state (null for guests); attendees are never listed.
   * A withdrawn party is shown, marked as cancelled, only to users who had registered (FR-26).
   */
  async get(partyId: string, userId?: string) {
    const party = await this.prisma.watchParty.findUnique({
      where: { id: partyId },
      include: {
        venue: {
          select: {
            id: true,
            name: true,
            address: true,
            city: true,
            area: true,
            latitude: true,
            longitude: true,
            status: true,
          },
        },
        match: { select: MATCH_SUMMARY_SELECT },
      },
    });
    if (!party) throw AppException.notFound('Watch party');

    const attending = userId
      ? (await this.prisma.attendance.findUnique({
          where: { watchPartyId_userId: { watchPartyId: partyId, userId } },
          select: { userId: true },
        })) !== null
      : null;

    const visibility = partyVisibility(
      party.status,
      party.venue.status,
      attending === true,
    );
    if (visibility === 'hidden') throw AppException.notFound('Watch party');

    const { status: _venueStatus, latitude, longitude, ...venue } = party.venue;
    return {
      id: party.id,
      title: party.title,
      description: party.description,
      organizerName: party.organizerName,
      startsAt: party.startsAt,
      capacity: party.capacity,
      attendeeCount: party.attendeeCount,
      cancelled: visibility === 'cancelled',
      hasStarted: party.startsAt.getTime() <= Date.now(), // attendance can no longer change (C-05)
      attending,
      venue: {
        ...venue,
        latitude: latitude.toNumber(),
        longitude: longitude.toNumber(),
      },
      match: toMatchSummary(party.match),
    };
  }

  private parseCursor(cursor: string): { startsAt: Date; id: string } {
    const c = decodeCursor<PartyCursor>(cursor);
    const startsAt = new Date(String(c.s));
    if (typeof c.id !== 'string' || Number.isNaN(startsAt.getTime())) {
      throw AppException.badRequest('Invalid cursor.', [
        { field: 'cursor', issue: 'INVALID' },
      ]);
    }
    return { startsAt, id: c.id };
  }
}
