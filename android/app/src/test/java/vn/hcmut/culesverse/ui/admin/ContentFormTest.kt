package vn.hcmut.culesverse.ui.admin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.hcmut.culesverse.domain.model.CompetitionRef
import vn.hcmut.culesverse.domain.model.MatchSummary
import vn.hcmut.culesverse.domain.model.Score
import vn.hcmut.culesverse.domain.model.Team

/** FR-25: the rules of the history and highlight forms. */
class ContentFormTest {

    @Test
    fun `the day of a history entry is empty or a real calendar day`() {
        assertTrue(isDayOrEmpty(""))
        assertTrue(isDayOrEmpty(" 1992-05-20 "))
        assertTrue(isDayOrEmpty("1899-11-29"))
        listOf("1992", "20/05/1992", "1992-5-20", "1992-02-30").forEach { assertFalse(it, isDayOrEmpty(it)) }
    }

    @Test
    fun `a too long value is reported and spaces around it do not count`() {
        assertNull(tooLong("  " + "a".repeat(50) + "  ", 50))
        assertEquals("At most 50 characters", tooLong("a".repeat(51), 50))
    }

    @Test
    fun `a YouTube link gives its picture and another link none`() {
        val picture = "https://i.ytimg.com/vi/abcdefghijk/hqdefault.jpg"
        assertEquals(picture, youTubeThumbnail("https://www.youtube.com/watch?v=abcdefghijk"))
        assertEquals(picture, youTubeThumbnail("https://youtu.be/abcdefghijk"))
        assertNull(youTubeThumbnail("https://www.laliga.com/en-GB/video/1"))
        assertNull(youTubeThumbnail(""))
    }

    @Test
    fun `a match is named with its score when there is one`() {
        val match = MatchSummary(
            id = "m", competition = CompetitionRef("c", "La Liga"),
            homeTeam = Team("1", "Barcelona"), awayTeam = Team("2", "Girona"),
            kickoffAt = "2026-12-01T20:00:00Z", status = "FINISHED", score = Score(2, 1),
        )
        assertEquals("Barcelona 2–1 Girona", matchLabel(match))
        assertEquals("Barcelona vs Girona", matchLabel(match.copy(score = null)))
    }
}
