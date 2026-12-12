import { Module } from '@nestjs/common';
import { AdminVenueController } from './admin-venue.controller.js';
import { AdminVenueService } from './admin-venue.service.js';
import { AttendanceService } from './attendance.service.js';
import { MyActivityController } from './my-activity.controller.js';
import { MyActivityService } from './my-activity.service.js';
import { ReviewController } from './review.controller.js';
import { ReviewService } from './review.service.js';
import { VenuePhotoService } from './venue-photo.service.js';
import { VenueController } from './venue.controller.js';
import { VenueService } from './venue.service.js';
import { WatchPartyController } from './watch-party.controller.js';
import { WatchPartyService } from './watch-party.service.js';

/** Venue module: venues, reviews, watch parties, attendance, and their administration. */
@Module({
  controllers: [
    VenueController,
    ReviewController,
    WatchPartyController,
    AdminVenueController,
    MyActivityController,
  ],
  providers: [
    VenueService,
    ReviewService,
    WatchPartyService,
    AttendanceService,
    AdminVenueService,
    VenuePhotoService,
    MyActivityService,
  ],
  // The Moderation module checks and hides reviews through ReviewService.
  exports: [ReviewService],
})
export class VenueModule {}
