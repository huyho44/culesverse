package vn.hcmut.culesverse.ui.fixtures

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.MatchSummary
import vn.hcmut.culesverse.domain.repository.MatchRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.Routes
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.ChipRow
import vn.hcmut.culesverse.ui.common.Crest
import vn.hcmut.culesverse.ui.common.EmptyState
import vn.hcmut.culesverse.ui.common.ListPadding
import vn.hcmut.culesverse.ui.common.PagedViewModel
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.formatDay
import vn.hcmut.culesverse.ui.common.formatTime
import vn.hcmut.culesverse.ui.common.isBarca
import vn.hcmut.culesverse.ui.common.loadMoreItem
import vn.hcmut.culesverse.ui.common.zoneLabel
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Gold
import vn.hcmut.culesverse.ui.theme.Muted

/**
 * FR-04: one paginated list per tab; the backend tab names are upcoming | live | completed.
 * NFR-02: each tab shows its saved first page at once, then refreshes it.
 */
class FixtureListViewModel(status: String, repo: MatchRepository) :
    PagedViewModel<MatchSummary>(loader = { cursor -> repo.matches(status, cursor) }, saved = { repo.savedMatches(status) })

private val TABS = listOf("upcoming" to "Upcoming", "live" to "Live", "completed" to "Completed")

/** Figma 03: chips, a highlighted first match, then one row per match. */
@Composable
fun FixturesScreen() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Screen("Fixtures") {
        ChipRow(TABS.map { it.second }, tab, { tab = it })
        FixtureList(TABS[tab].first)
    }
}

@Composable
private fun FixtureList(status: String) {
    val vm: FixtureListViewModel = viewModel(key = "fixtures-$status") { FixtureListViewModel(status, CulesApp.container.matches) }
    val nav = LocalNav.current
    val state by vm.state.collectAsState()
    StateContent(state, vm::refresh, errorTitle = "Could not load fixtures") { list ->
        if (list.items.isEmpty()) {
            val text = if (status == "live") "No match is being played right now." else "There are no matches in this list."
            EmptyState(Icons.Filled.Event, "No matches", text)
            return@StateContent
        }
        LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(list.items, key = { _, m -> m.id }) { i, m ->
                val open = { nav.navigate(Routes.match(m.id)) }
                if (i == 0) FeaturedMatch(m, label = featuredLabel(status), onClick = open) else MatchRow(m, open)
            }
            loadMoreItem(list, vm::loadMore)
        }
    }
}

private fun featuredLabel(status: String) = when (status) {
    "live" -> "LIVE NOW"
    "completed" -> "LATEST RESULT"
    else -> "NEXT MATCH"
}

/** Score "3 - 1" when known, otherwise the kick-off time. A missing score is never shown as 0-0. */
fun scoreOrTime(m: MatchSummary): String = m.score?.let { "${it.home} - ${it.away}" } ?: formatTime(m.kickoffAt)

/** Blue card for the first match of the list. */
@Composable
private fun FeaturedMatch(m: MatchSummary, label: String, onClick: () -> Unit) {
    CardBox(color = Blue, onClick = onClick) {
        Text(
            "$label  |  ${m.competition.name.uppercase()}",
            color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TeamColumn(m.homeTeam.name) { Crest(m.homeTeam, 48.dp) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(scoreOrTime(m), color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text("${formatDay(m.kickoffAt)}, ${zoneLabel(m.kickoffAt)}", color = Color.White, fontSize = 12.sp)
            }
            TeamColumn(m.awayTeam.name) { Crest(m.awayTeam, 48.dp) }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.TeamColumn(name: String, crest: @Composable () -> Unit) {
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        crest()
        Spacer(Modifier.height(6.dp))
        Text(name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
    }
}

/** "vs Girona (Away)" from Barça's point of view; "Home vs Away" if Barça does not play. */
@Composable
private fun MatchRow(m: MatchSummary, onClick: () -> Unit) {
    val barcaHome = isBarca(m.homeTeam)
    val opponent = if (barcaHome) m.awayTeam else m.homeTeam
    val title = when {
        barcaHome -> "vs ${m.awayTeam.name} (Home)"
        isBarca(m.awayTeam) -> "vs ${m.homeTeam.name} (Away)"
        else -> "${m.homeTeam.name} vs ${m.awayTeam.name}"
    }
    CardBox(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Crest(opponent, 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("${m.competition.name}  |  ${formatDay(m.kickoffAt)}", color = Muted, fontSize = 12.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(scoreOrTime(m), color = Blue, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(statusNote(m), color = if (m.status == "LIVE") Garnet else Muted, fontSize = 11.sp)
            }
        }
    }
}

/** Small text under the time: the time-zone label ("GMT+7") for future matches, otherwise the match state (NFR-04). */
fun statusNote(m: MatchSummary) = when (m.status) {
    "LIVE" -> "LIVE"
    "FINISHED" -> "Full time"
    "POSTPONED" -> "Postponed"
    "CANCELLED" -> "Cancelled"
    else -> zoneLabel(m.kickoffAt)
}
