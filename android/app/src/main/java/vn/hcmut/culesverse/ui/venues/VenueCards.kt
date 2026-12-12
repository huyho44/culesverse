package vn.hcmut.culesverse.ui.venues

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.hcmut.culesverse.domain.model.MatchSummary
import vn.hcmut.culesverse.domain.model.RatingCount
import vn.hcmut.culesverse.domain.model.Team
import vn.hcmut.culesverse.domain.model.VenueSummary
import vn.hcmut.culesverse.domain.model.WatchParty
import vn.hcmut.culesverse.ui.common.NewsImage
import vn.hcmut.culesverse.ui.common.Pill
import vn.hcmut.culesverse.ui.common.ProgressBar
import vn.hcmut.culesverse.ui.common.Rating
import vn.hcmut.culesverse.ui.common.formatDateTime
import vn.hcmut.culesverse.ui.matches.TeamLogo
import vn.hcmut.culesverse.ui.matches.countdown
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Card
import vn.hcmut.culesverse.ui.theme.Gold
import vn.hcmut.culesverse.ui.theme.Green
import vn.hcmut.culesverse.ui.theme.Ink
import vn.hcmut.culesverse.ui.theme.Muted

/*
 * Cards of the Venues tab (change log M-09). A venue without a photo shows the club stripes:
 * NewsImage draws them under every picture, so they also cover loading and broken links.
 */

/** A crest on a white disc, so dark logos stay visible on the blue cards. */
@Composable
fun CrestDisc(team: Team, size: Dp) {
    Box(Modifier.size(size).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
        TeamLogo(team, size * 0.8f)
    }
}

/** The blue card at the top: which match, when, and how many fans meet for it in this city. */
@Composable
fun MatchCard(match: MatchSummary, label: String, summary: String?, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Blue).clickable(onClick = onClick).padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Pill(label, Gold, Ink)
            countdown(match.kickoffAt)?.let { Text(it, color = Color.White, fontSize = 12.sp) }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            CrestDisc(match.homeTeam, 48.dp)
            Column(Modifier.weight(1f).padding(horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    matchName(match), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                Text(formatDateTime(match.kickoffAt), color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
            }
            CrestDisc(match.awayTeam, 48.dp)
        }
        if (summary != null) {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Groups, null, tint = Gold, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(summary, color = Color.White, fontSize = 13.sp)
            }
        }
    }
}

/** One card of the swipeable row. Every text is one line, so all cards have the same height. */
@Composable
fun PartyCard(party: WatchParty, distanceKm: Double?, onClick: () -> Unit) {
    Column(Modifier.width(250.dp).clip(RoundedCornerShape(12.dp)).background(Card).clickable(onClick = onClick)) {
        NewsImage(party.venue.imageUrl, Modifier.fillMaxWidth().height(96.dp))
        Column(Modifier.padding(12.dp)) {
            OneLine(party.title, Ink, 15, FontWeight.Bold)
            OneLine(matchName(party.match), Ink, 13)
            OneLine(placeLine(party.venue.name, party.venue.area, distanceKm), Muted, 12)
            OneLine(formatDateTime(party.startsAt), Muted, 12)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pill("${party.attendeeCount} GOING", Gold, Ink)
                party.capacity?.let {
                    Spacer(Modifier.width(8.dp))
                    Text("Capacity $it", color = Muted, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun OneLine(text: String, color: Color, size: Int, weight: FontWeight = FontWeight.Normal) {
    Text(text, color = color, fontSize = size.sp, fontWeight = weight, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** Photo, name, "District 1 · 0.8 km", rating, and whether it shows the match of the card above. */
@Composable
fun VenueRow(venue: VenueSummary, match: MatchSummary?, distanceKm: Double?, onClick: () -> Unit) {
    val photoWidth = 92.dp
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Card).clickable(onClick = onClick)) {
        // matchParentSize: the text alone decides the height of the card and the photo fills it,
        // whatever the shape of the picture.
        Box(Modifier.matchParentSize()) {
            NewsImage(venue.imageUrl, Modifier.width(photoWidth).fillMaxHeight(), stripes = 5)
        }
        Column(Modifier.fillMaxWidth().padding(start = photoWidth + 14.dp, end = 14.dp, top = 10.dp, bottom = 10.dp)) {
            Text(venue.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val place = placeLine(venue.area, null, distanceKm)
            if (place.isNotEmpty()) Text(place, color = Muted, fontSize = 13.sp)
            Rating(venue.avgRating, venue.reviewCount)
            Text(
                screeningLabel(venue, match),
                color = if (venue.nextScreening != null || venue.screensSelectedMatch) Green else Muted,
                fontSize = 13.sp,
                fontWeight = if (showsMatch(venue, match)) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** "Blaugrana Corner · District 1 · 0.8 km" without the missing parts. */
private fun placeLine(first: String?, second: String?, distanceKm: Double?): String =
    listOfNotNull(first, second, distanceKm?.let { "%.1f km".format(it) }).joinToString(" · ")

/** The average next to one bar per star rating (FR-14, A-14). */
@Composable
fun RatingBreakdown(average: Double, reviewCount: Int, counts: List<RatingCount>) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.width(88.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("%.1f".format(average), fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Text(if (reviewCount == 1) "1 review" else "$reviewCount reviews", color = Muted, fontSize = 12.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            counts.forEach { c ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${c.rating}", color = Muted, fontSize = 12.sp, modifier = Modifier.width(12.dp))
                    Icon(Icons.Filled.Star, "stars", tint = Gold, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(6.dp))
                    ProgressBar(if (reviewCount == 0) 0f else c.count / reviewCount.toFloat(), Blue, Modifier.weight(1f))
                    Text("${c.count}", color = Muted, fontSize = 12.sp, textAlign = TextAlign.End, modifier = Modifier.width(32.dp))
                }
            }
        }
    }
}
