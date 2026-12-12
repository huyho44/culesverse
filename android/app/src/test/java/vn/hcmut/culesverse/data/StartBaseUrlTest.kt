package vn.hcmut.culesverse.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** M-14: only a debug build may talk to another server than the one it was built for. */
class StartBaseUrlTest {
    private val deployed = "https://api.example.com/api/v1/"
    private val saved = "http://192.168.1.10:3000/api/v1/"

    @Test
    fun `a release build ignores a saved address`() {
        assertEquals(deployed, startBaseUrl(saved, deployed, debug = false))
    }

    @Test
    fun `a debug build keeps the address the developer saved`() {
        assertEquals(saved, startBaseUrl(saved, deployed, debug = true))
        assertEquals(deployed, startBaseUrl(null, deployed, debug = true))
    }
}
