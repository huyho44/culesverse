package vn.hcmut.culesverse.domain.repository

import vn.hcmut.culesverse.domain.model.Comment
import vn.hcmut.culesverse.domain.model.CommentPage
import vn.hcmut.culesverse.domain.model.Discussion
import vn.hcmut.culesverse.domain.model.Poll

/** FR-17..21: discussions, comments and polls. */
interface CommunityRepository {
    /** [type]: MATCH | TOPIC. */
    suspend fun discussions(type: String): Result<List<Discussion>>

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
}
