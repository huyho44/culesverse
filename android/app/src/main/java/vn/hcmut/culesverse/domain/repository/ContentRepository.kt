package vn.hcmut.culesverse.domain.repository

import vn.hcmut.culesverse.domain.model.Cached
import vn.hcmut.culesverse.domain.model.HistoryEntry
import vn.hcmut.culesverse.domain.model.NewsItem
import vn.hcmut.culesverse.domain.model.Page
import vn.hcmut.culesverse.domain.model.QuizAttemptResult
import vn.hcmut.culesverse.domain.model.Story

/** FR-01/02 news and history, FR-22 daily stories and quizzes. */
interface ContentRepository {
    /** A successful first page (cursor == null) also replaces the copy saved on the device. */
    suspend fun news(cursor: String? = null): Result<Page<NewsItem>>

    /** The first page saved by the last successful refresh (NFR-02); null if there is none. */
    suspend fun savedNews(): Cached<List<NewsItem>>?

    suspend fun newsItem(id: String): Result<NewsItem>

    /** All milestones; the backend returns them as a single page. */
    suspend fun history(): Result<List<HistoryEntry>>

    /** Fails with NOT_FOUND when no story is published today. */
    suspend fun todayStory(): Result<Story>

    suspend fun story(id: String): Result<Story>

    /** [answers]: questionId -> chosen optionId. The server grades them (one attempt per user). */
    suspend fun submitQuiz(quizId: String, answers: Map<String, String>): Result<QuizAttemptResult>
}
