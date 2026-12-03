package vn.hcmut.culesverse.ui.fixtures

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.async
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.Highlight
import vn.hcmut.culesverse.domain.model.Lineup
import vn.hcmut.culesverse.domain.model.MatchEvents
import vn.hcmut.culesverse.domain.model.MatchLineups
import vn.hcmut.culesverse.domain.model.MatchStatistics
import vn.hcmut.culesverse.domain.model.MatchSummary
import vn.hcmut.culesverse.domain.model.StatLine
import vn.hcmut.culesverse.domain.repository.MatchRepository
import vn.hcmut.culesverse.ui.common.combineResults
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.Routes
import vn.hcmut.culesverse.ui.common.Crest
import vn.hcmut.culesverse.ui.common.GoldButton
import vn.hcmut.culesverse.ui.common.LightButton
import vn.hcmut.culesverse.ui.common.LoadViewModel
import vn.hcmut.culesverse.ui.common.NavRow
import vn.hcmut.culesverse.ui.common.ProgressBar
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.SectionTitle
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.formatDate
import vn.hcmut.culesverse.ui.common.formatTime
import vn.hcmut.culesverse.ui.common.humanize
import vn.hcmut.culesverse.ui.common.zoneLabel
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Line
import vn.hcmut.culesverse.ui.theme.Muted

/** Everything the match page shows, loaded in parallel. */
data class MatchData(
    val match: MatchSummary,
    val stats: MatchStatistics,
    val events: MatchEvents,
    val lineups: MatchLineups,
    val highlights: List<Highlight>,
)

class MatchViewModel(id: String, repo: MatchRepository) : LoadViewModel<MatchData>({
    combineResults {
        val stats = async { repo.statistics(id) }
        val events = async { repo.events(id) }
        val lineups = async { repo.lineups(id) }
        val highlights = async { repo.highlights(id) }
        MatchData(
            repo.match(id).getOrThrow(),
            stats.await().getOrThrow(),
            events.await().getOrThrow(),
            lineups.await().getOrThrow(),
            highlights.await().getOrThrow(),
        )
    }
})

/** Figma 04: match hub (FR-05..09). */
@Composable
fun MatchScreen(id: String) {
    val vm: MatchViewModel = viewModel(key = "match-$id") { MatchViewModel(id, CulesApp.container.matches) }
    val nav = LocalNav.current
    val uri = LocalUriHandler.current
    val state by vm.state.collectAsState()

    Screen("Match details", onBack = nav::popBackStack) {
        StateContent(state, { vm.load() }, errorTitle = "Could not load the match") { data ->
            val m = data.match
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ScoreHeader(m)
                Column(Modifier.padding(horizontal = 16.dp)) {
                    SectionTitle("Match statistics")
                    if (!data.stats.available) Text("Statistics are not available for this match.", color = Muted)
                    data.stats.statistics.forEach { StatRow(it) }

                    SectionTitle("Highlights")
                    if (data.highlights.isEmpty()) Text("No highlights published yet.", color = Muted)
                    data.highlights.forEach { h -> HighlightRow(h) { runCatching { uri.openUri(h.videoUrl) } } }

                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        m.discussionId?.let { d ->
                            LightButton("Discussion", { nav.navigate(Routes.discussion(d)) }, Modifier.weight(1f), Icons.AutoMirrored.Filled.Chat)
                        }
                        GoldButton("Watch parties", { nav.navigate(Routes.venuesForMatch(m.id)) }, Modifier.weight(1f), icon = Icons.Filled.Groups)
                    }

                    SectionTitle("Match events")
                    if (!data.events.available) Text("No events available.", color = Muted)
                    data.events.events.forEach { e ->
                        val minute = "${e.minute}'" + (e.extraMinute?.let { "+$it" } ?: "")
                        val team = if (e.side == "HOME") m.homeTeam.name else m.awayTeam.name
                        Text("$minute  ${humanize(e.type)} · ${e.playerName ?: "Unknown"} ($team)", fontSize = 14.sp, modifier = Modifier.padding(vertical = 3.dp))
                    }

                    SectionTitle("Lineups")
                    if (!data.lineups.available) Text("Lineups are not available yet.", color = Muted)
                    data.lineups.lineups.forEach { LineupBlock(it) }

                    HorizontalDivider(color = Line, modifier = Modifier.padding(top = 16.dp))
                    NavRow(Icons.Filled.EmojiEvents, "League table", m.competition.name) {
                        nav.navigate(Routes.standings(m.competition.id))
                    }
                }
            }
        }
    }
}

/** Blue header: crests, score (or kick-off time), "Full time | La Liga | 1 Nov 2026". */
@Composable
private fun ScoreHeader(m: MatchSummary) {
    Column(
        Modifier.fillMaxWidth().background(Blue).padding(bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Crest(m.homeTeam, 48.dp)
            Text(
                m.score?.let { "${it.home} - ${it.away}" } ?: formatTime(m.kickoffAt),
                color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Crest(m.awayTeam, 48.dp)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "${matchState(m)}  |  ${m.competition.name}  |  ${formatDate(m.kickoffAt)}",
            color = Color.White, fontSize = 13.sp,
        )
    }
}

private fun matchState(m: MatchSummary) = when (m.status) {
    "FINISHED" -> "Full time"
    "LIVE" -> "Live"
    "POSTPONED" -> "Postponed"
    "CANCELLED" -> "Cancelled"
    else -> "Kick-off ${zoneLabel(m.kickoffAt)}"
}

/** "62%  Possession  38%" with a bar showing the home share. Missing values show "–" (never 0). */
@Composable
private fun StatRow(s: StatLine) {
    val suffix = if (s.type == "POSSESSION") "%" else ""
    fun show(v: Double?) = v?.let { (if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()) + suffix } ?: "–"
    Column(Modifier.padding(vertical = 4.dp)) {
        Row {
            Text(show(s.home), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(humanize(s.type), color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Text(show(s.away), fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        val total = (s.home ?: 0.0) + (s.away ?: 0.0)
        ProgressBar(if (total > 0) ((s.home ?: 0.0) / total).toFloat() else 0f, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Garnet thumbnail with a play icon, title and "source | 3:42". */
@Composable
private fun HighlightRow(h: Highlight, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(width = 96.dp, height = 60.dp).clip(RoundedCornerShape(8.dp)).background(Garnet),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(32.dp)) }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(h.title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            val duration = h.durationSec?.let { "%d:%02d".format(it / 60, it % 60) }
            Text(listOfNotNull(h.sourceName, duration).joinToString("  |  "), color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun LineupBlock(l: Lineup) {
    Column(Modifier.padding(vertical = 6.dp)) {
        Text("${l.team.name}  ·  ${l.formation ?: "formation unavailable"}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        l.starters.forEach { Text("${it.shirtNumber ?: "–"}  ${it.playerName}", fontSize = 13.sp) }
        if (l.substitutes.isNotEmpty()) {
            Text("Substitutes: " + l.substitutes.joinToString { it.playerName }, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}
