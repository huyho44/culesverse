package vn.hcmut.culesverse.data.repository

import vn.hcmut.culesverse.data.ApiClient
import vn.hcmut.culesverse.data.remote.CreateCommentRequest
import vn.hcmut.culesverse.data.remote.VoteRequest
import vn.hcmut.culesverse.domain.model.Comment
import vn.hcmut.culesverse.domain.model.CommentPage
import vn.hcmut.culesverse.domain.model.Discussion
import vn.hcmut.culesverse.domain.model.Poll
import vn.hcmut.culesverse.domain.repository.CommunityRepository

class CommunityRepositoryImpl(private val client: ApiClient) : CommunityRepository {

    override suspend fun discussions(type: String): Result<List<Discussion>> =
        apiCall { client.api.discussions(type).items }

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
}
