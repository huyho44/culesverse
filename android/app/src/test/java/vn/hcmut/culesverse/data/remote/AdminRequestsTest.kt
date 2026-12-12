package vn.hcmut.culesverse.data.remote

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Test
import vn.hcmut.culesverse.data.AppJson

/**
 * The edit forms replace every field (FR-25, FR-26), so an emptied box must be sent as null and an
 * unticked box as false. A field left out of a PATCH would keep its old value on the server.
 */
class AdminRequestsTest {

    @Test
    fun `an edited article sends emptied fields and an unticked official label`() {
        val body = NewsRequest("Title", "FC Barcelona", null, null, null, false, null)
        val json = AppJson.encodeToJsonElement(body).jsonObject
        listOf("summary", "body", "sourceUrl", "thumbnailUrl").forEach { assertEquals(it, JsonNull, json[it]) }
        assertEquals(JsonPrimitive(false), json["isOfficial"])
    }

    @Test
    fun `an edited history entry sends emptied fields`() {
        val body = HistoryRequest("LEGEND", "Name", "Text", "Source", null, null, null)
        val json = AppJson.encodeToJsonElement(body).jsonObject
        listOf("periodLabel", "eventDate", "imageUrl").forEach { assertEquals(it, JsonNull, json[it]) }
    }

    @Test
    fun `an edited highlight sends emptied fields and an unticked play inside the app`() {
        val body = HighlightRequest("match", "Title", null, "Source", "https://example.com/v", false, null, null)
        val json = AppJson.encodeToJsonElement(body).jsonObject
        listOf("description", "thumbnailUrl", "durationSec").forEach { assertEquals(it, JsonNull, json[it]) }
        assertEquals(JsonPrimitive(false), json["playableInApp"])
    }

    @Test
    fun `an edited venue sends emptied fields`() {
        val body = VenueRequest("Name", "Address", "City", null, 10.7, 106.6, null, null)
        val json = AppJson.encodeToJsonElement(body).jsonObject
        listOf("area", "phone", "description").forEach { assertEquals(it, JsonNull, json[it]) }
    }
}
