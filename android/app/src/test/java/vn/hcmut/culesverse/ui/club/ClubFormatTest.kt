package vn.hcmut.culesverse.ui.club

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A-11 Club tab: what the charts and cards print. A missing number is "–", never 0 (FR-06). */
class ClubFormatTest {
    private val today = LocalDate.of(2026, 12, 5)

    @Test
    fun missingNumbersAreADashNotZero() {
        assertEquals("–", formatCount(null))
        assertEquals("–", formatRating(null))
        assertEquals("0", formatCount(0))
        assertEquals("55,926", formatCount(55926))
        assertEquals("7.25", formatRating(7.25))
        assertEquals("8.00", formatRating(8.0))
    }

    @Test
    fun leaderValuesKeepDecimalsOnlyForTheRating() {
        assertEquals("27", formatLeaderValue("goals", 27.0))
        assertEquals("1,665", formatLeaderValue("minutes", 1665.0))
        assertEquals("8.36", formatLeaderValue("rating", 8.36))
    }

    @Test
    fun seasonIsNamedByBothYears() {
        assertEquals("2026/27", seasonLabel(2026))
        assertEquals("2099/00", seasonLabel(2099))
        assertEquals("2008/09", seasonLabel(2008))
    }

    @Test
    fun coachSpellInYearsAndMonths() {
        assertEquals("2 years 7 months", spellLength("2024-05-01", today))
        assertEquals("1 year", spellLength("2025-12-01", today))
        assertEquals("0 months", spellLength("2026-11-20", today))
        assertNull(spellLength(null, today))
        assertNull(spellLength("2027-01-01", today)) // not started yet
        assertNull(spellLength("soon", today))
    }

    @Test
    fun ageCountsFullYears() {
        assertEquals(61, ageOn("1965-02-24", today))
        assertEquals(19, ageOn("2007-07-13", today))
        assertEquals(23, ageOn("2002-12-06", today)) // birthday tomorrow
        assertNull(ageOn(null, today))
    }

    @Test
    fun positionsAndTransferTypes() {
        assertEquals("Goalkeepers", positionLabel("GOALKEEPER", plural = true))
        assertEquals("Attacker", positionLabel("ATTACKER"))
        assertEquals("Other", positionLabel(null))
        assertEquals("Undisclosed", transferType(null))
        assertEquals("€ 20M", transferType("€ 20M"))
    }

    @Test
    fun positionBarSharesAddUpAndEmptyDrawsNothing() {
        assertEquals(listOf(0.25f, 0.75f), shares(listOf(1, 3)))
        assertEquals(listOf(0f, 0f), shares(listOf(0, 0)))
    }

    @Test
    fun squadCardLine() {
        assertEquals("19 apps · 15 G · 15 A", squadLine(19, 15, 15))
        assertEquals("12 apps", squadLine(12, 0, null))
        assertEquals("No matches yet", squadLine(null, null, null))
        assertEquals("1 app · 1 G", squadLine(1, 1, 0))
        assertEquals("No matches yet", squadLine(0, 0, 0))
    }

    @Test
    fun historyShowsTheYearAndTheDateOrPeriod() {
        assertEquals("1992", historyYear("1992-05-20", "1992"))
        assertEquals("20 May 1992", historyWhen("1992-05-20", "1992"))
        assertEquals("1973", historyYear(null, "1973–1978, coach 1988–1996"))
        assertEquals("1973–1978, coach 1988–1996", historyWhen(null, "1973–1978, coach 1988–1996"))
        assertEquals("—", historyYear(null, null))
        assertNull(historyWhen(null, null))
    }
}
