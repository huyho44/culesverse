import {
  Body,
  Controller,
  Get,
  Header,
  Param,
  Post,
  Query,
  Res,
  StreamableFile,
} from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import type { Response } from 'express';
import type { AuthUser } from '../common/auth/auth-user.js';
import { CurrentUser, Public } from '../common/auth/decorators.js';
import { PaginationQueryDto } from '../common/pagination/pagination.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { VenueListQueryDto } from './dto/venue-list-query.dto.js';
import { CreateReviewDto } from './dto/review.dto.js';
import { ReviewService } from './review.service.js';
import { VenuePhotoService } from './venue-photo.service.js';
import { VenueService } from './venue.service.js';

/**
 * Venues and their reviews.
 * @Public() is set per route, NOT on the class: a class-level @Public() would also make
 * the POST below public, because the guard falls back to the class when a method has none.
 */
@ApiTags('Venues')
@ApiBearerAuth()
@Controller('venues')
export class VenueController {
  constructor(
    private readonly venues: VenueService,
    private readonly reviewsService: ReviewService,
    private readonly photos: VenuePhotoService,
  ) {}

  /** GET /api/v1/venues?city=...&matchId=... -> { items, nextCursor }  (C-04) */
  @Public()
  @Get()
  list(@Query() query: VenueListQueryDto) {
    return this.venues.list(query);
  }

  /** GET /api/v1/venues/:venueId  (a signed-in caller also gets "myReview") */
  @Public()
  @Get(':venueId')
  get(
    @Param('venueId', ParseIdPipe) venueId: string,
    @CurrentUser() user?: AuthUser,
  ) {
    return this.venues.get(venueId, user?.id);
  }

  /**
   * GET /api/v1/venues/:venueId/photo -> the uploaded picture itself, not JSON (A-15).
   * The address contains the upload time, so a phone may keep the picture for a year.
   * "nosniff": a browser must treat it as the picture type we say, never as a web page.
   */
  @Public()
  @Get(':venueId/photo')
  @Header('X-Content-Type-Options', 'nosniff')
  async photo(
    @Param('venueId', ParseIdPipe) venueId: string,
    @Res({ passthrough: true }) res: Response,
  ) {
    const photo = await this.photos.get(venueId);
    res.setHeader('Cache-Control', 'public, max-age=31536000, immutable');
    return new StreamableFile(photo.data, { type: photo.mimeType });
  }

  /** GET /api/v1/venues/:venueId/reviews -> { items, nextCursor } */
  @Public()
  @Get(':venueId/reviews')
  reviews(
    @Param('venueId', ParseIdPipe) venueId: string,
    @Query() query: PaginationQueryDto,
  ) {
    return this.venues.reviews(venueId, query);
  }

  /**
   * POST /api/v1/venues/:venueId/reviews -> 201 + Location: /api/v1/reviews/:reviewId  (C-06)
   * Signed-in users only (no @Public).
   * passthrough: true lets us set a header while Nest still sends the returned object as JSON.
   */
  @Post(':venueId/reviews')
  async createReview(
    @Param('venueId', ParseIdPipe) venueId: string,
    @CurrentUser() user: AuthUser,
    @Body() dto: CreateReviewDto,
    @Res({ passthrough: true }) res: Response,
  ) {
    const review = await this.reviewsService.create(venueId, user.id, dto);
    res.location(`/api/v1/reviews/${review.id}`);
    return review;
  }
}
