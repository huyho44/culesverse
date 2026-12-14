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

/** FR-25, FR-27: the rules of the history, highlight, story, poll and quiz forms. */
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
    @Test
    fun `a poll needs two different options and empty boxes are left out`() {
        assertEquals("Write at least two options", pollOptionsError(listOf("Lamine", "  ")))
        assertEquals("Two options are the same", pollOptionsError(listOf("Pedri", " Pedri ")))
        assertEquals("At most 10 options", pollOptionsError((1..11).map { "Option $it" }))
        assertEquals("An option has more than 150 characters", pollOptionsError(listOf("a".repeat(151), "b")))
        assertNull(pollOptionsError(listOf("Lamine", "", "Pedri")))
    }

    @Test
    fun `a quiz question needs two answers and the right one among them`() {
        assertEquals("Write at least two answers", quizOptionsError(listOf("Gamper", "", ""), 0))
        assertEquals("Choose the correct answer", quizOptionsError(listOf("Gamper", "Cruyff", ""), 2))
        assertNull(quizOptionsError(listOf("Gamper", "", "Cruyff"), 2))
    }

    @Test
    fun `quiz answers are sent without empty boxes and with one correct`() {
        val sent = quizOptions(listOf(" Gamper ", "", "Cruyff"), 2)
        assertEquals(listOf("Gamper", "Cruyff"), sent.map { it.label })
        assertEquals(listOf(false, true), sent.map { it.isCorrect })
    }

    @Test
    fun `a story day must be a real day and says when fans see it`() {
        assertTrue(isDay("2026-12-02"))
        assertFalse(isDay(""))
        val today = java.time.LocalDate.parse("2026-12-14")
        assertEquals("Today", storyDayLabel("2026-12-14", "PUBLISHED", today))
        assertEquals("Scheduled", storyDayLabel("2026-12-20", "PUBLISHED", today))
        assertEquals("Future day", storyDayLabel("2026-12-20", "DRAFT", today))
        assertNull(storyDayLabel("2026-12-01", "PUBLISHED", today))
    }

    @Test
    fun `automatic polls are labelled`() {
        assertEquals("Automatic · prediction", pollKindLabel("MATCH_PREDICTION"))
        assertNull(pollKindLabel("MANUAL"))
    }
    @Test
    fun `a scheduled time is written in Vietnam time`() {
        assertEquals("2026-12-15T01:00:00Z", parseVietnamTime("2026-12-15 08:00").toString())
        assertNull(parseVietnamTime("15/12/2026 8h"))
        assertEquals("2026-12-15 08:00", vietnamTimeText("2026-12-15T01:00:00Z"))
        assertEquals("", vietnamTimeText(null))
    }

    @Test
    fun `an unchanged or empty time keeps the stored one to the second`() {
        val stored = "2026-12-01T10:15:42.123Z"
        assertEquals(stored, scheduledPublishedAt("", stored))
        assertEquals(stored, scheduledPublishedAt(vietnamTimeText(stored), stored))
        assertEquals("2026-12-20T11:00:00Z", scheduledPublishedAt("2026-12-20 18:00", stored))
        assertNull(scheduledPublishedAt("", null))
    }

    @Test
    fun `only a published article with a later time is scheduled`() {
        val now = java.time.Instant.parse("2026-12-14T00:00:00Z")
        val later = vn.hcmut.culesverse.domain.model.NewsItem(id = "1", title = "t", publishedAt = "2026-12-15T00:00:00Z", status = "PUBLISHED")
        assertTrue(isScheduled(later, now))
        assertFalse(isScheduled(later.copy(status = "DRAFT"), now))
        assertFalse(isScheduled(later.copy(publishedAt = "2026-12-13T00:00:00Z"), now))
    }

    @Test
    fun `a bulk action publishes drafts and withdraws published items and reports failures`() {
        assertEquals("WITHDRAWN" to "Withdraw", bulkTarget("PUBLISHED"))
        assertEquals("PUBLISHED" to "Publish", bulkTarget("DRAFT"))
        assertEquals("3 published", bulkMessage(3, 0, "PUBLISHED"))
        assertEquals("2 withdrawn, 1 failed (still selected)", bulkMessage(2, 1, "WITHDRAWN"))
    }
    @Test
    fun `the dashboard says which questions the daily quiz is missing`() {
        assertNull(quizShortage(mapOf("EASY" to 2, "MEDIUM" to 5, "HARD" to 1)))
        assertEquals("Add easy and hard questions", quizShortage(mapOf("EASY" to 1, "MEDIUM" to 2)))
        assertEquals("No drafts", draftsText(0))
        assertEquals("1 draft", draftsText(1))
    }

    @Test
    fun `an audit entry reads as a sentence`() {
        fun entry(action: String, type: String) = vn.hcmut.culesverse.domain.model.AuditEntry(
            id = "1", area = "ADMIN", action = action, targetType = type, createdAt = "2026-12-14T00:00:00Z",
            actor = vn.hcmut.culesverse.domain.model.AuditActor("a", "Xavi", "ADMIN"),
        )
        assertEquals("published an article", auditActionText(entry("PUBLISHED", "news")))
        assertEquals("ran the standings sync", auditActionText(entry("SYNC_STANDINGS", "sync")))
        assertEquals("made an account moderator", auditActionText(entry("ROLE_MODERATOR", "users")))
        assertEquals("suspended an account", auditActionText(entry("SUSPENDED", "users")))
        assertEquals("turned off a quiz question", auditActionText(entry("DEACTIVATED", "quiz-questions")))
    }
}
