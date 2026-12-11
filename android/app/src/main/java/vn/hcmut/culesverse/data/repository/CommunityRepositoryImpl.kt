package vn.hcmut.culesverse.data.repository

import vn.hcmut.culesverse.data.ApiClient
import vn.hcmut.culesverse.data.remote.CreateCommentRequest
import vn.hcmut.culesverse.data.remote.QuizAnswer
import vn.hcmut.culesverse.data.remote.QuizAttemptRequest
import vn.hcmut.culesverse.data.remote.VoteRequest
import vn.hcmut.culesverse.domain.model.Comment
import vn.hcmut.culesverse.domain.model.CommentPage
import vn.hcmut.culesverse.domain.model.DailyQuiz
import vn.hcmut.culesverse.domain.model.Discussion
import vn.hcmut.culesverse.domain.model.Page
import vn.hcmut.culesverse.domain.model.Poll
import vn.hcmut.culesverse.domain.model.QuizAttemptResult
import vn.hcmut.culesverse.domain.repository.CommunityRepository

class CommunityRepositoryImpl(private val client: ApiClient) : CommunityRepository {

    override suspend fun discussions(type: String, cursor: String?): Result<Page<Discussion>> =
        apiCall { client.api.discussions(type, cursor) }

    override suspend fun comments(discussionId: String, cursor: String?): Result<CommentPage> =
        apiCall { client.api.comments(discussionId, cursor) }

    override suspend fun postComment(discussionId: String, clientRequestId: String, content: String, parentId: String?): Result<Comment> =
        apiCall { client.api.postComment(discussionId, CreateCommentRequest(clientRequestId, content, parentId)) }

    override suspend fun deleteComment(commentId: String): Result<Unit> =
        apiCall { client.api.deleteComment(commentId).orThrow() }

    override suspend fun polls(status: String?): Result<List<Poll>> =
        apiCall { client.api.polls(status).items }

    override suspend fun vote(pollId: String, optionId: String): Result<Poll> =
        apiCall { client.api.vote(pollId, VoteRequest(optionId)) }

    override suspend fun todayQuiz(): Result<DailyQuiz> =
        apiCall { client.api.todayQuiz() }

    override suspend fun submitQuiz(quizId: String, answers: Map<String, String>): Result<QuizAttemptResult> {
        val body = QuizAttemptRequest(answers.map { (q, o) -> QuizAnswer(q, o) })
        return apiCall { client.api.submitQuiz(quizId, body) }
    }
}
