package vn.hcmut.culesverse.ui.venues

import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.hcmut.culesverse.domain.model.CompetitionRef
import vn.hcmut.culesverse.domain.model.MatchSummary
import vn.hcmut.culesverse.domain.model.NextScreening
import vn.hcmut.culesverse.domain.model.PartyVenue
import vn.hcmut.culesverse.domain.model.Team
import vn.hcmut.culesverse.domain.model.VenueSummary
import vn.hcmut.culesverse.domain.model.WatchParty

/** Change log M-09: order and labels of the Venues tab, and the texts for maps, calendar and share. */
class VenueFeedTest {
    private val vietnam = ZoneId.of("Asia/Ho_Chi_Minh")
    private val match = MatchSummary(
        id = "m1",
        competition = CompetitionRef("c1", "Champions League"),
        homeTeam = Team("t1", "Barcelona"),
        awayTeam = Team("t2", "Inter"),
        kickoffAt = "2026-12-14T20:00:00Z",
        status = "SCHEDULED",
    )

    private fun venue(id: String, showsMatch: Boolean = false, next: NextScreening? = null) = VenueSummary(
        id = id, name = id, latitude = 10.0, longitude = 106.0,
        screensSelectedMatch = showsMatch, nextScreening = next,
    )

    private fun party(
        matchId: String = "m1",
        going: Int = 0,
        startsAt: String = "2026-12-14T19:30:00Z",
        latitude: Double? = 10.776889,
    ) = WatchParty(
        id = "p", title = "Champions League night", startsAt = startsAt, attendeeCount = going,
        venue = PartyVenue(
            "v", "Blaugrana Corner", "12 Nguyen Hue", "Ho Chi Minh City", "District 1",
            latitude = latitude, longitude = 106.700806,
        ),
        match = match.copy(id = matchId),
    )

    @Test
    fun venuesShowingTheMatchStayFirstWhenSortedByDistance() {
        val km = mapOf("far-match" to 9.0, "near" to 0.5, "near-match" to 2.0, "far" to 20.0)
        val list = listOf(venue("far-match", true), venue("near"), venue("near-match", true), venue("far"))
        assertEquals(
            listOf("near-match", "far-match", "near", "far"),
            orderVenues(list) { km.getValue(it.id) }.map { it.id },
        )
    }

    @Test
    fun withoutALocationTheServerOrderIsKept() {
        val list = listOf(venue("b", true), venue("c", true), venue("a"))
        assertEquals(listOf("b", "c", "a"), orderVenues(list, null).map { it.id })
    }

    @Test
    fun labelNamesTheMatchOnlyWhenTheVenueShowsIt() {
        val thisMatch = venue("a", next = NextScreening("p1", "m1", "2026-12-14T19:30:00Z"))
        val another = venue("b", next = NextScreening("p2", "m2", "2026-12-19T19:30:00Z"))
        assertTrue(showsMatch(thisMatch, match))
        assertFalse(showsMatch(another, match))
        assertEquals("Showing Barcelona vs Inter", screeningLabel(thisMatch, match, vietnam))
        assertEquals("Screening Sun 20 Dec", screeningLabel(another, match, vietnam)) // 02:30 the next day in Vietnam
        assertEquals("Screening Tue 15 Dec", screeningLabel(thisMatch, null, vietnam)) // the match did not load
        assertEquals("No watch party yet", screeningLabel(venue("c"), match, vietnam))
    }

    @Test
    fun summaryCountsOnlyThePartiesOfThatMatch() {
        val parties = listOf(party(going = 42), party(going = 18), party(matchId = "m2", going = 7))
        assertEquals("2 watch parties in Hanoi · 60 fans going", partySummary(parties, "m1", "Hanoi"))
        assertEquals("1 watch party in Hanoi · 1 fan going", partySummary(listOf(party(going = 1)), "m1", "Hanoi"))
        assertEquals("No watch party in Hanoi yet", partySummary(parties, "m3", "Hanoi"))
    }

    @Test
    fun timeBeforeKickoff() {
        val kickoff = "2026-12-14T20:00:00Z"
        assertEquals("30 min before kick-off", beforeKickoff("2026-12-14T19:30:00Z", kickoff))
        assertEquals("1 h before kick-off", beforeKickoff("2026-12-14T19:00:00Z", kickoff))
        assertEquals("1 h 30 min before kick-off", beforeKickoff("2026-12-14T18:30:00Z", kickoff))
        assertEquals("At kick-off", beforeKickoff(kickoff, kickoff))
        assertNull(beforeKickoff("2026-12-14T20:10:00Z", kickoff))
    }

    @Test
    fun calendarEventEndsTwoHoursAfterKickoff() {
        val time = eventTime(party())!!
        assertEquals(Instant.parse("2026-12-14T19:30:00Z"), time.start)
        assertEquals(Instant.parse("2026-12-14T22:00:00Z"), time.end)
        // a party after kick-off still gets an end later than its start
        assertEquals(Instant.parse("2026-12-15T01:00:00Z"), eventTime(party(startsAt = "2026-12-14T23:00:00Z"))!!.end)
        assertNull(eventTime(party(startsAt = "not a date")))
    }

    @Test
    fun directionsUseADotWhateverTheLanguageOfThePhone() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("vi-VN")) // writes 10,776889
            assertEquals(
                "https://www.google.com/maps/dir/?api=1&destination=10.776889,106.700806",
                directionsUrl(10.776889, 106.700806),
            )
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun shareTextHasMatchPlaceTimeAndRoute() {
        assertEquals(
            """
            Watch Barcelona vs Inter with other culés!
            Champions League night
            Blaugrana Corner, 12 Nguyen Hue, District 1
            Starts Tue 15 Dec, 02:30 GMT+7
            Directions: https://www.google.com/maps/dir/?api=1&destination=10.776889,106.700806
            """.trimIndent(),
            shareText(party(), vietnam),
        )
        assertFalse(shareText(party(latitude = null), vietnam).contains("Directions"))
    }
}
