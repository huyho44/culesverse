package vn.hcmut.culesverse.data.remote

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Test
import vn.hcmut.culesverse.data.AppJson
import vn.hcmut.culesverse.data.repository.jobCounts

/**
 * The edit forms replace every field (FR-25, FR-26), so an emptied box must be sent as null and an
 * unticked box as false. A field left out of a PATCH would keep its old value on the server.
 */
class AdminRequestsTest {

    @Test
    fun `an edited article sends emptied fields and an unticked official label`() {
        val body = NewsRequest("Title", "FC Barcelona", null, null, null, false, null, null)
        val json = AppJson.encodeToJsonElement(body).jsonObject
        listOf("summary", "body", "sourceUrl", "thumbnailUrl", "publishedAt").forEach { assertEquals(it, JsonNull, json[it]) }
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
    @Test
    fun `an edited story sends an emptied picture`() {
        val json = AppJson.encodeToJsonElement(StoryRequest("Title", "Text", null, "2026-12-20")).jsonObject
        assertEquals(JsonNull, json["imageUrl"])
    }

    @Test
    fun `a poll without an end sends a null closing time`() {
        val json = AppJson.encodeToJsonElement(PollRequest("Who?", listOf("A", "B"), null, null)).jsonObject
        assertEquals(JsonNull, json["closesAt"])
        assertEquals(JsonNull, json["matchId"])
    }

    @Test
    fun `an open poll edit does not send its options`() {
        val json = AppJson.encodeToJsonElement(PollTextRequest("Who?", null)).jsonObject
        assertEquals(null, json["options"])
    }

    @Test
    fun `the counts of a sync job become readable rows`() {
        val answer = buildJsonObject {
            put("newTransfers", 2)
            put("coach", JsonNull)
            put("unmatched", JsonArray(listOf(JsonPrimitive("a"), JsonPrimitive("b"))))
        }
        assertEquals(listOf("New transfers" to "2", "Coach" to "–", "Unmatched" to "2"), jobCounts(answer))
    }
}
