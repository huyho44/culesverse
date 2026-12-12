package vn.hcmut.culesverse.ui.matches

import java.net.URI
import java.time.Duration
import java.time.Instant
import java.util.Locale
import vn.hcmut.culesverse.domain.model.GoalLine
import vn.hcmut.culesverse.domain.model.Highlight
import vn.hcmut.culesverse.domain.model.LineupPlayer
import vn.hcmut.culesverse.domain.model.MatchEvent
import vn.hcmut.culesverse.domain.model.MatchSummary
import vn.hcmut.culesverse.domain.model.Meeting
import vn.hcmut.culesverse.domain.model.Score

/*
 * Matches tab and match page (change log M-07): what the cards, the header and the tabs print.
 * Pure functions, no Compose, so they are unit tested in MatchFormatTest.
 * A value the provider did not supply is "–", never 0 (FR-06).
 */

const val MISSING = "–"

/** "67′", "45+2′" (the prime sign, as on TV graphics). */
fun minuteLabel(minute: Int, extra: Int? = null): String =
    if (extra != null && extra > 0) "$minute+$extra′" else "$minute′"

/** "3 – 1": the score with an en dash; null when no score was supplied (never "0 – 0"). */
fun scoreLabel(score: Score?): String? = score?.let { "${it.home} – ${it.away}" }

/** The phases in which the clock is running: the red dot pulses next to the minute. */
private val RUNNING = setOf("FIRST_HALF", "SECOND_HALF", "EXTRA_TIME", "PENALTIES")

/** True while the match is being played (not at half-time, a break or a suspension). */
fun isClockRunning(m: MatchSummary): Boolean =
    m.status == "LIVE" && (m.phase == null || m.phase in RUNNING)

/**
 * The short state under the score on a match card: "67′" (with the red dot), "HT", "FT"...
 * Null for a match that has not started: the card shows its kick-off time instead.
 */
fun cardStatus(m: MatchSummary): String? = when (m.status) {
    "LIVE" -> when (m.phase) {
        "HALF_TIME" -> "HT"
        "BREAK_TIME" -> "Break"
        "SUSPENDED" -> "Suspended"
        "PENALTIES" -> "Penalties"
        else -> m.liveMinute?.let { minuteLabel(it.elapsed, it.extra) } ?: "Live"
    }
    "FINISHED" -> when (m.phase) {
        "AFTER_EXTRA_TIME" -> "AET"
        "AFTER_PENALTIES" -> m.penalties?.let { "Pens ${it.home}–${it.away}" } ?: "Pens"
        else -> "FT"
    }
    "POSTPONED" -> "Postponed"
    "CANCELLED" -> "Cancelled"
    else -> null
}

/** The longer state under the score in the match header: "67′", "Half-time", "Full-time"... */
fun headerStatus(m: MatchSummary): String? = when (m.status) {
    "LIVE" -> when (m.phase) {
        "HALF_TIME" -> "Half-time"
        "BREAK_TIME" -> "Break before extra time"
        "SUSPENDED" -> "Suspended"
        "PENALTIES" -> "Penalty shoot-out"
        else -> m.liveMinute?.let { minuteLabel(it.elapsed, it.extra) } ?: "Live"
    }
    "FINISHED" -> when (m.phase) {
        "AFTER_EXTRA_TIME" -> "After extra time"
        "AFTER_PENALTIES" -> m.penalties?.let { "Penalties ${it.home}–${it.away}" } ?: "After penalties"
        else -> "Full-time"
    }
    "POSTPONED" -> "Postponed"
    "CANCELLED" -> "Cancelled"
    else -> null
}

/** "Kick-off in 2 d 4 h", "in 3 h 20 min", "in 5 min"; null once kick-off has passed. */
fun countdown(kickoffAt: String, now: Instant = Instant.now()): String? {
    val kickoff = runCatching { Instant.parse(kickoffAt) }.getOrNull() ?: return null
    val left = Duration.between(now, kickoff)
    if (left.isNegative || left.isZero) return null
    val days = left.toDays()
    val hours = left.toHours() % 24
    val minutes = left.toMinutes() % 60
    return "Kick-off in " + when {
        days > 0 -> "$days d $hours h"
        hours > 0 -> "$hours h $minutes min"
        else -> "${minutes.coerceAtLeast(1)} min"
    }
}

/** Live polling (30 s): while the match is live, or from just before kick-off until the sync notices it started. */
fun shouldPoll(m: MatchSummary, now: Instant = Instant.now()): Boolean {
    if (m.status == "LIVE") return true
    if (m.status != "SCHEDULED") return false
    val kickoff = runCatching { Instant.parse(m.kickoffAt) }.getOrNull() ?: return false
    return !now.isBefore(kickoff.minusSeconds(5 * 60)) && !now.isAfter(kickoff.plusSeconds(3 * 60 * 60))
}

/** "Raphinha 27′ (P)", "Koundé 64′ (OG)" for the scorers under each team in the header. */
fun goalText(g: GoalLine): String {
    val mark = when (g.type) {
        "PENALTY_GOAL" -> " (P)"
        "OWN_GOAL" -> " (OG)"
        else -> ""
    }
    return "${g.playerName ?: "Unknown"} ${minuteLabel(g.minute, g.extraMinute)}$mark"
}

/** Goals and red cards: the moments shown on the Overview tab. */
fun keyMoments(events: List<MatchEvent>): List<MatchEvent> =
    events.filter { it.type in setOf("GOAL", "PENALTY_GOAL", "OWN_GOAL", "RED_CARD") }

/** What an event says besides its player: "Assist: Pedri" -> "Assist Pedri"; for a substitution, who came on. */
fun eventDetail(e: MatchEvent): String? {
    val d = e.detail ?: return null
    return when {
        e.type == "SUBSTITUTION" -> null // shown as "on / off" by [substitution]
        d.startsWith("Assist: ") -> "Assist: " + d.removePrefix("Assist: ")
        e.type in setOf("YELLOW_CARD", "RED_CARD", "GOAL", "PENALTY_GOAL", "OWN_GOAL") -> null // "Yellow Card", "Normal Goal"
        else -> d
    }
}

/** A substitution as (player coming on, player going off); the provider puts the one going off in playerName. */
fun substitution(e: MatchEvent): Pair<String?, String?> {
    val on = e.detail?.takeIf { it.startsWith("On: ") }?.removePrefix("On: ")
    return on to e.playerName
}

fun eventLabel(type: String): String = when (type) {
    "GOAL" -> "Goal"
    "PENALTY_GOAL" -> "Penalty goal"
    "OWN_GOAL" -> "Own goal"
    "YELLOW_CARD" -> "Yellow card"
    "RED_CARD" -> "Red card"
    "SUBSTITUTION" -> "Substitution"
    "VAR" -> "VAR"
    else -> type.lowercase().replaceFirstChar { it.uppercase() }
}

// ---------- statistics ----------

/** The four statistics on the Overview tab, in this order (the Stats tab shows them all). */
val OVERVIEW_STATS = listOf("POSSESSION", "SHOTS", "SHOTS_ON_TARGET", "CORNERS")

fun statLabel(type: String): String = when (type) {
    "POSSESSION" -> "Possession"
    "SHOTS" -> "Total shots"
    "SHOTS_ON_TARGET" -> "Shots on target"
    "CORNERS" -> "Corners"
    "FOULS" -> "Fouls"
    "OFFSIDES" -> "Offsides"
    "YELLOW_CARDS" -> "Yellow cards"
    "RED_CARDS" -> "Red cards"
    "PASS_ACCURACY" -> "Pass accuracy"
    "EXPECTED_GOALS" -> "Expected goals (xG)"
    else -> type.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
}

/** "64%", "1.85", "7"; "–" when not supplied. */
fun statValue(type: String, value: Double?): String {
    if (value == null) return MISSING
    val number = if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.2f", value)
    return if (type == "POSSESSION" || type == "PASS_ACCURACY") "$number%" else number
}

/**
 * Lengths of the two comparison bars (0..1 of half the width), on one scale: the larger value
 * fills its half. A value not supplied gets no bar (null), a real 0 an empty one.
 */
fun barFractions(home: Double?, away: Double?): Pair<Float?, Float?> {
    val max = maxOf(home ?: 0.0, away ?: 0.0)
    fun of(v: Double?) = v?.let { if (max > 0) (it / max).toFloat() else 0f }
    return of(home) to of(away)
}

// ---------- lineup pitch ----------

/** A starter's place: row 1 = goalkeeper, column 1 = the team's left. Null when missing or unreadable. */
fun parseGrid(grid: String?): Pair<Int, Int>? {
    val parts = grid?.split(':') ?: return null
    if (parts.size != 2) return null
    val row = parts[0].toIntOrNull() ?: return null
    val col = parts[1].toIntOrNull() ?: return null
    return if (row >= 1 && col >= 1) row to col else null
}

/**
 * The starters in rows from the goalkeeper forwards, each row from the team's left to its right.
 * Null when a starter has no readable place: the app then lists the players instead of drawing them.
 */
fun pitchRows(starters: List<LineupPlayer>): List<List<LineupPlayer>>? {
    if (starters.isEmpty()) return null
    val placed = starters.map { p -> (parseGrid(p.grid) ?: return null) to p }
    return placed.groupBy { it.first.first }
        .toSortedMap()
        .values
        .map { row -> row.sortedBy { it.first.second }.map { it.second } }
}

/**
 * The short name under a player on the pitch: "J. Koundé" -> "Koundé", "Lamine Yamal" -> "Yamal",
 * "Pau Cubarsí Paredes" -> "Cubarsí Paredes", "Pedri" -> "Pedri".
 */
fun pitchName(name: String): String {
    val trimmed = name.trim()
    val dot = trimmed.indexOf(". ")
    if (dot in 1..3) return trimmed.substring(dot + 2)
    val words = trimmed.split(Regex("\\s+"))
    return when (words.size) {
        1 -> trimmed
        2 -> words[1]
        else -> words.drop(1).joinToString(" ")
    }
}

// ---------- head to head ----------

/** "W", "D" or "L" for [teamId] in an earlier meeting (a shoot-out counts as a draw). */
fun resultFor(m: Meeting, teamId: String): String {
    val diff = m.score.home - m.score.away
    val forHome = m.homeTeam.id == teamId
    return when {
        diff == 0 -> "D"
        (diff > 0) == forHome -> "W"
        else -> "L"
    }
}

// ---------- highlights (FR-07, M-11) ----------

private val VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")

/**
 * The video id of a YouTube link (watch?v=, youtu.be/, /embed/, /shorts/, /live/); null for any
 * other link. The id is put into the player's page, so only the 11 characters of an id pass.
 */
fun youTubeVideoId(url: String): String? {
    val link = runCatching { URI(url.trim()) }.getOrNull() ?: return null
    if (link.scheme != "https") return null
    val path = link.path.orEmpty().split("/").filter { it.isNotEmpty() }
    val id = when (link.host?.lowercase()?.removePrefix("www.")?.removePrefix("m.")) {
        "youtu.be" -> path.firstOrNull()
        "youtube.com", "youtube-nocookie.com" ->
            if (path.firstOrNull() == "watch") {
                link.rawQuery.orEmpty().split("&").firstOrNull { it.startsWith("v=") }?.removePrefix("v=")
            } else {
                path.getOrNull(1)?.takeIf { path[0] in setOf("embed", "shorts", "live") }
            }
        else -> null
    }
    return id?.takeIf { VIDEO_ID.matches(it) }
}

/** The video the app plays itself; null = open the link at its source. */
fun inAppVideoId(h: Highlight): String? = if (h.playableInApp) youTubeVideoId(h.videoUrl) else null

/** "3:08"; null when the length was not supplied. */
fun durationLabel(seconds: Int?): String? = seconds?.let { "%d:%02d".format(Locale.ROOT, it / 60, it % 60) }
