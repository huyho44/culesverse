import { Injectable } from '@nestjs/common';
import { Prisma, PublishStatus, UgcStatus } from '@prisma/client';
import { AUTHOR_SELECT } from '../common/author.js';
import { AppException } from '../common/errors/app.exception.js';
import {
  decodeCursor,
  PaginationQueryDto,
  toPage,
} from '../common/pagination/pagination.js';
import { MATCH_SUMMARY_SELECT, toMatchSummary } from '../match/match.mapper.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { VenueListQueryDto } from './dto/venue-list-query.dto.js';
import { pickNextScreening, toRating, toRatingCounts } from './venue.mapper.js';

/**
 * Watch parties that are still ahead: published and not started yet.
 * A function, not a constant: "now" must be read on every request, not once at start-up.
 */
const upcomingParties = (): Prisma.WatchPartyWhereInput => ({
  status: PublishStatus.PUBLISHED,
  startsAt: { gt: new Date() },
});

/** Columns of one venue in the list, plus its upcoming screenings for "nextScreening". */
const venueListSelect = () =>
  ({
    id: true,
    name: true,
    area: true,
    imageUrl: true,
    latitude: true,
    longitude: true,
    avgRating: true,
    reviewCount: true,
    watchParties: {
      where: upcomingParties(),
      orderBy: [{ startsAt: 'asc' }, { id: 'asc' }],
      select: { id: true, matchId: true, startsAt: true },
    },
  }) satisfies Prisma.VenueSelect;

type VenueListRow = Prisma.VenueGetPayload<{
  select: ReturnType<typeof venueListSelect>;
}>;

/** Venue list cursor: group (0 = screens the selected match, 1 = the rest), name, id. */
type VenueCursor = { g: number; n: string; id: string };

/** Review list cursor: createdAt (ISO string) and id. */
type ReviewCursor = { c: string; id: string };

@Injectable()
export class VenueService {
  constructor(private readonly prisma: PrismaService) {}

  /**
   * FR-10, contract C-04. Published venues of one city, ordered by name.
   * With a matchId, venues screening that match come first (group 0), then the others (group 1).
   * The app re-orders by distance on the device when the user shares their location.
   */
  async list(query: VenueListQueryDto) {
    const inCity: Prisma.VenueWhereInput = {
      status: PublishStatus.PUBLISHED,
      city: { equals: query.city, mode: 'insensitive' }, // "hanoi" finds "Hanoi"
    };
    const screening = {
      matchId: query.matchId,
      status: PublishStatus.PUBLISHED,
    };
    const groups: Prisma.VenueWhereInput[] = query.matchId
      ? [
          { ...inCity, watchParties: { some: screening } },
          { ...inCity, watchParties: { none: screening } },
        ]
      : [inCity];

    const after = query.cursor
      ? this.parseVenueCursor(query.cursor, groups.length)
      : undefined;

    // Fill the page from group 0 first, then continue into group 1 if there is room left.
    const rows: (VenueListRow & { group: number })[] = [];
    for (
      let g = after?.g ?? 0;
      g < groups.length && rows.length <= query.limit;
      g++
    ) {
      const keyset: Prisma.VenueWhereInput =
        after && after.g === g
          ? {
              OR: [
                { name: { gt: after.n } },
                { name: after.n, id: { gt: after.id } },
              ],
            }
          : {};
      const part = await this.prisma.venue.findMany({
        where: { AND: [groups[g], keyset] },
        orderBy: [{ name: 'asc' }, { id: 'asc' }],
        take: query.limit + 1 - rows.length,
        select: venueListSelect(),
      });
      rows.push(...part.map((v) => ({ ...v, group: g })));
    }

    const page = toPage(rows, query.limit, (last) => ({
      g: last.group,
      n: last.name,
      id: last.id,
    }));
    return {
      items: page.items.map((v) => ({
        id: v.id,
        name: v.name,
        area: v.area,
        imageUrl: v.imageUrl,
        latitude: v.latitude.toNumber(),
        longitude: v.longitude.toNumber(),
        avgRating: toRating(v.avgRating),
        reviewCount: v.reviewCount,
        screensSelectedMatch: query.matchId !== undefined && v.group === 0,
        nextScreening: pickNextScreening(v.watchParties, query.matchId),
      })),
      nextCursor: page.nextCursor,
    };
  }

  /**
   * FR-11: details, coordinates for directions, and the scheduled screenings.
   * For a signed-in caller, "myReview" tells the app whether to offer "Write a review" (POST)
   * or "Edit your review" (PATCH /reviews/:id). It is null for guests and users without a review;
   * a review hidden by a moderator is returned with status HIDDEN so the app can explain it.
   */
  async get(venueId: string, userId?: string) {
    const venue = await this.prisma.venue.findFirst({
      where: { id: venueId, status: PublishStatus.PUBLISHED },
      include: {
        watchParties: {
          where: upcomingParties(),
          orderBy: [{ startsAt: 'asc' }, { id: 'asc' }],
          select: {
            id: true,
            title: true,
            startsAt: true,
            capacity: true,
            attendeeCount: true,
            match: { select: MATCH_SUMMARY_SELECT },
          },
        },
      },
    });
    if (!venue) throw AppException.notFound('Venue');

    // Same rule as avg_rating: only VISIBLE reviews count (FR-14).
    const perRating = await this.prisma.venueReview.groupBy({
      by: ['rating'],
      where: { venueId, status: UgcStatus.VISIBLE },
      _count: { _all: true },
    });

    const myReview = userId
      ? await this.prisma.venueReview.findUnique({
          where: { venueId_userId: { venueId, userId } },
          select: {
            id: true,
            rating: true,
            content: true,
            status: true,
            createdAt: true,
          },
        })
      : null;

    return {
      id: venue.id,
      name: venue.name,
      address: venue.address,
      city: venue.city,
      area: venue.area,
      latitude: venue.latitude.toNumber(),
      longitude: venue.longitude.toNumber(),
      phone: venue.phone,
      description: venue.description,
      imageUrl: venue.imageUrl,
      avgRating: toRating(venue.avgRating),
      reviewCount: venue.reviewCount,
      ratingCounts: toRatingCounts(
        perRating.map((r) => ({ rating: r.rating, count: r._count._all })),
      ),
      screenings: venue.watchParties.map((p) => ({
        watchPartyId: p.id,
        title: p.title,
        startsAt: p.startsAt,
        capacity: p.capacity,
        attendeeCount: p.attendeeCount,
        match: toMatchSummary(p.match),
      })),
      myReview,
    };
  }

  /** FR-14: visible reviews of a published venue, newest first. Hidden reviews never appear. */
  async reviews(venueId: string, query: PaginationQueryDto) {
    await this.ensurePublished(venueId);
    const after = query.cursor
      ? this.parseReviewCursor(query.cursor)
      : undefined;

    const rows = await this.prisma.venueReview.findMany({
      where: {
        venueId,
        status: UgcStatus.VISIBLE,
        ...(after && {
          OR: [
            { createdAt: { lt: after.createdAt } },
            { createdAt: after.createdAt, id: { lt: after.id } },
          ],
        }),
      },
      orderBy: [{ createdAt: 'desc' }, { id: 'desc' }],
      take: query.limit + 1,
      select: {
        id: true,
        venueId: true,
        rating: true,
        content: true,
        createdAt: true,
        user: AUTHOR_SELECT,
      },
    });

    const page = toPage(rows, query.limit, (last) => ({
      c: last.createdAt.toISOString(),
      id: last.id,
    }));
    return {
      // Same shape as the review in contract C-06 (author, not user).
      items: page.items.map(({ user, ...review }) => ({
        ...review,
        author: user,
      })),
      nextCursor: page.nextCursor,
    };
  }

  private async ensurePublished(venueId: string) {
    const venue = await this.prisma.venue.findFirst({
      where: { id: venueId, status: PublishStatus.PUBLISHED },
      select: { id: true },
    });
    if (!venue) throw AppException.notFound('Venue');
  }

  private parseVenueCursor(cursor: string, groupCount: number): VenueCursor {
    const c = decodeCursor<VenueCursor>(cursor);
    // A cursor from a list with a matchId (group 1) is meaningless in a list without one.
    if (
      typeof c.n !== 'string' ||
      typeof c.id !== 'string' ||
      !Number.isInteger(c.g) ||
      c.g < 0 ||
      c.g >= groupCount
    ) {
      throw invalidCursor();
    }
    return c;
  }

  private parseReviewCursor(cursor: string): { createdAt: Date; id: string } {
    const c = decodeCursor<ReviewCursor>(cursor);
    const createdAt = new Date(String(c.c));
    if (typeof c.id !== 'string' || Number.isNaN(createdAt.getTime()))
      throw invalidCursor();
    return { createdAt, id: c.id };
  }
}

function invalidCursor() {
  return AppException.badRequest('Invalid cursor.', [
    { field: 'cursor', issue: 'INVALID' },
  ]);
}
