package vn.hcmut.culesverse.domain.repository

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

/**
 * FR-25 news, history and highlights, FR-26 venues and watch parties. Everything is created as a DRAFT,
 * then published or withdrawn; withdrawing hides it from public browsing.
 */
interface AdminRepository {
    /** [status]: DRAFT | PUBLISHED | WITHDRAWN. */
    suspend fun news(status: String): Result<List<NewsItem>>

    suspend fun createNews(draft: NewsDraft): Result<NewsItem>

    suspend fun setNewsStatus(id: String, status: String): Result<NewsItem>

    /** Replaces every field of the article with [draft]; the status does not change. */
    suspend fun updateNews(id: String, draft: NewsDraft): Result<NewsItem>

    /** Reads the news sources now; new articles are published at once (unless the server keeps them as drafts). */
    suspend fun importNews(): Result<NewsImportResult>

    /** One page of history entries, the last created first. */
    suspend fun history(status: String, cursor: String? = null): Result<Page<HistoryEntry>>

    suspend fun createHistory(draft: HistoryDraft): Result<HistoryEntry>

    /** Replaces every field of the entry with [draft]; the status does not change. */
    suspend fun updateHistory(id: String, draft: HistoryDraft): Result<HistoryEntry>

    suspend fun setHistoryStatus(id: String, status: String): Result<HistoryEntry>

    /** One page of highlights with their match: never published ones first, then the last published. */
    suspend fun highlights(status: String, cursor: String? = null): Result<Page<AdminHighlight>>

    /** Rejected with 400 when the match does not exist. */
    suspend fun createHighlight(draft: HighlightDraft): Result<AdminHighlight>

    /** Replaces every field of the highlight with [draft]; the status does not change. */
    suspend fun updateHighlight(id: String, draft: HighlightDraft): Result<AdminHighlight>

    /** A withdrawn video is never added again by the automatic import. */
    suspend fun setHighlightStatus(id: String, status: String): Result<AdminHighlight>

    /** Fetches profile, coach, squad, players' numbers and transfers from the football provider now (A-11). */
    suspend fun syncClub(): Result<ClubSyncResult>

    /** Newest first (first 50). */
    suspend fun venues(status: String): Result<List<AdminVenue>>

    suspend fun createVenue(draft: VenueDraft): Result<AdminVenue>

    /** Replaces every field of the venue with [draft]; the status does not change. */
    suspend fun updateVenue(id: String, draft: VenueDraft): Result<AdminVenue>

    /** Shrinks the picture at [photoUri] on the phone and uploads it; replaces the venue's current photo. */
    suspend fun uploadVenuePhoto(id: String, photoUri: String): Result<Unit>

    suspend fun removeVenuePhoto(id: String): Result<Unit>

    suspend fun setVenueStatus(id: String, status: String): Result<AdminVenue>

    /** Newest first (first 50), with venue and match names. */
    suspend fun watchParties(status: String): Result<List<AdminWatchParty>>

    /** Rejected with 400 when the venue or match does not exist, or when [WatchPartyDraft.startsAt] is not in the future. */
    suspend fun createWatchParty(draft: WatchPartyDraft): Result<AdminWatchParty>

    /** WITHDRAWN: fans who registered see the party as cancelled. */
    suspend fun setWatchPartyStatus(id: String, status: String): Result<AdminWatchParty>
}
