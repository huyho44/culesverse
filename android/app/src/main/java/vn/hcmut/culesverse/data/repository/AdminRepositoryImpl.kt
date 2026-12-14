package vn.hcmut.culesverse.data.repository

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import vn.hcmut.culesverse.data.ApiClient
import vn.hcmut.culesverse.data.PhotoReader
import vn.hcmut.culesverse.data.remote.ActiveRequest
import vn.hcmut.culesverse.data.remote.BankOptionRequest
import vn.hcmut.culesverse.data.remote.BankQuestionRequest
import vn.hcmut.culesverse.data.remote.CreateWatchPartyRequest
import vn.hcmut.culesverse.data.remote.PollRequest
import vn.hcmut.culesverse.data.remote.PollTextRequest
import vn.hcmut.culesverse.data.remote.RoleRequest
import vn.hcmut.culesverse.data.remote.StoryRequest
import vn.hcmut.culesverse.data.remote.HighlightRequest
import vn.hcmut.culesverse.data.remote.HistoryRequest
import vn.hcmut.culesverse.data.remote.NewsRequest
import vn.hcmut.culesverse.data.remote.StatusRequest
import vn.hcmut.culesverse.data.remote.VenueRequest
import vn.hcmut.culesverse.domain.model.AdminDashboard
import vn.hcmut.culesverse.domain.model.AdminHighlight
import vn.hcmut.culesverse.domain.model.AuditEntry
import vn.hcmut.culesverse.domain.model.ManagedUser
import vn.hcmut.culesverse.domain.model.AdminPoll
import vn.hcmut.culesverse.domain.model.AdminStory
import vn.hcmut.culesverse.domain.model.AutoPollResult
import vn.hcmut.culesverse.domain.model.BankQuestion
import vn.hcmut.culesverse.domain.model.BankQuestionDraft
import vn.hcmut.culesverse.domain.model.PollDraft
import vn.hcmut.culesverse.domain.model.StoryDraft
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

    override suspend fun news(status: String, cursor: String?): Result<Page<NewsItem>> =
        apiCall { client.api.adminNews(status, cursor) }

    override suspend fun createNews(draft: NewsDraft): Result<NewsItem> =
        apiCall { client.api.createNews(draft.toRequest()) }

    override suspend fun updateNews(id: String, draft: NewsDraft): Result<NewsItem> =
        apiCall { client.api.updateNews(id, draft.toRequest()) }

    private fun NewsDraft.toRequest() =
        NewsRequest(title, publisher, summary, body, sourceUrl, isOfficial, thumbnailUrl, publishedAt)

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

    override suspend fun stories(status: String, cursor: String?): Result<Page<AdminStory>> =
        apiCall { client.api.adminStories(status, cursor) }

    override suspend fun createStory(draft: StoryDraft): Result<AdminStory> =
        apiCall { client.api.createStory(draft.toRequest()) }

    override suspend fun updateStory(id: String, draft: StoryDraft): Result<AdminStory> =
        apiCall { client.api.updateStory(id, draft.toRequest()) }

    private fun StoryDraft.toRequest() = StoryRequest(title, body, imageUrl, publishDate)

    override suspend fun setStoryStatus(id: String, status: String): Result<AdminStory> =
        apiCall { client.api.setStoryStatus(id, StatusRequest(status)) }

    override suspend fun polls(status: String, cursor: String?): Result<Page<AdminPoll>> =
        apiCall { client.api.adminPolls(status, cursor) }

    override suspend fun createPoll(draft: PollDraft): Result<AdminPoll> =
        apiCall { client.api.createPoll(PollRequest(draft.question, draft.options, draft.closesAt, draft.matchId)) }

    override suspend fun updatePoll(id: String, draft: PollDraft, isDraft: Boolean): Result<AdminPoll> = apiCall {
        if (isDraft) client.api.updatePoll(id, PollRequest(draft.question, draft.options, draft.closesAt, draft.matchId))
        else client.api.updatePollText(id, PollTextRequest(draft.question, draft.closesAt))
    }

    override suspend fun setPollStatus(id: String, status: String): Result<AdminPoll> =
        apiCall { client.api.setPollStatus(id, StatusRequest(status)) }

    override suspend fun runAutoPolls(): Result<AutoPollResult> = apiCall { client.api.runAutoPolls() }

    override suspend fun quizQuestions(active: Boolean?, cursor: String?): Result<Page<BankQuestion>> =
        apiCall { client.api.adminQuizQuestions(active = active, cursor = cursor) }

    override suspend fun createQuizQuestion(draft: BankQuestionDraft): Result<BankQuestion> =
        apiCall { client.api.createQuizQuestion(draft.toRequest()) }

    override suspend fun updateQuizQuestion(id: String, draft: BankQuestionDraft): Result<BankQuestion> =
        apiCall { client.api.updateQuizQuestion(id, draft.toRequest()) }

    private fun BankQuestionDraft.toRequest() = BankQuestionRequest(
        prompt, explanation, topic, difficulty, options.map { BankOptionRequest(it.label, it.isCorrect) },
    )

    override suspend fun setQuizQuestionActive(id: String, active: Boolean): Result<BankQuestion> =
        apiCall { client.api.setQuizQuestionActive(id, ActiveRequest(active)) }

    override suspend fun runJob(job: String): Result<List<Pair<String, String>>> = apiCall {
        val answer = if (job == "highlight-import") client.api.importHighlights() else client.api.runSync(job)
        jobCounts(answer)
    }

    override suspend fun dashboard(): Result<AdminDashboard> = apiCall { client.api.adminDashboard() }

    override suspend fun users(query: String?, role: String?, status: String?, cursor: String?): Result<Page<ManagedUser>> =
        apiCall { client.api.adminUsers(query?.trim()?.ifEmpty { null }, role, status, cursor) }

    override suspend fun setUserRole(id: String, role: String): Result<ManagedUser> =
        apiCall { client.api.setUserRole(id, RoleRequest(role)) }

    override suspend fun setUserStatus(id: String, status: String): Result<ManagedUser> =
        apiCall { client.api.setUserStatus(id, StatusRequest(status)) }

    override suspend fun auditLog(cursor: String?): Result<Page<AuditEntry>> = apiCall { client.api.adminAuditLog(cursor) }
}

/**
 * The answer of a sync or import job as label/value rows: "newTransfers" -> "New transfers",
 * a list -> its size, null -> "–". Each job answers different counts, so the screen shows them all.
 */
internal fun jobCounts(answer: JsonObject): List<Pair<String, String>> = answer.map { (key, value) ->
    val label = key.replace(Regex("([a-z])([A-Z])"), "$1 $2").lowercase().replaceFirstChar { it.uppercase() }
    val text = when (value) {
        is JsonNull -> "–"
        is JsonPrimitive -> value.content
        is JsonArray -> value.size.toString()
        is JsonObject -> value.size.toString()
    }
    label to text
}
