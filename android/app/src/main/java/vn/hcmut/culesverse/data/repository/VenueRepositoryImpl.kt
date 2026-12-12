package vn.hcmut.culesverse.data.repository

import vn.hcmut.culesverse.data.ApiClient
import vn.hcmut.culesverse.data.local.CacheDao
import vn.hcmut.culesverse.data.local.toEntity
import vn.hcmut.culesverse.data.local.toModel
import vn.hcmut.culesverse.data.remote.ReviewRequest
import vn.hcmut.culesverse.domain.model.AttendanceState
import vn.hcmut.culesverse.domain.model.Cached
import vn.hcmut.culesverse.domain.model.CityVenues
import vn.hcmut.culesverse.domain.model.Review
import vn.hcmut.culesverse.domain.model.VenueDetail
import vn.hcmut.culesverse.domain.model.VenueSummary
import vn.hcmut.culesverse.domain.model.WatchParty
import vn.hcmut.culesverse.domain.repository.VenueRepository

class VenueRepositoryImpl(private val client: ApiClient, private val cache: CacheDao) : VenueRepository {

    override suspend fun venues(city: String, matchId: String?): Result<List<VenueSummary>> {
        val result = apiCall { client.api.venues(city, matchId).items }
        if (matchId == null) { // a match-filtered list is not kept
            cache.record(CacheDao.KEY_VENUES, result) { venues, now ->
                cache.replaceVenues(venues.mapIndexed { i, v -> v.toEntity(city, i) }, now)
            }
        }
        return result
    }

    override suspend fun savedVenues(): Cached<CityVenues>? {
        val saved = cache.saved(CacheDao.KEY_VENUES) { cache.venues() } ?: return null
        val city = saved.data.firstOrNull()?.city ?: return null // an empty list does not say which city
        return Cached(CityVenues(city, saved.data.map { it.toModel() }), saved.savedAt)
    }

    override suspend fun venue(id: String): Result<VenueDetail> =
        apiCall { client.api.venue(id) }

    override suspend fun reviews(venueId: String): Result<List<Review>> =
        apiCall { client.api.reviews(venueId).items }

    override suspend fun saveReview(venueId: String, existingReviewId: String?, rating: Int, content: String?): Result<Review> {
        val body = ReviewRequest(rating, content)
        return apiCall {
            if (existingReviewId == null) client.api.createReview(venueId, body)
            else client.api.updateReview(existingReviewId, body)
        }
    }

    override suspend fun watchParties(city: String, matchId: String?): Result<List<WatchParty>> =
        apiCall { client.api.watchParties(matchId = matchId, city = city).items }

    override suspend fun watchParty(id: String): Result<WatchParty> =
        apiCall { client.api.watchParty(id) }

    override suspend fun setAttendance(watchPartyId: String, attending: Boolean): Result<AttendanceState> =
        apiCall {
            if (attending) client.api.attend(watchPartyId)
            else client.api.cancelAttendance(watchPartyId)
        }
}
