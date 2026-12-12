package vn.hcmut.culesverse.data.repository

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import vn.hcmut.culesverse.data.ApiClient
import vn.hcmut.culesverse.data.PhotoReader
import vn.hcmut.culesverse.data.remote.CreateWatchPartyRequest
import vn.hcmut.culesverse.data.remote.HighlightRequest
import vn.hcmut.culesverse.data.remote.HistoryRequest
import vn.hcmut.culesverse.data.remote.NewsRequest
import vn.hcmut.culesverse.data.remote.StatusRequest
import vn.hcmut.culesverse.data.remote.VenueRequest
import vn.hcmut.culesverse.domain.model.AdminHighlight
import vn.hcmut.culesverse.domain.model.AdminVenue
import vn.hcmut.culesverse.domain.model.AdminWatchParty
import vn.hcmut.culesverse.domain.model.ClubSyncResult
import vn.hcmut.culesverse.domain.model.HighlightDraft
import vn.hcmut.culesverse.domain.model.HistoryDraft
import vn.hcmut.culesverse.domain.model.HistoryEntry
import vn.hcmut.culesverse.domain.model.NewsDraft
import vn.hcmut.culesverse.domain.model.NewsImportResult
import vn.hcmut.culesverse.domain.model.NewsItem
import vn.hcmut.culesverse.domain.model.Page
import vn.hcmut.culesverse.domain.model.VenueDraft
import vn.hcmut.culesverse.domain.model.WatchPartyDraft
import vn.hcmut.culesverse.domain.repository.AdminRepository

class AdminRepositoryImpl(private val client: ApiClient, private val photos: PhotoReader) : AdminRepository {

    override suspend fun news(status: String): Result<List<NewsItem>> =
        apiCall { client.api.adminNews(status).items }

    override suspend fun createNews(draft: NewsDraft): Result<NewsItem> =
        apiCall { client.api.createNews(draft.toRequest()) }

    override suspend fun updateNews(id: String, draft: NewsDraft): Result<NewsItem> =
        apiCall { client.api.updateNews(id, draft.toRequest()) }

    private fun NewsDraft.toRequest() =
        NewsRequest(title, publisher, summary, body, sourceUrl, isOfficial, thumbnailUrl)

    override suspend fun setNewsStatus(id: String, status: String): Result<NewsItem> =
        apiCall { client.api.setNewsStatus(id, StatusRequest(status)) }

    override suspend fun importNews(): Result<NewsImportResult> = apiCall { client.api.importNews() }

    override suspend fun history(status: String, cursor: String?): Result<Page<HistoryEntry>> =
        apiCall { client.api.adminHistory(status, cursor) }

    override suspend fun createHistory(draft: HistoryDraft): Result<HistoryEntry> =
        apiCall { client.api.createHistory(draft.toRequest()) }

    override suspend fun updateHistory(id: String, draft: HistoryDraft): Result<HistoryEntry> =
        apiCall { client.api.updateHistory(id, draft.toRequest()) }

    private fun HistoryDraft.toRequest() =
        HistoryRequest(category, title, description, source, periodLabel, eventDate, imageUrl)

    override suspend fun setHistoryStatus(id: String, status: String): Result<HistoryEntry> =
        apiCall { client.api.setHistoryStatus(id, StatusRequest(status)) }

    override suspend fun highlights(status: String, cursor: String?): Result<Page<AdminHighlight>> =
        apiCall { client.api.adminHighlights(status, cursor) }

    override suspend fun createHighlight(draft: HighlightDraft): Result<AdminHighlight> =
        apiCall { client.api.createHighlight(draft.toRequest()) }

    override suspend fun updateHighlight(id: String, draft: HighlightDraft): Result<AdminHighlight> =
        apiCall { client.api.updateHighlight(id, draft.toRequest()) }

    private fun HighlightDraft.toRequest() =
        HighlightRequest(matchId, title, description, sourceName, videoUrl, playableInApp, thumbnailUrl, durationSec)

    override suspend fun setHighlightStatus(id: String, status: String): Result<AdminHighlight> =
        apiCall { client.api.setHighlightStatus(id, StatusRequest(status)) }

    override suspend fun syncClub(): Result<ClubSyncResult> = apiCall { client.api.syncClub() }

    override suspend fun venues(status: String): Result<List<AdminVenue>> =
        apiCall { client.api.adminVenues(status).items }

    override suspend fun createVenue(draft: VenueDraft): Result<AdminVenue> =
        apiCall { client.api.createVenue(draft.toRequest()) }

    override suspend fun updateVenue(id: String, draft: VenueDraft): Result<AdminVenue> =
        apiCall { client.api.updateVenue(id, draft.toRequest()) }

    private fun VenueDraft.toRequest() =
        VenueRequest(name, address, city, area, latitude, longitude, phone, description)

    override suspend fun uploadVenuePhoto(id: String, photoUri: String): Result<Unit> = apiCall {
        val jpeg = photos.readAsJpeg(photoUri).toRequestBody("image/jpeg".toMediaType())
        client.api.uploadVenuePhoto(id, MultipartBody.Part.createFormData("photo", "venue.jpg", jpeg)).orThrow()
    }

    override suspend fun removeVenuePhoto(id: String): Result<Unit> =
        apiCall { client.api.removeVenuePhoto(id).orThrow() }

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
