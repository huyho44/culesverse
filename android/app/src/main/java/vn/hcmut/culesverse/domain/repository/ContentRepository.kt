package vn.hcmut.culesverse.domain.repository

import vn.hcmut.culesverse.domain.model.Cached
import vn.hcmut.culesverse.domain.model.ClubProfile
import vn.hcmut.culesverse.domain.model.HistoryEntry
import vn.hcmut.culesverse.domain.model.NewsItem
import vn.hcmut.culesverse.domain.model.Page
import vn.hcmut.culesverse.domain.model.PlayerDetail
import vn.hcmut.culesverse.domain.model.QuizAttemptResult
import vn.hcmut.culesverse.domain.model.Squad
import vn.hcmut.culesverse.domain.model.Story
import vn.hcmut.culesverse.domain.model.Transfer

/** FR-01/02/03 news, history and club information, FR-22 daily stories and quizzes. */
interface ContentRepository {
    /** A successful first page (cursor == null) also replaces the copy saved on the device. */
    suspend fun news(cursor: String? = null): Result<Page<NewsItem>>

    /** The first page saved by the last successful refresh (NFR-02); null if there is none. */
    suspend fun savedNews(): Cached<List<NewsItem>>?

    suspend fun newsItem(id: String): Result<NewsItem>

    /** All milestones; the backend returns them as a single page. */
    suspend fun history(): Result<List<HistoryEntry>>

    /** FR-03: profile, stadium and head coach. */
    suspend fun club(): Result<ClubProfile>

    /** Squad, players per position and season leaders (A-11). */
    suspend fun squad(): Result<Squad>

    suspend fun player(id: String): Result<PlayerDetail>

    /** [direction]: "IN", "OUT" or null for both; newest first. */
    suspend fun transfers(direction: String?, cursor: String? = null): Result<Page<Transfer>>

    /** Fails with NOT_FOUND when no story is published today. */
    suspend fun todayStory(): Result<Story>

    suspend fun story(id: String): Result<Story>

    /** [answers]: questionId -> chosen optionId. The server grades them (one attempt per user). */
    suspend fun submitQuiz(quizId: String, answers: Map<String, String>): Result<QuizAttemptResult>
}
