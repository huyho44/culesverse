package vn.hcmut.culesverse.ui.matches

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.Instant
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.GoalLine
import vn.hcmut.culesverse.domain.model.Highlight
import vn.hcmut.culesverse.domain.model.MatchEvents
import vn.hcmut.culesverse.domain.model.MatchLineups
import vn.hcmut.culesverse.domain.model.MatchStatistics
import vn.hcmut.culesverse.domain.model.MatchSummary
import vn.hcmut.culesverse.domain.model.Team
import vn.hcmut.culesverse.domain.repository.MatchRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.club.RemoteLogo
import vn.hcmut.culesverse.ui.common.LoadViewModel
import vn.hcmut.culesverse.ui.common.Pill
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.UiState
import vn.hcmut.culesverse.ui.common.combineResults
import vn.hcmut.culesverse.ui.common.formatDateTime
import vn.hcmut.culesverse.ui.common.formatTime
import vn.hcmut.culesverse.ui.common.zoneLabel
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Gold
import vn.hcmut.culesverse.ui.theme.Muted

/** What the header and the first four tabs show, loaded in parallel (standings, H2H and comments load with their tab). */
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

/** The match page tabs (change log M-07), in this order. */
enum class MatchTab(val label: String) {
    OVERVIEW("Overview"),
    EVENTS("Key events"),
    STATS("Stats"),
    LINEUP("Lineup"),
    STANDINGS("Standings"),
    H2H("H2H"),
    COMMENTS("Comments"),
}

/**
 * Figma 04, redesigned (FR-05..09, M-07): the header (competition, clubs, score or kick-off,
 * scorers) and seven tabs below it. While the match is live the page reloads quietly every
 * 30 s; the score glows when it changes.
 */
@Composable
fun MatchScreen(id: String) {
    val vm: MatchViewModel = viewModel(key = "match-$id") { MatchViewModel(id, CulesApp.container.matches) }
    val nav = LocalNav.current
    val state by vm.state.collectAsState()
    val match = (state as? UiState.Success)?.data?.match
    // Polls only while live or around kick-off (shouldPoll is checked again on every tick).
    PollEffect(active = match != null && (match.status == "LIVE" || match.status == "SCHEDULED")) {
        if (match != null && shouldPoll(match)) vm.load(showSpinner = false)
    }
    Screen("Match", onBack = nav::popBackStack) {
        StateContent(state, { vm.load() }, errorTitle = "Could not load the match") { data -> MatchPage(data) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MatchPage(data: MatchData) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val select: (MatchTab) -> Unit = { t ->
        tab = t.ordinal
        // Keep the tabs in view; the header scrolls away if the user had scrolled past it.
        if (listState.firstVisibleItemIndex > 0) scope.launch { listState.scrollToItem(1) }
    }
    LazyColumn(state = listState) {
        item { MatchHeader(data.match) }
        stickyHeader { DetailTabs(tab) { select(MatchTab.entries[it]) } }
        item(key = "tab-$tab") {
            when (MatchTab.entries[tab]) {
                MatchTab.OVERVIEW -> OverviewTab(data, onOpen = select)
                MatchTab.EVENTS -> EventsTab(data)
                MatchTab.STATS -> StatsTab(data)
                MatchTab.LINEUP -> LineupContent(data)
                MatchTab.STANDINGS -> StandingsTab(data.match)
                MatchTab.H2H -> H2hTab(data.match)
                MatchTab.COMMENTS -> CommentsTab(data.match)
            }
        }
    }
}

/** Scrollable tabs that stick under the top bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailTabs(selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.background(Color.White)) {
        PrimaryScrollableTabRow(selectedTabIndex = selected, containerColor = Color.White, contentColor = Blue, edgePadding = 8.dp, divider = {}) {
            MatchTab.entries.forEachIndexed { i, t ->
                Tab(
                    selected = i == selected,
                    onClick = { onSelect(i) },
                    selectedContentColor = Blue,
                    unselectedContentColor = Muted,
                    text = { Text(t.label, fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Medium, fontSize = 14.sp) },
                )
            }
        }
        HorizontalDivider()
    }
}

/**
 * Blue header: competition logo and name, kick-off date and time; both clubs with their logos
 * and, below on each club's side, its scorers ("Lamine Yamal 23′"); in the centre the score with its state
 * ("● 67′", "Half-time", "Full-time"), or the kick-off time and a countdown before the match.
 */
@Composable
private fun MatchHeader(m: MatchSummary) {
    Column(
        Modifier.fillMaxWidth().background(Blue).padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            m.competition.logoUrl?.let {
                // League logos are dark on transparent: a small white tile keeps them visible on blue.
                Box(Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)).background(Color.White).padding(3.dp)) { RemoteLogo(it, 20.dp) }
                Spacer(Modifier.width(8.dp))
            }
            Text(m.competition.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(2.dp))
        Text(formatDateTime(m.kickoffAt), color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.Top) {
            HeaderTeam(m.homeTeam, Modifier.weight(1f))
            HeaderCentre(m, Modifier.width(124.dp))
            HeaderTeam(m.awayTeam, Modifier.weight(1f))
        }
        val home = m.goals?.home.orEmpty()
        val away = m.goals?.away.orEmpty()
        if (home.isNotEmpty() || away.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Scorers(home, away)
        }
        m.stadium?.let {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Place, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(it, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
            }
        }
    }
}

/** Logo on a white disc (logos are made for light backgrounds) and the club's name. */
@Composable
private fun HeaderTeam(team: Team, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(68.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
            TeamLogo(team, 48.dp)
        }
        Spacer(Modifier.height(8.dp))
        Text(team.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Scorers under the score: home goals right-aligned towards the ball icon, away goals
 * left-aligned after it. Each side gets half the header's width, so a full name such as
 * "Robert Lewandowski 12′" stays on one line on a normal phone (two lines at most).
 */
@Composable
private fun Scorers(home: List<GoalLine>, away: List<GoalLine>) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        ScorerColumn(home, Alignment.End, TextAlign.End, Modifier.weight(1f))
        Icon(
            Icons.Filled.SportsSoccer, contentDescription = "Goals",
            tint = Color.White.copy(alpha = 0.8f),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp).size(14.dp),
        )
        ScorerColumn(away, Alignment.Start, TextAlign.Start, Modifier.weight(1f))
    }
}

@Composable
private fun ScorerColumn(goals: List<GoalLine>, align: Alignment.Horizontal, textAlign: TextAlign, modifier: Modifier) {
    Column(modifier, horizontalAlignment = align, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        goals.forEach { g ->
            Text(goalText(g), color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp, textAlign = textAlign, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun HeaderCentre(m: MatchSummary, modifier: Modifier) {
    Column(modifier.padding(top = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val score = scoreLabel(m.score)
        val status = headerStatus(m)
        if (score != null || m.status == "LIVE") {
            FlashingScore(score ?: "vs", Color.White, if (score != null) 40.sp else 28.sp)
            Spacer(Modifier.height(4.dp))
            status?.let {
                if (m.status == "LIVE") LiveStatus(it, running = isClockRunning(m), color = Color.White, fontSize = 14.sp)
                else Text(it, color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
        } else {
            Text(formatTime(m.kickoffAt), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            Text(zoneLabel(m.kickoffAt), color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
            if (status != null) {
                Spacer(Modifier.height(6.dp))
                Pill(status.uppercase(), if (m.status == "CANCELLED") Muted else Garnet)
            } else {
                // Ticks every 30 s so "Kick-off in 5 min" stays right while the page is open.
                var now by remember { mutableStateOf(Instant.now()) }
                LaunchedEffect(m.kickoffAt) {
                    while (true) {
                        delay(30_000)
                        now = Instant.now()
                    }
                }
                countdown(m.kickoffAt, now)?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = Gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                }
            }
        }
    }
}
