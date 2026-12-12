package vn.hcmut.culesverse.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A-15: uploaded photos are stored as a path, and loaded from the server the app is using. */
class ServerImageUrlTest {

    private val path = "/api/v1/venues/abc/photo?v=5"

    @Test
    fun `a path is loaded from the current server`() {
        assertEquals("http://10.0.2.2:3000/api/v1/venues/abc/photo?v=5", serverImageUrl("http://10.0.2.2:3000/api/v1/", path))
        assertEquals("https://api.example.com/api/v1/venues/abc/photo?v=5", serverImageUrl("https://api.example.com/api/v1/", path))
    }

    @Test
    fun `full links and photos on the phone are left alone`() {
        assertNull(serverImageUrl("https://api.example.com/api/v1/", "https://images.example.com/a.jpg"))
        assertNull(serverImageUrl("https://api.example.com/api/v1/", "content://media/picker/1"))
    }
}
