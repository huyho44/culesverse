package vn.hcmut.culesverse.domain.repository

import vn.hcmut.culesverse.domain.model.Comment
import vn.hcmut.culesverse.domain.model.CommentPage
import vn.hcmut.culesverse.domain.model.DailyQuiz
import vn.hcmut.culesverse.domain.model.Discussion
import vn.hcmut.culesverse.domain.model.Page
import vn.hcmut.culesverse.domain.model.Poll
import vn.hcmut.culesverse.domain.model.QuizAttemptResult

/** FR-17..22: discussions, comments, polls and the daily quiz. */
interface CommunityRepository {
    /**
     * [type]: MATCH | TOPIC. Ordered by the server (A-13): match threads live first, then the next
     * week's matches, then past ones; topics by latest activity.
     */
    suspend fun discussions(type: String, cursor: String? = null): Result<Page<Discussion>>

    suspend fun comments(discussionId: String, cursor: String? = null): Result<CommentPage>

    /**
     * [clientRequestId] identifies one message: sending the same id again returns the existing
     * comment instead of creating a second one (C-07).
     */
    suspend fun postComment(discussionId: String, clientRequestId: String, content: String, parentId: String?): Result<Comment>

    suspend fun deleteComment(commentId: String): Result<Unit>

    /** [status]: OPEN | CLOSED, or null for both. */
    suspend fun polls(status: String? = null): Result<List<Poll>>

    /** Returns the poll with its results (FR-21: results become visible after voting). */
    suspend fun vote(pollId: String, optionId: String): Result<Poll>

    /** FR-22 / A-13: today's quiz; NOT_FOUND only while the question bank is empty. */
    suspend fun todayQuiz(): Result<DailyQuiz>

    /** [answers]: questionId -> optionId. The server grades it (one attempt, today's quiz only). */
    suspend fun submitQuiz(quizId: String, answers: Map<String, String>): Result<QuizAttemptResult>
}
