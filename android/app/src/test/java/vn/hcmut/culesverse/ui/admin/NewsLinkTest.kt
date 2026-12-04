package vn.hcmut.culesverse.ui.admin

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** FR-25 news form: the image and original-article links follow the server's https-only rule. */
class NewsLinkTest {
    @Test
    fun emptyMeansNoLink() {
        assertTrue(isHttpsOrEmpty(""))
        assertTrue(isHttpsOrEmpty("   "))
    }

    @Test
    fun acceptsAbsoluteHttpsLinks() {
        assertTrue(isHttpsOrEmpty("https://www.fcbarcelona.com/en/news"))
        assertTrue(isHttpsOrEmpty(" https://i.guim.co.uk/img/a.jpg?width=700&quality=85 "))
    }

    @Test
    fun rejectsWhatTheServerWouldReject() {
        assertFalse(isHttpsOrEmpty("http://example.com/a.jpg")) // not https
        assertFalse(isHttpsOrEmpty("www.example.com/a.jpg")) // no scheme
        assertFalse(isHttpsOrEmpty("https://localhost/a.jpg")) // no dot in the host
        assertFalse(isHttpsOrEmpty("https://example.com/news Hansi Flick")) // spaces
    }
}
