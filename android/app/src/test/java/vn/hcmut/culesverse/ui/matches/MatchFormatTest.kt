package vn.hcmut.culesverse.ui.matches

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.hcmut.culesverse.domain.model.CompetitionRef
import vn.hcmut.culesverse.domain.model.GoalLine
import vn.hcmut.culesverse.domain.model.Highlight
import vn.hcmut.culesverse.domain.model.LineupPlayer
import vn.hcmut.culesverse.domain.model.LiveMinute
import vn.hcmut.culesverse.domain.model.MatchEvent
import vn.hcmut.culesverse.domain.model.MatchSummary
import vn.hcmut.culesverse.domain.model.Meeting
import vn.hcmut.culesverse.domain.model.MeetingCompetition
import vn.hcmut.culesverse.domain.model.Score
import vn.hcmut.culesverse.domain.model.Team

/** M-07 Matches tab and match page: what the cards, header and tabs print. */
class MatchFormatTest {
    private val barca = Team("b", "FC Barcelona")
    private val atleti = Team("a", "Atlético Madrid")

    private fun match(
        status: String,
        phase: String? = null,
        minute: LiveMinute? = null,
        score: Score? = null,
        penalties: Score? = null,
        kickoffAt: String = "2026-12-06T20:00:00Z",
    ) = MatchSummary(
        id = "m", competition = CompetitionRef("c", "LaLiga"), homeTeam = barca, awayTeam = atleti,
        kickoffAt = kickoffAt, status = status, score = score, phase = phase, liveMinute = minute, penalties = penalties,
    )

    @Test
    fun youTubeLinksGiveTheirVideoId() {
        val id = "Azj5LIjcLic"
        listOf(
            "https://www.youtube.com/watch?v=$id", "https://m.youtube.com/watch?t=10&v=$id", "https://youtu.be/$id?si=abc",
            "https://www.youtube.com/embed/$id", "https://youtube.com/shorts/$id",
        ).forEach { assertEquals(it, id, youTubeVideoId(it)) }
        listOf(
            "https://example.com/watch?v=$id", "http://www.youtube.com/watch?v=$id", "https://www.youtube.com/@FCBarcelona",
            "https://www.youtube.com/watch?v=');alert(1", "https://youtube.com.evil.example/watch?v=$id", "not a link",
        ).forEach { assertNull(it, youTubeVideoId(it)) }
    }

    @Test
    fun onlyPlayableYouTubeVideosPlayInTheApp() {
        val h = Highlight("h", "Highlights", videoUrl = "https://www.youtube.com/watch?v=Azj5LIjcLic", playableInApp = true)
        assertEquals("Azj5LIjcLic", inAppVideoId(h))
        assertNull(inAppVideoId(h.copy(playableInApp = false)))
        assertNull(inAppVideoId(h.copy(videoUrl = "https://example.com/videos/clasico")))
    }

    @Test
    fun videoLength() {
        assertEquals("3:08", durationLabel(188))
        assertNull(durationLabel(null))
    }

    @Test
    fun minuteWithStoppageTime() {
        assertEquals("67′", minuteLabel(67))
        assertEquals("45+2′", minuteLabel(45, 2))
        assertEquals("90′", minuteLabel(90, 0))
    }

    @Test
    fun aMissingScoreIsNeverZeroZero() {
        assertNull(scoreLabel(null))
        assertEquals("0 – 0", scoreLabel(Score(0, 0)))
        assertEquals("3 – 1", scoreLabel(Score(3, 1)))
    }

    @Test
    fun cardStateForEachPhase() {
        assertEquals("67′", cardStatus(match("LIVE", "SECOND_HALF", LiveMinute(67))))
        assertEquals("45+2′", cardStatus(match("LIVE", "FIRST_HALF", LiveMinute(45, 2))))
        assertEquals("HT", cardStatus(match("LIVE", "HALF_TIME", LiveMinute(45))))
        assertEquals("Live", cardStatus(match("LIVE"))) // minute not supplied
        assertEquals("FT", cardStatus(match("FINISHED", "FULL_TIME")))
        assertEquals("AET", cardStatus(match("FINISHED", "AFTER_EXTRA_TIME")))
        assertEquals("Pens 4–3", cardStatus(match("FINISHED", "AFTER_PENALTIES", penalties = Score(4, 3))))
        assertEquals("Postponed", cardStatus(match("POSTPONED")))
        assertNull(cardStatus(match("SCHEDULED"))) // the card shows the kick-off time instead
    }

    @Test
    fun headerStateIsSpelledOut() {
        assertEquals("Half-time", headerStatus(match("LIVE", "HALF_TIME")))
        assertEquals("Full-time", headerStatus(match("FINISHED")))
        assertEquals("Penalties 5–4", headerStatus(match("FINISHED", "AFTER_PENALTIES", penalties = Score(5, 4))))
        assertEquals("67′", headerStatus(match("LIVE", "SECOND_HALF", LiveMinute(67))))
    }

    @Test
    fun theDotPulsesOnlyWhileTheClockRuns() {
        assertTrue(isClockRunning(match("LIVE", "SECOND_HALF")))
        assertTrue(isClockRunning(match("LIVE"))) // phase unknown: treated as running
        assertFalse(isClockRunning(match("LIVE", "HALF_TIME")))
        assertFalse(isClockRunning(match("FINISHED", "FULL_TIME")))
    }

    @Test
    fun countdownBeforeKickoff() {
        val now = Instant.parse("2026-12-04T17:40:00Z")
        assertEquals("Kick-off in 2 d 2 h", countdown("2026-12-06T20:00:00Z", now))
        assertEquals("Kick-off in 3 h 20 min", countdown("2026-12-04T21:00:00Z", now))
        assertEquals("Kick-off in 5 min", countdown("2026-12-04T17:45:00Z", now))
        assertNull(countdown("2026-12-04T17:00:00Z", now)) // already started
        assertNull(countdown("not a date", now))
    }

    @Test
    fun pollsWhileLiveAndAroundKickoffOnly() {
        val kickoff = "2026-12-06T20:00:00Z"
        assertTrue(shouldPoll(match("LIVE"), Instant.parse("2026-12-06T21:00:00Z")))
        assertTrue(shouldPoll(match("SCHEDULED", kickoffAt = kickoff), Instant.parse("2026-12-06T19:56:00Z")))
        assertFalse(shouldPoll(match("SCHEDULED", kickoffAt = kickoff), Instant.parse("2026-12-06T19:00:00Z")))
        assertFalse(shouldPoll(match("SCHEDULED", kickoffAt = kickoff), Instant.parse("2026-12-07T00:00:01Z")))
        assertFalse(shouldPoll(match("FINISHED"), Instant.parse("2026-12-06T21:00:00Z")))
    }

    @Test
    fun scorerLines() {
        assertEquals("Lamine Yamal 23′", goalText(GoalLine("Lamine Yamal", 23, null, "GOAL")))
        assertEquals("Raphinha 90+3′ (P)", goalText(GoalLine("Raphinha", 90, 3, "PENALTY_GOAL")))
        assertEquals("Unknown 50′ (OG)", goalText(GoalLine(null, 50, null, "OWN_GOAL")))
    }

    @Test
    fun keyMomentsAndEventTexts() {
        fun ev(type: String, player: String? = "P", detail: String? = null) =
            MatchEvent(id = type, minute = 10, type = type, side = "HOME", teamId = "b", playerName = player, detail = detail)
        val events = listOf(ev("GOAL"), ev("YELLOW_CARD"), ev("RED_CARD"), ev("SUBSTITUTION"), ev("OWN_GOAL"))
        assertEquals(listOf("GOAL", "RED_CARD", "OWN_GOAL"), keyMoments(events).map { it.type })
        assertEquals("Assist: Pedri", eventDetail(ev("GOAL", detail = "Assist: Pedri")))
        assertNull(eventDetail(ev("YELLOW_CARD", detail = "Yellow Card"))) // the label says it
        assertEquals("Fermín López" to "Gavi", substitution(ev("SUBSTITUTION", "Gavi", "On: Fermín López")))
        assertEquals(null to "Gavi", substitution(ev("SUBSTITUTION", "Gavi", null)))
    }

    @Test
    fun statValuesAndBars() {
        assertEquals("64%", statValue("POSSESSION", 64.0))
        assertEquals("1.85", statValue("EXPECTED_GOALS", 1.85))
        assertEquals("7", statValue("SHOTS", 7.0))
        assertEquals(MISSING, statValue("CORNERS", null))
        assertEquals("Shots on target", statLabel("SHOTS_ON_TARGET"))
        assertEquals("Big chances", statLabel("BIG_CHANCES")) // unknown types are still readable
        assertEquals(1f to 0.5f, barFractions(10.0, 5.0))
        assertEquals(null to 1f, barFractions(null, 5.0)) // not supplied: no bar, never 0
        assertEquals(0f to 0f, barFractions(0.0, 0.0))
    }

    @Test
    fun pitchRowsFollowTheGrid() {
        fun p(name: String, grid: String?) = LineupPlayer(name, grid = grid)
        val rows = pitchRows(listOf(p("RB", "2:4"), p("GK", "1:1"), p("LB", "2:1"), p("ST", "3:1"), p("CB", "2:2")))!!
        assertEquals(listOf(listOf("GK"), listOf("LB", "CB", "RB"), listOf("ST")), rows.map { r -> r.map { it.playerName } })
        assertNull(pitchRows(listOf(p("GK", "1:1"), p("No place", null)))) // falls back to a list
        assertNull(pitchRows(emptyList()))
        assertNull(parseGrid("x:1"))
        assertEquals(4 to 2, parseGrid("4:2"))
    }

    @Test
    fun shortNamesOnThePitch() {
        assertEquals("Koundé", pitchName("J. Koundé"))
        assertEquals("Yamal", pitchName("Lamine Yamal"))
        assertEquals("Cubarsí Paredes", pitchName("Pau Cubarsí Paredes"))
        assertEquals("Pedri", pitchName("Pedri"))
    }

    @Test
    fun meetingResultFromOneClubsSide() {
        fun meet(home: Team, away: Team, h: Int, a: Int) =
            Meeting("x", "2026-01-01T00:00:00Z", MeetingCompetition("LaLiga"), "2025", home, away, Score(h, a))
        assertEquals("W", resultFor(meet(barca, atleti, 2, 1), "b"))
        assertEquals("W", resultFor(meet(atleti, barca, 1, 2), "b"))
        assertEquals("L", resultFor(meet(atleti, barca, 3, 0), "b"))
        assertEquals("D", resultFor(meet(barca, atleti, 1, 1), "b"))
    }
}
