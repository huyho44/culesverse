import { Module } from '@nestjs/common';
import { VenueController } from './venue.controller.js';
import { VenueService } from './venue.service.js';
import { WatchPartyController } from './watch-party.controller.js';
import { WatchPartyService } from './watch-party.service.js';

/** Venue module: venues, their reviews and watch parties (read side). */
@Module({
  controllers: [VenueController, WatchPartyController],
  providers: [VenueService, WatchPartyService],
})
export class VenueModule {}
