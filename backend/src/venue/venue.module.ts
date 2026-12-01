import { Module } from '@nestjs/common';
import { AttendanceService } from './attendance.service.js';
import { ReviewController } from './review.controller.js';
import { ReviewService } from './review.service.js';
import { VenueController } from './venue.controller.js';
import { VenueService } from './venue.service.js';
import { WatchPartyController } from './watch-party.controller.js';
import { WatchPartyService } from './watch-party.service.js';

/** Venue module: venues, reviews, watch parties and attendance. */
@Module({
  controllers: [VenueController, ReviewController, WatchPartyController],
  providers: [
    VenueService,
    ReviewService,
    WatchPartyService,
    AttendanceService,
  ],
  // The Moderation module checks and hides reviews through ReviewService.
  exports: [ReviewService],
})
export class VenueModule {}
