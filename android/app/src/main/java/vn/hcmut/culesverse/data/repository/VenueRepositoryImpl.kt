package vn.hcmut.culesverse.data.repository

import vn.hcmut.culesverse.data.ApiClient
import vn.hcmut.culesverse.data.remote.ReviewRequest
import vn.hcmut.culesverse.domain.model.AttendanceState
import vn.hcmut.culesverse.domain.model.Review
import vn.hcmut.culesverse.domain.model.VenueDetail
import vn.hcmut.culesverse.domain.model.VenueSummary
import vn.hcmut.culesverse.domain.model.WatchParty
import vn.hcmut.culesverse.domain.repository.VenueRepository

class VenueRepositoryImpl(private val client: ApiClient) : VenueRepository {

    override suspend fun venues(city: String, matchId: String?): Result<List<VenueSummary>> =
        apiCall { client.api.venues(city, matchId).items }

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

    override suspend fun watchParty(id: String): Result<WatchParty> =
        apiCall { client.api.watchParty(id) }

    override suspend fun setAttendance(watchPartyId: String, attending: Boolean): Result<AttendanceState> =
        apiCall {
            if (attending) client.api.attend(watchPartyId)
            else client.api.cancelAttendance(watchPartyId)
        }
}
