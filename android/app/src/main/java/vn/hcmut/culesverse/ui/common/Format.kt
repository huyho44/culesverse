package vn.hcmut.culesverse.ui.common

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

// NFR-04: the API sends instants in UTC (ISO 8601). They are shown in the device's time zone, read at
// each call (the user may change it), with a label such as "GMT+7" computed for that instant, so
// daylight-saving time is right too. [zone] is a parameter only so tests can try other zones.
private fun pattern(p: String) = DateTimeFormatter.ofPattern(p, Locale.ENGLISH)
private fun deviceZone(): ZoneId = ZoneId.systemDefault()

private fun parse(iso: String?): Instant? = iso?.let { runCatching { Instant.parse(it) }.getOrNull() }

/** "21:00" (use next to [zoneLabel], or use [formatTimeWithZone]) */
fun formatTime(iso: String?, zone: ZoneId = deviceZone()): String =
    parse(iso)?.atZone(zone)?.format(pattern("HH:mm")) ?: "--:--"

/** "21:00 GMT+7" */
fun formatTimeWithZone(iso: String?, zone: ZoneId = deviceZone()): String =
    parse(iso)?.atZone(zone)?.format(pattern("HH:mm O")) ?: "Time unavailable"

/** "GMT+7", "GMT+5:30", "GMT" — the offset of the device zone at that instant ("O" pattern). */
fun zoneLabel(iso: String?, zone: ZoneId = deviceZone()): String =
    (parse(iso) ?: Instant.now()).atZone(zone).format(pattern("O"))

/** "Sat 8 Nov" */
fun formatDay(iso: String?, zone: ZoneId = deviceZone()): String =
    parse(iso)?.atZone(zone)?.format(pattern("EEE d MMM")) ?: "Date unavailable"

/** "Sat 8 Nov, 21:00 GMT+7" */
fun formatDateTime(iso: String?, zone: ZoneId = deviceZone()): String =
    parse(iso)?.atZone(zone)?.format(pattern("EEE d MMM, HH:mm O")) ?: "Date unavailable"

/** "5 Nov 2026" from a timestamp or a "YYYY-MM-DD" date. */
fun formatDate(value: String?, zone: ZoneId = deviceZone()): String {
    if (value == null) return "Date unavailable"
    parse(value)?.let { return it.atZone(zone).format(pattern("d MMM yyyy")) }
    return runCatching { LocalDate.parse(value.take(10)).format(pattern("d MMM yyyy")) }.getOrDefault(value)
}

/** "Dec 2026" */
fun formatMonth(iso: String?, zone: ZoneId = deviceZone()): String? = parse(iso)?.atZone(zone)?.format(pattern("MMM yyyy"))

/** "12 min ago", "3 h ago", "2 d ago", then the date. */
fun formatRelative(iso: String?): String {
    val t = parse(iso) ?: return "Date unavailable"
    val minutes = ChronoUnit.MINUTES.between(t, Instant.now())
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "$minutes min ago"
        minutes < 24 * 60 -> "${minutes / 60} h ago"
        minutes < 7 * 24 * 60 -> "${minutes / (24 * 60)} d ago"
        else -> formatDate(iso)
    }
}

/** Same as above for an epoch-millisecond time, e.g. when cached data was saved. */
fun formatRelative(epochMs: Long): String = formatRelative(Instant.ofEpochMilli(epochMs).toString())

/** POSSESSION -> Possession, SHOTS_ON_TARGET -> Shots on target. */
fun humanize(code: String): String = code.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
