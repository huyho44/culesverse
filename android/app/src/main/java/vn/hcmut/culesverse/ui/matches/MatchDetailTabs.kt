package vn.hcmut.culesverse.ui.matches

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.HeadToHead
import vn.hcmut.culesverse.domain.model.H2hSummary
import vn.hcmut.culesverse.domain.model.Highlight
import vn.hcmut.culesverse.domain.model.MatchEvent
import vn.hcmut.culesverse.domain.model.MatchSummary
import vn.hcmut.culesverse.domain.model.Meeting
import vn.hcmut.culesverse.domain.model.StatLine
import vn.hcmut.culesverse.domain.repository.MatchRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.Routes
import vn.hcmut.culesverse.ui.club.RemoteLogo
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.GoldButton
import vn.hcmut.culesverse.ui.common.LoadViewModel
import vn.hcmut.culesverse.ui.common.SectionTitle
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.formatDate
import vn.hcmut.culesverse.ui.common.formatDateTime
import vn.hcmut.culesverse.ui.common.isBarca
import vn.hcmut.culesverse.ui.community.DiscussionInline
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Card
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Green
import vn.hcmut.culesverse.ui.theme.Ink
import vn.hcmut.culesverse.ui.theme.Line
import vn.hcmut.culesverse.ui.theme.Muted

class H2hViewModel(matchId: String, repo: MatchRepository) : LoadViewModel<HeadToHead>({ repo.headToHead(matchId) })

private val YellowCard = Color(0xFFF2C200)
private val RedCard = Color(0xFFD7263D)
/** Neutral grey for draws in the H2H bar (a diverging-style midpoint: never a hue). */
private val DrawGrey = Color(0xFFB4BECB)

@Composable
private fun TabBody(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp), content = content)

/** A section's empty state inside a tab ("not available" is a normal answer, FR-06/FR-08). */
@Composable
private fun TabNotice(icon: ImageVector, title: String, text: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = Muted, modifier = Modifier.size(36.dp))
        Spacer(Modifier.height(8.dp))
        Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(text, color = Muted, fontSize = 14.sp, textAlign = TextAlign.Center)
    }
}

/** "Key moments ········ All events" */
@Composable
private fun SectionHeader(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink, modifier = Modifier.weight(1f))
        action?.let { Text("$it  ›", color = Blue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onAction).padding(4.dp)) }
    }
}

// =====================================================================
// Overview: key moments, four main stats, highlights, watch parties
// =====================================================================

@Composable
fun OverviewTab(data: MatchData, onOpen: (MatchTab) -> Unit) {
    val m = data.match
    val nav = LocalNav.current
    val uri = LocalUriHandler.current
    TabBody {
        if (m.status != "LIVE" && m.status != "FINISHED") MatchInfo(m)
        if (data.events.available) {
            SectionHeader("Key moments", "All events") { onOpen(MatchTab.EVENTS) }
            CardBox {
                val moments = keyMoments(data.events.events)
                if (moments.isEmpty()) Text("No goals or red cards yet.", color = Muted, fontSize = 14.sp)
                moments.forEach { TimelineRow(it) }
            }
        }
        if (data.stats.available) {
            SectionHeader("Match stats", "All stats") { onOpen(MatchTab.STATS) }
            CardBox {
                TeamsLegend(m)
                OVERVIEW_STATS.mapNotNull { t -> data.stats.statistics.find { it.type == t } }.forEach { StatCompareRow(it) }
            }
        }
        SectionHeader("Highlights")
        if (data.highlights.isEmpty()) {
            Text(
                if (m.status == "FINISHED") "No highlights published yet." else "Highlights are added after the match.",
                color = Muted, fontSize = 14.sp,
            )
        }
        data.highlights.forEach { h -> HighlightCard(h) { runCatching { uri.openUri(h.videoUrl) } } }
        SectionHeader("Watch with other fans")
        CardBox {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Groups, null, tint = Garnet, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Watch parties", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Ink)
                    Text(
                        when (m.watchPartyCount) {
                            0 -> "Find venues showing this match near you."
                            1 -> "1 watch party is showing this match."
                            else -> "${m.watchPartyCount} watch parties are showing this match."
                        },
                        color = Muted, fontSize = 13.sp,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            GoldButton("Find a watch party", { nav.navigate(Routes.venuesForMatch(m.id)) }, Modifier.fillMaxWidth(), icon = Icons.Filled.Place)
        }
    }
}

/** Before kick-off: when, where, which competition. */
@Composable
private fun MatchInfo(m: MatchSummary) {
    SectionHeader("Match info")
    CardBox {
        InfoLine(Icons.Filled.Event, formatDateTime(m.kickoffAt), countdown(m.kickoffAt))
        InfoLine(Icons.Filled.Place, m.stadium ?: "Venue to be confirmed")
        InfoLine(Icons.Filled.EmojiEvents, m.competition.name)
    }
}

@Composable
private fun InfoLine(icon: ImageVector, text: String, note: String? = null) {
    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Blue, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(text, fontSize = 14.sp, color = Ink)
            note?.let { Text(it, fontSize = 12.sp, color = Garnet, fontWeight = FontWeight.SemiBold) }
        }
    }
}

/** Thumbnail with a play mark (garnet tile when there is no thumbnail), title, "source | 3:42". */
@Composable
private fun HighlightCard(h: Highlight, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 112.dp, height = 64.dp).clip(RoundedCornerShape(8.dp)).background(Garnet), contentAlignment = Alignment.Center) {
            h.thumbnailUrl?.let { AsyncImage(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            Box(Modifier.size(32.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(24.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(h.title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val duration = h.durationSec?.let { "%d:%02d".format(it / 60, it % 60) }
            Text(listOfNotNull(h.sourceName, duration).joinToString("  |  "), color = Muted, fontSize = 12.sp)
        }
    }
}

// =====================================================================
// Key events: timeline with the home team on the left, the away team on the right
// =====================================================================

@Composable
fun EventsTab(data: MatchData) {
    val m = data.match
    TabBody {
        if (!data.events.available) {
            val upcoming = m.status == "SCHEDULED" || m.status == "POSTPONED"
            TabNotice(
                Icons.Filled.Timeline, "No events yet",
                if (upcoming) "Goals, cards and substitutions appear here once the match starts."
                else "Events were not supplied for this match.",
            )
            return@TabBody
        }
        Spacer(Modifier.height(8.dp))
        TeamsLegend(m)
        Spacer(Modifier.height(8.dp))
        val events = data.events.events
        val firstHalfPlayed = events.any { it.minute <= 45 }
        var halfTimeShown = false
        events.forEach { e ->
            if (!halfTimeShown && firstHalfPlayed && e.minute > 45) {
                PhaseMarker("Half-time")
                halfTimeShown = true
            }
            TimelineRow(e)
        }
        if (m.status == "FINISHED") PhaseMarker(headerStatus(m) ?: "Full-time", scoreLabel(m.score))
    }
}

/** "Half-time" / "Full-time 3 – 1" across the timeline. */
@Composable
private fun PhaseMarker(label: String, score: String? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(1.dp).background(Line))
        Text(
            listOfNotNull(label, score).joinToString("  "),
            color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp),
        )
        Box(Modifier.weight(1f).height(1.dp).background(Line))
    }
}

/** One event: its minute on the centre line, the details on the side of the team. */
@Composable
private fun TimelineRow(e: MatchEvent) {
    val home = e.side == "HOME"
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { if (home) EventInfo(e, towardsEnd = true) }
        Box(Modifier.width(60.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
            Box(Modifier.width(2.dp).fillMaxHeight().background(Line))
            Text(
                minuteLabel(e.minute, e.extraMinute),
                color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White)
                    .border(1.dp, Line, RoundedCornerShape(10.dp)).padding(horizontal = 6.dp, vertical = 3.dp),
            )
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) { if (!home) EventInfo(e, towardsEnd = false) }
    }
}

/** Icon next to the centre line, then the player and a second line (assist, card, who went off). */
@Composable
private fun EventInfo(e: MatchEvent, towardsEnd: Boolean) {
    val align = if (towardsEnd) Alignment.End else Alignment.Start
    val text: @Composable () -> Unit = {
        Column(horizontalAlignment = align, modifier = Modifier.padding(vertical = 8.dp)) {
            if (e.type == "SUBSTITUTION") {
                val (on, off) = substitution(e)
                SubLine(Icons.Filled.ArrowUpward, Green, on ?: "Unknown", bold = true, towardsEnd)
                off?.let { SubLine(Icons.Filled.ArrowDownward, Garnet, it, bold = false, towardsEnd) }
            } else {
                Text(e.playerName ?: eventLabel(e.type), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Ink, textAlign = if (towardsEnd) TextAlign.End else TextAlign.Start)
                // The label says what the icon shows, so the type is never told by colour alone.
                Text(eventDetail(e) ?: eventLabel(e.type), fontSize = 12.sp, color = Muted, textAlign = if (towardsEnd) TextAlign.End else TextAlign.Start)
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (towardsEnd) {
            Box(Modifier.weight(1f, fill = false)) { text() }
            Spacer(Modifier.width(8.dp))
            EventIcon(e.type)
        } else {
            EventIcon(e.type)
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f, fill = false)) { text() }
        }
    }
}

@Composable
private fun SubLine(icon: ImageVector, tint: Color, name: String, bold: Boolean, towardsEnd: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (!towardsEnd) Icon(icon, null, tint = tint, modifier = Modifier.size(14.dp))
        Text(
            name, fontSize = if (bold) 14.sp else 12.sp,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            color = if (bold) Ink else Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        if (towardsEnd) Icon(icon, null, tint = tint, modifier = Modifier.size(14.dp))
    }
}

/** Ball for goals (garnet for an own goal), yellow and red cards, swap arrows, a VAR tag. */
@Composable
private fun EventIcon(type: String) {
    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
        when (type) {
            "GOAL", "PENALTY_GOAL" -> Icon(Icons.Filled.SportsSoccer, eventLabel(type), tint = Ink, modifier = Modifier.size(20.dp))
            "OWN_GOAL" -> Icon(Icons.Filled.SportsSoccer, eventLabel(type), tint = Garnet, modifier = Modifier.size(20.dp))
            "YELLOW_CARD" -> Box(Modifier.size(width = 12.dp, height = 16.dp).clip(RoundedCornerShape(2.dp)).background(YellowCard))
            "RED_CARD" -> Box(Modifier.size(width = 12.dp, height = 16.dp).clip(RoundedCornerShape(2.dp)).background(RedCard))
            "SUBSTITUTION" -> Icon(Icons.Filled.SwapVert, eventLabel(type), tint = Blue, modifier = Modifier.size(20.dp))
            else -> Text("VAR", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.clip(RoundedCornerShape(3.dp)).background(Ink).padding(horizontal = 3.dp, vertical = 1.dp))
        }
    }
}

/** Legend for the two sides: home logo and name on the left, away on the right, each with its colour. */
@Composable
private fun TeamsLegend(m: MatchSummary) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(HomeColor))
        Spacer(Modifier.width(6.dp))
        TeamLogo(m.homeTeam, 20.dp)
        Spacer(Modifier.width(6.dp))
        Text(m.homeTeam.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(m.awayTeam.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(6.dp))
        TeamLogo(m.awayTeam, 20.dp)
        Spacer(Modifier.width(6.dp))
        Box(Modifier.size(10.dp).clip(CircleShape).background(AwayColor))
    }
}

// =====================================================================
// Stats: one comparison bar per statistic, numbers at both ends
// =====================================================================

@Composable
fun StatsTab(data: MatchData) {
    val m = data.match
    TabBody {
        if (!data.stats.available) {
            TabNotice(
                Icons.Filled.BarChart, "No statistics yet",
                if (m.status == "LIVE" || m.status == "FINISHED") "Statistics were not supplied for this match."
                else "Statistics appear once the match has started.",
            )
            return@TabBody
        }
        Spacer(Modifier.height(8.dp))
        TeamsLegend(m)
        Spacer(Modifier.height(4.dp))
        data.stats.statistics.forEach { StatCompareRow(it) }
    }
}

/**
 * "64%  Possession  36%" over a two-sided bar: the home bar grows left from the centre, the away
 * bar right, on one scale (the larger value fills its half). Rounded outer end, square base,
 * 2 dp gap at the centre. A value not supplied prints "–" and has no bar (never 0).
 */
@Composable
private fun StatCompareRow(s: StatLine) {
    val (home, away) = barFractions(s.home, s.away)
    val homeLeads = (s.home ?: -1.0) > (s.away ?: -1.0)
    val awayLeads = (s.away ?: -1.0) > (s.home ?: -1.0)
    Column(Modifier.padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(statValue(s.type, s.home), fontSize = 14.sp, color = Ink, fontWeight = if (homeLeads) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.width(64.dp))
            Text(statLabel(s.type), fontSize = 13.sp, color = Muted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Text(statValue(s.type, s.away), fontSize = 14.sp, color = Ink, fontWeight = if (awayLeads) FontWeight.Bold else FontWeight.Normal, textAlign = TextAlign.End, modifier = Modifier.width(64.dp))
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().height(8.dp)) {
            Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp)).background(Card), contentAlignment = Alignment.CenterEnd) {
                home?.let { Box(Modifier.fillMaxWidth(it).fillMaxHeight().clip(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp)).background(HomeColor)) }
            }
            Spacer(Modifier.width(2.dp))
            Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)).background(Card), contentAlignment = Alignment.CenterStart) {
                away?.let { Box(Modifier.fillMaxWidth(it).fillMaxHeight().clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)).background(AwayColor)) }
            }
        }
    }
}

// =====================================================================
// Lineup, standings, H2H, comments
// =====================================================================

@Composable
fun LineupContent(data: MatchData) {
    if (!data.lineups.available) {
        TabBody {
            TabNotice(Icons.Filled.Groups, "Lineups not published yet", "Lineups usually come out about an hour before kick-off.")
        }
        return
    }
    LineupTab(
        home = data.lineups.lineups.find { it.side == "HOME" },
        away = data.lineups.lineups.find { it.side == "AWAY" },
    )
}

/** FR-09 inside the match page: the competition's table with both clubs highlighted in their colours. */
@Composable
fun StandingsTab(m: MatchSummary) {
    val id = m.competition.id
    val vm: StandingsViewModel = viewModel(key = "standings-$id") { StandingsViewModel(id, CulesApp.container.matches) }
    val state by vm.state.collectAsState()
    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        StateContent(state, { vm.load() }, errorTitle = "Could not load the table") { s ->
            if (s.available) Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) { TeamsLegend(m) }
            StandingsTable(s, highlight = mapOf(m.homeTeam.id to HomeColor, m.awayTeam.id to AwayColor))
        }
    }
}

/** D-05: earlier meetings, a wins/draws/wins summary and the list, newest first. */
@Composable
fun H2hTab(m: MatchSummary) {
    val vm: H2hViewModel = viewModel(key = "h2h-${m.id}") { H2hViewModel(m.id, CulesApp.container.matches) }
    val state by vm.state.collectAsState()
    Column(Modifier.fillMaxWidth()) {
        StateContent(state, { vm.load() }, errorTitle = "Could not load earlier meetings") { h ->
            TabBody {
                if (!h.available) {
                    TabNotice(Icons.Filled.History, "No earlier meetings", "There is no earlier meeting of these clubs on record.")
                    return@TabBody
                }
                Spacer(Modifier.height(8.dp))
                H2hSummaryCard(m, h.summary)
                SectionTitle("Last ${h.meetings.size} meetings")
                // W/D/L badges from Barça's point of view (or the home team's if Barça does not play).
                val pov = if (isBarca(m.awayTeam)) m.awayTeam.id else m.homeTeam.id
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    h.meetings.forEach { MeetingRow(it, pov) }
                }
            }
        }
    }
}

/** The three counts with the clubs' logos, and a segmented bar (home colour, grey draws, away colour). */
@Composable
private fun H2hSummaryCard(m: MatchSummary, s: H2hSummary) {
    CardBox {
        Row(verticalAlignment = Alignment.Bottom) {
            SummaryCount(s.homeWins, "${m.homeTeam.name} wins", Modifier.weight(1f)) { TeamLogo(m.homeTeam, 36.dp) }
            SummaryCount(s.draws, "Draws", Modifier.weight(1f)) {}
            SummaryCount(s.awayWins, "${m.awayTeam.name} wins", Modifier.weight(1f)) { TeamLogo(m.awayTeam, 36.dp) }
        }
        Spacer(Modifier.height(12.dp))
        val segments = listOf(s.homeWins to HomeColor, s.draws to DrawGrey, s.awayWins to AwayColor).filter { it.first > 0 }
        Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(4.dp)), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            segments.forEach { (count, color) -> Box(Modifier.weight(count.toFloat()).fillMaxHeight().background(color)) }
        }
        Spacer(Modifier.height(6.dp))
        Text("${s.played} meetings", color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun SummaryCount(value: Int, label: String, modifier: Modifier, logo: @Composable () -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        logo()
        Text(value.toString(), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text(label, fontSize = 12.sp, color = Muted, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Competition and date, then "Home [logo] 2 – 1 [logo] Away" with the winner in bold, and a W/D/L badge. */
@Composable
private fun MeetingRow(meet: Meeting, pov: String) {
    CardBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            meet.competition.logoUrl?.let { RemoteLogo(it, 16.dp); Spacer(Modifier.width(6.dp)) }
            Text("${meet.competition.name} · ${formatDate(meet.kickoffAt)}", color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            ResultBadge(resultFor(meet, pov))
        }
        Spacer(Modifier.height(8.dp))
        val homeWon = meet.score.home > meet.score.away
        val awayWon = meet.score.away > meet.score.home
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(meet.homeTeam.name, fontSize = 14.sp, color = Ink, fontWeight = if (homeWon) FontWeight.Bold else FontWeight.Normal, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(6.dp))
            TeamLogo(meet.homeTeam, 22.dp)
            Text(
                scoreLabel(meet.score).orEmpty(),
                color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp).clip(RoundedCornerShape(6.dp)).background(Blue).padding(horizontal = 8.dp, vertical = 3.dp),
            )
            TeamLogo(meet.awayTeam, 22.dp)
            Spacer(Modifier.width(6.dp))
            Text(meet.awayTeam.name, fontSize = 14.sp, color = Ink, fontWeight = if (awayWon) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }
        meet.penalties?.let {
            Text("Penalties ${it.home}–${it.away}", color = Muted, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
        }
    }
}

/** W / D / L in a coloured square; the letter carries the meaning, the colour only repeats it. */
@Composable
private fun ResultBadge(result: String) {
    val color = when (result) {
        "W" -> Green
        "L" -> Garnet
        else -> Muted
    }
    Box(Modifier.size(22.dp).clip(RoundedCornerShape(5.dp)).background(color), contentAlignment = Alignment.Center) {
        Text(result, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

/** FR-17..19 inside the match page: read and post in the match discussion. */
@Composable
fun CommentsTab(m: MatchSummary) {
    val id = m.discussionId
    if (id == null) {
        TabBody { TabNotice(Icons.AutoMirrored.Filled.Chat, "No discussion", "This match has no discussion yet.") }
        return
    }
    DiscussionInline(id)
}
