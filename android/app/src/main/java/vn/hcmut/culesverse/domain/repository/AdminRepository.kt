package vn.hcmut.culesverse.domain.repository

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

/**
 * FR-25 news, history and highlights, FR-26 venues and watch parties, FR-27 stories, polls and the
 * daily quiz bank. Everything is created as a DRAFT,
 * then published or withdrawn; withdrawing hides it from public browsing.
 */
interface AdminRepository {
    /** [status]: DRAFT | PUBLISHED | WITHDRAWN. One page, the last created first. */
    suspend fun news(status: String, cursor: String? = null): Result<Page<NewsItem>>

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

    // ----- FR-27: stories -----

    /** One page of stories, the latest day first (future ones on top). */
    suspend fun stories(status: String, cursor: String? = null): Result<Page<AdminStory>>

    suspend fun createStory(draft: StoryDraft): Result<AdminStory>

    /** Replaces every field of the story with [draft]; the status does not change. */
    suspend fun updateStory(id: String, draft: StoryDraft): Result<AdminStory>

    suspend fun setStoryStatus(id: String, status: String): Result<AdminStory>

    // ----- FR-27: polls (DRAFT -> OPEN -> CLOSED, one way only) -----

    /** [status]: DRAFT | OPEN | CLOSED. Newest first, with vote counts. */
    suspend fun polls(status: String, cursor: String? = null): Result<Page<AdminPoll>>

    suspend fun createPoll(draft: PollDraft): Result<AdminPoll>

    /**
     * Edits a poll. A draft gets every field of [draft]; an open poll only its question and closing
     * time, because votes already point at its options (409 otherwise). A closed poll cannot change.
     */
    suspend fun updatePoll(id: String, draft: PollDraft, isDraft: Boolean): Result<AdminPoll>

    /** OPEN publishes a draft, CLOSED stops the voting and keeps the results. */
    suspend fun setPollStatus(id: String, status: String): Result<AdminPoll>

    /** Runs the 10-minute job that opens prediction and player-of-the-match polls, now. */
    suspend fun runAutoPolls(): Result<AutoPollResult>

    // ----- FR-27 with A-13: the daily quiz question bank -----

    /** [active]: null for every question. Newest first. */
    suspend fun quizQuestions(active: Boolean?, cursor: String? = null): Result<Page<BankQuestion>>

    suspend fun createQuizQuestion(draft: BankQuestionDraft): Result<BankQuestion>

    /** Quizzes already taken keep their own copy: an edit only changes later quizzes. */
    suspend fun updateQuizQuestion(id: String, draft: BankQuestionDraft): Result<BankQuestion>

    /** false takes the question out of the daily pick (nothing is deleted). */
    suspend fun setQuizQuestionActive(id: String, active: Boolean): Result<BankQuestion>

    // ----- Data jobs (A-02, A-11, A-12, A-16) -----

    /**
     * Runs one sync now: [job] is fixtures | details | backfill | standings | club | h2h, or
     * "highlight-import". Returns the job's counts as label/value pairs, in the server's order.
     * 409 while the same job runs, 503 when the football provider fails.
     */
    suspend fun runJob(job: String): Result<List<Pair<String, String>>>

    // ----- A-21: dashboard, accounts, audit log -----

    suspend fun dashboard(): Result<AdminDashboard>

    /** [query]: part of the name or e-mail; [role] and [status] null for any. Newest accounts first. */
    suspend fun users(query: String?, role: String?, status: String?, cursor: String? = null): Result<Page<ManagedUser>>

    /** 409 for the administrator's own account. */
    suspend fun setUserRole(id: String, role: String): Result<ManagedUser>

    /** SUSPENDED signs the user out everywhere at once; ACTIVE lets them sign in again. */
    suspend fun setUserStatus(id: String, status: String): Result<ManagedUser>

    /** Every entry, newest first. */
    suspend fun auditLog(cursor: String? = null): Result<Page<AuditEntry>>
}
