package vn.hcmut.culesverse.ui.venues

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import vn.hcmut.culesverse.domain.model.MatchSummary
import vn.hcmut.culesverse.domain.model.VenueSummary
import vn.hcmut.culesverse.domain.model.WatchParty
import vn.hcmut.culesverse.ui.common.formatDateTime
import vn.hcmut.culesverse.ui.common.formatDay

/*
 * Rules of the Venues tab (change log M-09) as pure functions, unit tested in VenueFeedTest:
 * the order of the list, the labels, and the texts handed to the maps, calendar and share apps.
 */

/**
 * Venues showing the selected match always come first (FR-10); inside each group the nearest comes
 * first when the distance is known, otherwise the server's order is kept (sortedWith is stable).
 */
fun orderVenues(venues: List<VenueSummary>, distanceKm: ((VenueSummary) -> Double)?): List<VenueSummary> {
    val matchFirst = compareByDescending<VenueSummary> { it.screensSelectedMatch }
    return venues.sortedWith(if (distanceKm == null) matchFirst else matchFirst.thenBy(distanceKm))
}

/** True when [venue] has a watch party for [match] (the match card at the top of the tab). */
fun showsMatch(venue: VenueSummary, match: MatchSummary?): Boolean =
    venue.screensSelectedMatch || (match != null && venue.nextScreening?.matchId == match.id)

/** "Showing Barça vs Inter", "Screening Tue 15 Dec", or "No watch party yet". */
fun screeningLabel(venue: VenueSummary, match: MatchSummary?, zone: ZoneId = ZoneId.systemDefault()): String {
    if (match != null && showsMatch(venue, match)) return "Showing ${matchName(match)}"
    return venue.nextScreening?.let { "Screening ${formatDay(it.startsAt, zone)}" } ?: "No watch party yet"
}

fun matchName(m: MatchSummary): String = "${m.homeTeam.name} vs ${m.awayTeam.name}"

/** "2 watch parties in Hanoi · 60 fans going" for one match, or "No watch party in Hanoi yet". */
fun partySummary(parties: List<WatchParty>, matchId: String, city: String): String {
    val forMatch = parties.filter { it.match.id == matchId }
    if (forMatch.isEmpty()) return "No watch party in $city yet"
    val fans = forMatch.sumOf { it.attendeeCount }
    val count = if (forMatch.size == 1) "1 watch party" else "${forMatch.size} watch parties"
    return "$count in $city · " + if (fans == 1) "1 fan going" else "$fans fans going"
}

/** "30 min before kick-off", "1 h 30 min before kick-off", "At kick-off"; null when the party starts later. */
fun beforeKickoff(startsAt: String, kickoffAt: String): String? {
    val start = parseInstant(startsAt) ?: return null
    val kickoff = parseInstant(kickoffAt) ?: return null
    val minutes = Duration.between(start, kickoff).toMinutes()
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        minutes < 0 -> null
        minutes == 0L -> "At kick-off"
        hours == 0L -> "$minutes min before kick-off"
        rest == 0L -> "$hours h before kick-off"
        else -> "$hours h $rest min before kick-off"
    }
}

/** The calendar event of a watch party, as start and end instants. */
data class EventTime(val start: Instant, val end: Instant)

/**
 * The database has no end time for a watch party, so the event ends two hours after kick-off
 * (a match with half-time and stoppages), or two hours after the party starts if that is later.
 */
fun eventTime(party: WatchParty): EventTime? {
    val start = parseInstant(party.startsAt) ?: return null
    val kickoff = parseInstant(party.match.kickoffAt) ?: start
    return EventTime(start, maxOf(start, kickoff).plus(Duration.ofHours(2)))
}

/**
 * Google Maps link that opens the route to the venue (FR-11). Without an origin, Maps starts from
 * the user's position itself, so the app never sends that position anywhere (NFR-07). On a phone
 * without Google Maps the same link opens in the browser. Locale.US: the decimal mark must be a dot.
 */
fun directionsUrl(latitude: Double, longitude: Double): String =
    "https://www.google.com/maps/dir/?api=1&destination=%.6f,%.6f".format(Locale.US, latitude, longitude)

/** "Blaugrana Corner, 12 Nguyen Hue, District 1": where the party is, without missing parts. */
fun partyAddress(party: WatchParty): String =
    listOfNotNull(party.venue.name, party.venue.address, party.venue.area ?: party.venue.city).joinToString(", ")

/** The message sent to friends: match, party, place, start time with its time zone, and the route. */
fun shareText(party: WatchParty, zone: ZoneId = ZoneId.systemDefault()): String {
    val lat = party.venue.latitude
    val lng = party.venue.longitude
    return listOfNotNull(
        "Watch ${matchName(party.match)} with other culés!",
        party.title,
        partyAddress(party),
        "Starts ${formatDateTime(party.startsAt, zone)}",
        if (lat != null && lng != null) "Directions: ${directionsUrl(lat, lng)}" else null,
    ).joinToString("\n")
}

private fun parseInstant(iso: String): Instant? = runCatching { Instant.parse(iso) }.getOrNull()
