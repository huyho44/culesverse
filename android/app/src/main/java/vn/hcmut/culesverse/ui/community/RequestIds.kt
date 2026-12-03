package vn.hcmut.culesverse.ui.community

import java.util.UUID

/**
 * FR-18 / contract C-07: the clientRequestId is created once when the user presses Send and reused for
 * every retry of that same message. If the first request reached the server but its answer was lost,
 * the retry carries the same id and the server returns the comment it already created (200) instead of
 * creating a second one.
 *
 * [M] is whatever identifies "the same message" (text + reply target). Editing the text makes it a new
 * message with a new id; a successful send forgets the id, so sending the same words again later is a
 * new comment.
 */
class RequestIds<M>(private val newId: () -> String = { UUID.randomUUID().toString() }) {
    private var pending: Pair<M, String>? = null

    /** The id to send for [message]: the pending one if this is a retry, otherwise a new one. */
    fun idFor(message: M): String {
        pending?.let { (m, id) -> if (m == message) return id }
        return newId().also { pending = message to it }
    }

    /** The server created (or returned) the comment: the next Send is a new message. */
    fun sent(message: M) {
        if (pending?.first == message) pending = null
    }
}
