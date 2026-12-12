package vn.hcmut.culesverse.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId

/** NFR-04 acceptance check: one kickoff instant shown on devices set to different time zones. */
class FormatTest {
    private val kickoff = "2026-12-06T20:00:00Z"
    private val hcm = ZoneId.of("Asia/Ho_Chi_Minh")
    private val madrid = ZoneId.of("Europe/Madrid")

    @Test
    fun sameInstantShownInEachDeviceZoneWithLabel() {
        assertEquals("Mon 7 Dec, 03:00 GMT+7", formatDateTime(kickoff, hcm))
        assertEquals("Sun 6 Dec, 21:00 GMT+1", formatDateTime(kickoff, madrid))
        assertEquals("Mon 7 Dec, 01:30 GMT+5:30", formatDateTime(kickoff, ZoneId.of("Asia/Kolkata")))
        assertEquals("Sun 6 Dec, 20:00 GMT", formatDateTime(kickoff, ZoneId.of("UTC")))
    }

    @Test
    fun labelFollowsDaylightSavingTimeOfThatInstant() {
        assertEquals("21:00 GMT+2", formatTimeWithZone("2026-07-01T19:00:00Z", madrid)) // summer time
        assertEquals("GMT+1", zoneLabel(kickoff, madrid)) // winter time
    }

    @Test
    fun timeAndDayPartsUseTheSameZone() {
        assertEquals("03:00", formatTime(kickoff, hcm))
        assertEquals("Mon 7 Dec", formatDay(kickoff, hcm))
        assertEquals("Sun 6 Dec", formatDay(kickoff, madrid))
    }

    @Test
    fun monthOfJoiningFollowsTheDeviceZone() {
        assertEquals("Jan 2027", formatMonth("2026-12-31T20:00:00Z", hcm))
        assertEquals("Dec 2026", formatMonth("2026-12-31T20:00:00Z", madrid))
        assertEquals(null, formatMonth(null, hcm))
    }

    @Test
    fun missingOrInvalidValuesHaveAnExplicitUnavailableState() {
        assertEquals("Date unavailable", formatDateTime(null, hcm))
        assertEquals("Time unavailable", formatTimeWithZone("not a date", hcm))
        assertEquals("--:--", formatTime(null, hcm))
        assertEquals("Date unavailable", formatDate(null))
    }
}
