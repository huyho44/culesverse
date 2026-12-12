package vn.hcmut.culesverse.domain.repository

import vn.hcmut.culesverse.domain.model.AttendanceState
import vn.hcmut.culesverse.domain.model.Cached
import vn.hcmut.culesverse.domain.model.CityVenues
import vn.hcmut.culesverse.domain.model.Review
import vn.hcmut.culesverse.domain.model.VenueDetail
import vn.hcmut.culesverse.domain.model.VenueSummary
import vn.hcmut.culesverse.domain.model.WatchParty

/** FR-10..14: venues, reviews, watch parties and attendance. */
interface VenueRepository {
    /** Published venues of [city]; with [matchId], venues screening that match come first (C-04). */
    suspend fun venues(city: String, matchId: String? = null): Result<List<VenueSummary>>

    /**
     * The venues saved by the last successful refresh without a match filter, with their city
     * (the last city the user opened); null if there is none (NFR-02).
     */
    suspend fun savedVenues(): Cached<CityVenues>?

    suspend fun venue(id: String): Result<VenueDetail>

    /** The newest reviews (first page). */
    suspend fun reviews(venueId: String): Result<List<Review>>

    /**
     * One review per user and venue: creates it when [existingReviewId] is null (POST),
     * otherwise edits it (PATCH /reviews/{id}) – contract C-06.
     */
    suspend fun saveReview(venueId: String, existingReviewId: String?, rating: Int, content: String?): Result<Review>

    /**
     * Upcoming published watch parties of [city], soonest first (the first 50; FR-12).
     * With [matchId], only the parties showing that match. Not saved on the device.
     */
    suspend fun watchParties(city: String, matchId: String? = null): Result<List<WatchParty>>

    suspend fun watchParty(id: String): Result<WatchParty>

    /** PUT (attend) or DELETE (cancel) the caller's attendance; both are idempotent (C-05). */
    suspend fun setAttendance(watchPartyId: String, attending: Boolean): Result<AttendanceState>
}
