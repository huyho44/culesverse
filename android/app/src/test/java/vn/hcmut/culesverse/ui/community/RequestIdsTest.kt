package vn.hcmut.culesverse.ui.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** FR-18: retrying the same comment reuses its clientRequestId; a new message gets a new one. */
class RequestIdsTest {
    private var counter = 0
    private val ids = RequestIds<String> { "id-${++counter}" }

    @Test
    fun retryOfTheSameMessageReusesTheId() {
        val first = ids.idFor("Visca Barça")
        val retry = ids.idFor("Visca Barça") // first request failed, user presses Send again
        assertEquals(first, retry)
    }

    @Test
    fun editedTextIsANewMessage() {
        val first = ids.idFor("Visca Barca")
        val edited = ids.idFor("Visca Barça")
        assertNotEquals(first, edited)
    }

    @Test
    fun afterSuccessTheSameWordsAreANewComment() {
        val first = ids.idFor("Goal!")
        ids.sent("Goal!")
        assertNotEquals(first, ids.idFor("Goal!"))
    }

    @Test
    fun successOfAnOlderMessageDoesNotForgetThePendingOne() {
        ids.idFor("old")
        val pending = ids.idFor("new")
        ids.sent("old")
        assertEquals(pending, ids.idFor("new"))
    }
}
