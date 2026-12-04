package vn.hcmut.culesverse.data.repository

import vn.hcmut.culesverse.data.ApiClient
import vn.hcmut.culesverse.data.remote.CreateNewsRequest
import vn.hcmut.culesverse.data.remote.CreateVenueRequest
import vn.hcmut.culesverse.data.remote.CreateWatchPartyRequest
import vn.hcmut.culesverse.data.remote.StatusRequest
import vn.hcmut.culesverse.domain.model.AdminVenue
import vn.hcmut.culesverse.domain.model.AdminWatchParty
import vn.hcmut.culesverse.domain.model.NewsDraft
import vn.hcmut.culesverse.domain.model.NewsImportResult
import vn.hcmut.culesverse.domain.model.NewsItem
import vn.hcmut.culesverse.domain.model.VenueDraft
import vn.hcmut.culesverse.domain.model.WatchPartyDraft
import vn.hcmut.culesverse.domain.repository.AdminRepository

class AdminRepositoryImpl(private val client: ApiClient) : AdminRepository {

    override suspend fun news(status: String): Result<List<NewsItem>> =
        apiCall { client.api.adminNews(status).items }

    override suspend fun createNews(draft: NewsDraft): Result<NewsItem> {
        val body = CreateNewsRequest(
            draft.title, draft.publisher, draft.summary, draft.body, draft.sourceUrl, draft.isOfficial, draft.thumbnailUrl,
        )
        return apiCall { client.api.createNews(body) }
    }

    override suspend fun setNewsStatus(id: String, status: String): Result<NewsItem> =
        apiCall { client.api.setNewsStatus(id, StatusRequest(status)) }

    override suspend fun importNews(): Result<NewsImportResult> = apiCall { client.api.importNews() }

    override suspend fun venues(status: String): Result<List<AdminVenue>> =
        apiCall { client.api.adminVenues(status).items }

    override suspend fun createVenue(draft: VenueDraft): Result<AdminVenue> {
        val body = CreateVenueRequest(
            draft.name, draft.address, draft.city, draft.area, draft.latitude, draft.longitude, draft.phone,
        )
        return apiCall { client.api.createVenue(body) }
    }

    override suspend fun setVenueStatus(id: String, status: String): Result<AdminVenue> =
        apiCall { client.api.setVenueStatus(id, StatusRequest(status)) }

    override suspend fun watchParties(status: String): Result<List<AdminWatchParty>> =
        apiCall { client.api.adminWatchParties(status).items }

    override suspend fun createWatchParty(draft: WatchPartyDraft): Result<AdminWatchParty> {
        val body = CreateWatchPartyRequest(
            draft.venueId, draft.matchId, draft.title, draft.startsAt, draft.organizerName, draft.capacity,
        )
        return apiCall { client.api.createWatchParty(body) }
    }

    override suspend fun setWatchPartyStatus(id: String, status: String): Result<AdminWatchParty> =
        apiCall { client.api.setWatchPartyStatus(id, StatusRequest(status)) }
}
