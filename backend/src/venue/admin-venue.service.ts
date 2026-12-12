import { Injectable } from '@nestjs/common';
import { PublishStatus, Venue, WatchParty } from '@prisma/client';
import {
  fieldsOf,
  assertNotEmpty,
  missingReference,
} from '../common/admin/admin-helpers.js';
import {
  AdminListQueryDto,
  afterCreatedAt,
  createdAtCursor,
} from '../common/admin/admin-list.js';
import { AppException } from '../common/errors/app.exception.js';
import { toPage } from '../common/pagination/pagination.js';
import { PrismaService } from '../prisma/prisma.service.js';
import {
  CreateVenueDto,
  CreateWatchPartyDto,
  UpdateVenueDto,
  UpdateWatchPartyDto,
} from './dto/admin-venue.dto.js';
import { toRating } from './venue.mapper.js';

/** Decimal columns become plain numbers in the response, like in the public API. */
function toVenueView(v: Venue) {
  return {
    ...v,
    latitude: v.latitude.toNumber(),
    longitude: v.longitude.toNumber(),
    avgRating: toRating(v.avgRating),
  };
}

/**
 * FR-26: venues and watch parties. New records start as DRAFT.
 * The counters (avg_rating, review_count, attendee_count) are never set here: they are
 * maintained by the review and attendance writes.
 */
@Injectable()
export class AdminVenueService {
  constructor(private readonly prisma: PrismaService) {}

  // ----- Venues -----

  /** GET /admin/venues?status=: every status, newest first. */
  async listVenues(query: AdminListQueryDto) {
    const rows = await this.prisma.venue.findMany({
      where: { status: query.status, ...afterCreatedAt(query.cursor) },
      orderBy: [{ createdAt: 'desc' }, { id: 'desc' }],
      take: query.limit + 1,
    });
    const page = toPage(rows, query.limit, createdAtCursor);
    return { items: page.items.map(toVenueView), nextCursor: page.nextCursor };
  }

  async createVenue(adminId: string, dto: CreateVenueDto) {
    const venue = await this.prisma.venue.create({
      data: {
        ...fieldsOf(dto),
        status: PublishStatus.DRAFT,
        createdById: adminId,
      },
    });
    return toVenueView(venue);
  }

  /**
   * Withdrawing a venue also takes its watch parties out of public browsing
   * (the public queries require a published venue), and registered users see them as cancelled.
   */
  async updateVenue(id: string, dto: UpdateVenueDto) {
    assertNotEmpty(dto);
    await this.ensure(this.prisma.venue.count({ where: { id } }), 'Venue');
    const update = this.prisma.venue.update({ where: { id }, data: dto });
    if (dto.imageUrl === undefined) return toVenueView(await update);
    // A link (or null) replaces an uploaded photo, so the stored picture is no longer needed.
    const [venue] = await this.prisma.$transaction([
      update,
      this.prisma.venuePhoto.deleteMany({ where: { venueId: id } }),
    ]);
    return toVenueView(venue);
  }

  // ----- Watch parties -----

  /** GET /admin/watch-parties?status=: every status, newest first, with venue and match names. */
  async listWatchParties(query: AdminListQueryDto) {
    const rows = await this.prisma.watchParty.findMany({
      where: { status: query.status, ...afterCreatedAt(query.cursor) },
      orderBy: [{ createdAt: 'desc' }, { id: 'desc' }],
      take: query.limit + 1,
      include: {
        venue: { select: { id: true, name: true, city: true, status: true } },
        match: {
          select: {
            id: true,
            kickoffAt: true,
            homeTeam: { select: { name: true } },
            awayTeam: { select: { name: true } },
          },
        },
      },
    });
    return toPage(rows, query.limit, createdAtCursor);
  }

  async createWatchParty(adminId: string, dto: CreateWatchPartyDto) {
    await this.ensureReferences(dto.venueId, dto.matchId);
    assertFuture(dto.startsAt);
    return this.prisma.watchParty.create({
      data: {
        ...fieldsOf(dto),
        status: PublishStatus.DRAFT,
        createdById: adminId,
      },
    });
  }

  async updateWatchParty(
    id: string,
    dto: UpdateWatchPartyDto,
  ): Promise<WatchParty> {
    assertNotEmpty(dto);
    await this.ensure(
      this.prisma.watchParty.count({ where: { id } }),
      'Watch party',
    );
    await this.ensureReferences(dto.venueId, dto.matchId);
    if (dto.startsAt) assertFuture(dto.startsAt);
    return this.prisma.watchParty.update({ where: { id }, data: dto });
  }

  /** FR-26: "a watch party that references a missing match or venue is rejected". */
  private async ensureReferences(venueId?: string, matchId?: string) {
    if (
      venueId &&
      (await this.prisma.venue.count({ where: { id: venueId } })) === 0
    ) {
      throw missingReference('venueId', 'venue');
    }
    if (
      matchId &&
      (await this.prisma.match.count({ where: { id: matchId } })) === 0
    ) {
      throw missingReference('matchId', 'match');
    }
  }

  private async ensure(count: Promise<number>, what: string) {
    if ((await count) === 0) throw AppException.notFound(what);
  }
}

/** A watch party is planned ahead: scheduling one in the past is a typing mistake. */
function assertFuture(startsAt: Date) {
  if (startsAt.getTime() <= Date.now()) {
    throw AppException.badRequest('The watch party must start in the future.', [
      { field: 'startsAt', issue: 'MUST_BE_FUTURE' },
    ]);
  }
}
