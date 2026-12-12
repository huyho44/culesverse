import { Injectable } from '@nestjs/common';
import { Prisma, PublishStatus, UgcStatus } from '@prisma/client';
import { AUTHOR_SELECT } from '../common/author.js';
import { AppException } from '../common/errors/app.exception.js';
import { ErrorCode } from '../common/errors/error-codes.js';
import { isUniqueViolation } from '../common/errors/prisma-errors.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { CreateReviewDto, UpdateReviewDto } from './dto/review.dto.js';
import { lockVenue, recalculateVenueRating } from './venue-rating.js';
import { toRating } from './venue.mapper.js';

const REVIEW_SELECT = {
  id: true,
  venueId: true,
  rating: true,
  content: true,
  createdAt: true,
  user: AUTHOR_SELECT,
} satisfies Prisma.VenueReviewSelect;

type ReviewRow = Prisma.VenueReviewGetPayload<{ select: typeof REVIEW_SELECT }>;

/** Response of contract C-06: the review plus the venue's updated counters. */
function toReviewResponse(
  { user, ...review }: ReviewRow,
  venue: { avgRating: Prisma.Decimal | null; reviewCount: number },
) {
  return {
    ...review,
    author: user,
    venue: {
      avgRating: toRating(venue.avgRating),
      reviewCount: venue.reviewCount,
    },
  };
}

/**
 * FR-14, contract C-06: one review per user per venue.
 * A second POST answers 409 ALREADY_REVIEWED; the user edits with PATCH /reviews/:id.
 * Every write recalculates the venue's rating in the same transaction (Section 5.1.3).
 */
@Injectable()
export class ReviewService {
  constructor(private readonly prisma: PrismaService) {}

  async create(venueId: string, userId: string, dto: CreateReviewDto) {
    return this.prisma.$transaction(async (tx) => {
      const venue = await tx.venue.findFirst({
        where: { id: venueId, status: PublishStatus.PUBLISHED },
        select: { id: true },
      });
      if (!venue) throw AppException.notFound('Venue');
      await lockVenue(tx, venueId);

      let review: ReviewRow;
      try {
        review = await tx.venueReview.create({
          data: {
            venueId,
            userId,
            rating: dto.rating,
            content: dto.content ?? null,
          },
          select: REVIEW_SELECT,
        });
      } catch (err) {
        // UNIQUE (venue_id, user_id): this user already reviewed the venue,
        // also when that review was hidden by a moderator.
        if (isUniqueViolation(err)) {
          throw AppException.conflict(
            ErrorCode.ALREADY_REVIEWED,
            'You have already reviewed this venue. Edit your review instead.',
          );
        }
        throw err;
      }

      const counters = await recalculateVenueRating(tx, venueId);
      return toReviewResponse(review, counters);
    });
  }

  /** Only the author may edit (NFR-06); a hidden review can no longer be edited. */
  async update(reviewId: string, userId: string, dto: UpdateReviewDto) {
    if (dto.rating === undefined && dto.content === undefined) {
      throw AppException.badRequest('Send rating, content or both.', [
        { field: 'body', issue: 'EMPTY' },
      ]);
    }

    return this.prisma.$transaction(async (tx) => {
      const existing = await tx.venueReview.findFirst({
        where: {
          id: reviewId,
          status: UgcStatus.VISIBLE,
          venue: { status: PublishStatus.PUBLISHED },
        },
        select: { userId: true, venueId: true },
      });
      if (!existing) throw AppException.notFound('Review');
      if (existing.userId !== userId) {
        throw AppException.forbidden('You can only edit your own review.');
      }
      await lockVenue(tx, existing.venueId);

      const review = await tx.venueReview.update({
        where: { id: reviewId },
        // undefined fields are left unchanged by Prisma; content: null clears the text
        data: { rating: dto.rating, content: dto.content },
        select: REVIEW_SELECT,
      });
      const counters = await recalculateVenueRating(tx, existing.venueId);
      return toReviewResponse(review, counters);
    });
  }

  // ----- Used by the Moderation module (report Table 4.5.1), which never writes reviews itself.

  /** FR-23: only a visible review of a published venue can be reported. */
  async isReportable(reviewId: string): Promise<boolean> {
    const count = await this.prisma.venueReview.count({
      where: {
        id: reviewId,
        status: UgcStatus.VISIBLE,
        venue: { status: PublishStatus.PUBLISHED },
      },
    });
    return count > 0;
  }

  /**
   * FR-24 / C-09 / UF-08: hides a review inside the moderator's transaction and
   * recalculates the venue's rating, so a hidden review no longer counts.
   */
  async hide(tx: Prisma.TransactionClient, reviewId: string) {
    const { venueId } = await tx.venueReview.findUniqueOrThrow({
      where: { id: reviewId },
      select: { venueId: true },
    });
    await lockVenue(tx, venueId);
    const review = await tx.venueReview.update({
      where: { id: reviewId },
      data: { status: UgcStatus.HIDDEN },
      select: { status: true },
    });
    await recalculateVenueRating(tx, venueId);
    return review.status;
  }
}
