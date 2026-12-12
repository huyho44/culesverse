package vn.hcmut.culesverse.ui.club

import java.time.LocalDate
import java.time.Period
import java.util.Locale
import vn.hcmut.culesverse.ui.common.formatDate

/**
 * Text for the Club tab (A-11), kept apart from the composables so it can be unit tested
 * (ClubFormatTest). A missing number is shown as "–", never as 0 (FR-06).
 */

const val MISSING = "–"

/** The four positions in squad order, with their singular and plural names. */
val POSITIONS = listOf(
    Triple("GOALKEEPER", "Goalkeeper", "Goalkeepers"),
    Triple("DEFENDER", "Defender", "Defenders"),
    Triple("MIDFIELDER", "Midfielder", "Midfielders"),
    Triple("ATTACKER", "Attacker", "Attackers"),
)

fun positionLabel(position: String?, plural: Boolean = false): String =
    POSITIONS.firstOrNull { it.first == position }?.let { if (plural) it.third else it.second } ?: "Other"

/** 55926 -> "55,926"; null -> "–". */
fun formatCount(value: Int?): String = value?.let { String.format(Locale.US, "%,d", it) } ?: MISSING

/** 7.25 -> "7.25", 8.0 -> "8.00"; null -> "–". */
fun formatRating(value: Double?): String = value?.let { String.format(Locale.US, "%.2f", it) } ?: MISSING

/** The season leaders' metrics, in chip order: API key -> chip label. */
val LEADER_METRICS = listOf(
    "goals" to "Goals",
    "assists" to "Assists",
    "appearances" to "Matches",
    "minutes" to "Minutes",
    "rating" to "Rating",
)

/** A leader's value as shown at the end of its bar: ratings with 2 decimals, counts whole. */
fun formatLeaderValue(metric: String, value: Double): String =
    if (metric == "rating") formatRating(value) else formatCount(value.toInt())

/** "2026" -> "2026/27": API-Football names a season by the year it starts. */
fun seasonLabel(season: Int): String = "$season/" + ((season + 1) % 100).toString().padStart(2, '0')

/** How long the coach has been in charge: "2 years 7 months", "5 months"; null if unknown. */
fun spellLength(since: String?, today: LocalDate = LocalDate.now()): String? {
    val start = since?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
    if (start.isAfter(today)) return null
    val p = Period.between(start, today)
    val years = if (p.years > 0) "${p.years} year${if (p.years == 1) "" else "s"}" else null
    val months = if (p.months > 0 || years == null) "${p.months} month${if (p.months == 1) "" else "s"}" else null
    return listOfNotNull(years, months).joinToString(" ")
}

/** "Loan", "€ 20M"... or "Undisclosed" when the provider does not know the fee or type. */
fun transferType(type: String?): String = type ?: "Undisclosed"

/**
 * Width share of each part of the squad-by-position bar. Parts at 0 get 0; when the
 * whole is 0 every part gets 0 (nothing is drawn).
 */
fun shares(counts: List<Int>): List<Float> {
    val total = counts.sum()
    return counts.map { if (total == 0) 0f else it.toFloat() / total }
}

/** Full years from a "YYYY-MM-DD" birth date to [today]; null if unknown or unreadable. */
fun ageOn(birthDate: String?, today: LocalDate = LocalDate.now()): Int? {
    val born = birthDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
    return Period.between(born, today).years.takeIf { it >= 0 }
}

/** "19 apps · 15 G · 15 A" under a squad card; parts without a number (or at 0) are left out. */
fun squadLine(appearances: Int?, goals: Int?, assists: Int?): String =
    listOfNotNull(
        appearances?.takeIf { it > 0 }?.let { if (it == 1) "1 app" else "$it apps" },
        goals?.takeIf { it > 0 }?.let { "$it G" },
        assists?.takeIf { it > 0 }?.let { "$it A" },
    ).joinToString(" · ").ifEmpty { "No matches yet" }

/** The year in the coloured label of a history entry: "1992", or the first year of "1973–1978". */
fun historyYear(eventDate: String?, periodLabel: String?): String =
    eventDate?.take(4) ?: periodLabel?.let { Regex("\\d{4}").find(it)?.value } ?: "—"

/** FR-02 "date or period when supplied": "20 May 1992", else "1973–1978"; null when neither is known. */
fun historyWhen(eventDate: String?, periodLabel: String?): String? = eventDate?.let { formatDate(it) } ?: periodLabel
