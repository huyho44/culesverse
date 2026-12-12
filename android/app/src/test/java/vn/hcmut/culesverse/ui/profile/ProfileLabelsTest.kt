package vn.hcmut.culesverse.ui.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** M-13: the waiting work on the Profile tab of a moderator and an administrator. */
class ProfileLabelsTest {

    @Test
    fun `the report card counts, and still opens the queue without a number`() {
        assertEquals("Report queue", reportsLabel(null))
        assertEquals("No reports waiting", reportsLabel(0))
        assertEquals("1 report waiting", reportsLabel(1))
        assertEquals("4 reports waiting", reportsLabel(4))
    }

    @Test
    fun `drafts are only mentioned when there are some`() {
        assertNull(draftsLabel(null))
        assertNull(draftsLabel(0))
        assertEquals("1 draft to review", draftsLabel(1))
        assertEquals("6 drafts to review", draftsLabel(6))
    }
}
