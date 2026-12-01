import { Controller, Get, Param, Query } from '@nestjs/common';
import { ApiTags } from '@nestjs/swagger';
import { Public } from '../common/auth/decorators.js';
import { PaginationQueryDto } from '../common/pagination/pagination.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { VenueListQueryDto } from './dto/venue-list-query.dto.js';
import { VenueService } from './venue.service.js';

/** Venue discovery (read side). Submitting reviews comes in Phase 5. */
@ApiTags('Venues')
@Public()
@Controller('venues')
export class VenueController {
  constructor(private readonly venues: VenueService) {}

  /** GET /api/v1/venues?city=...&matchId=... -> { items, nextCursor }  (C-04) */
  @Get()
  list(@Query() query: VenueListQueryDto) {
    return this.venues.list(query);
  }

  /** GET /api/v1/venues/:venueId */
  @Get(':venueId')
  get(@Param('venueId', ParseIdPipe) venueId: string) {
    return this.venues.get(venueId);
  }

  /** GET /api/v1/venues/:venueId/reviews -> { items, nextCursor } */
  @Get(':venueId/reviews')
  reviews(
    @Param('venueId', ParseIdPipe) venueId: string,
    @Query() query: PaginationQueryDto,
  ) {
    return this.venues.reviews(venueId, query);
  }
}
