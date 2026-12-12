package vn.hcmut.culesverse.ui.matches

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.delay
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.MatchSummary
import vn.hcmut.culesverse.domain.model.Team
import vn.hcmut.culesverse.domain.repository.MatchRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.Routes
import vn.hcmut.culesverse.ui.club.RemoteLogo
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.EmptyState
import vn.hcmut.culesverse.ui.common.ListPadding
import vn.hcmut.culesverse.ui.common.PagedViewModel
import vn.hcmut.culesverse.ui.common.Pill
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.UiState
import vn.hcmut.culesverse.ui.common.formatDay
import vn.hcmut.culesverse.ui.common.formatTime
import vn.hcmut.culesverse.ui.common.loadMoreItem
import vn.hcmut.culesverse.ui.common.zoneLabel
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Card
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Gold
import vn.hcmut.culesverse.ui.theme.Ink
import vn.hcmut.culesverse.ui.theme.Line
import vn.hcmut.culesverse.ui.theme.Muted

/**
 * FR-04: one paginated list per tab; the backend tab names are upcoming | live | completed.
 * NFR-02: each tab shows its saved first page at once, then refreshes it.
 */
class MatchListViewModel(status: String, repo: MatchRepository) :
    PagedViewModel<MatchSummary>(loader = { cursor -> repo.matches(status, cursor) }, saved = { repo.savedMatches(status) })

private val TABS = listOf("upcoming" to "Upcoming", "live" to "Live", "completed" to "Completed")
private const val UPCOMING = 0
private const val LIVE = 1
private const val COMPLETED = 2

/**
 * The Matches tab (change log M-07, was "Fixtures"). All three lists load at once, so switching
 * tab is instant. While a match is live the lists reload quietly every 30 s (our server only:
 * the provider is called by the backend's sync job, never by the app).
 */
@Composable
fun MatchesScreen() {
    val repo = CulesApp.container.matches
    val lists = TABS.map { (status, _) ->
        viewModel<MatchListViewModel>(key = "matches-$status") { MatchListViewModel(status, repo) }
    }
    val liveState by lists[LIVE].state.collectAsState()
    val upcomingState by lists[UPCOMING].state.collectAsState()
    val liveItems = (liveState as? UiState.Success)?.data?.items.orEmpty()

    var tab by rememberSaveable { mutableIntStateOf(UPCOMING) }
    var tabChosen by rememberSaveable { mutableStateOf(false) }
    // First visit: open on "Live" when a match is being played (only on fresh data, not the saved copy).
    val liveFresh = (liveState as? UiState.Success)?.refreshing == false
    LaunchedEffect(liveFresh) {
        if (liveFresh && !tabChosen) {
            if (liveItems.isNotEmpty()) tab = LIVE
            tabChosen = true
        }
    }

    // The next kick-off: from 5 minutes before it, poll until the match shows up as live.
    val next = (upcomingState as? UiState.Success)?.data?.items?.firstOrNull { it.status == "SCHEDULED" }?.kickoffAt
    var kickoffNear by remember(next) { mutableStateOf(false) }
    LaunchedEffect(next) {
        val at = next?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return@LaunchedEffect
        delay(Duration.between(Instant.now(), at.minusSeconds(5 * 60)).toMillis().coerceAtLeast(0))
        kickoffNear = true
    }
    PollEffect(active = liveItems.isNotEmpty() || kickoffNear) {
        lists[LIVE].refresh(showProgress = false)
        if (kickoffNear) lists[UPCOMING].refresh(showProgress = false)
    }

    // A match that leaves the live list has finished: its result appears under "Completed".
    val liveIds = liveItems.map { it.id }.toSet()
    var lastLiveIds by remember { mutableStateOf(liveIds) }
    LaunchedEffect(liveIds) {
        if ((lastLiveIds - liveIds).isNotEmpty()) lists[COMPLETED].refresh(showProgress = false)
        lastLiveIds = liveIds
    }

    Screen("Matches") {
        MatchTabs(tab, liveCount = liveItems.size) { tab = it; tabChosen = true }
        MatchList(TABS[tab].first, lists[tab])
    }
}

/** Upcoming / Live / Completed; the Live chip carries the pulsing dot while a match is on. */
@Composable
private fun MatchTabs(selected: Int, liveCount: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TABS.forEachIndexed { i, (_, label) ->
            val on = i == selected
            Surface(
                onClick = { onSelect(i) },
                shape = CircleShape,
                color = if (on) Blue else Color.White,
                contentColor = if (on) Color.White else Ink,
                border = if (on) null else BorderStroke(1.dp, Line),
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (i == LIVE && liveCount > 0) {
                        LiveDot()
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun MatchList(status: String, vm: MatchListViewModel) {
    val nav = LocalNav.current
    val state by vm.state.collectAsState()
    StateContent(state, { vm.refresh() }, errorTitle = "Could not load matches") { list ->
        if (list.items.isEmpty()) {
            val text = if (status == "live") "No match is being played right now." else "There are no matches in this list."
            EmptyState(Icons.Filled.Event, "No matches", text)
            return@StateContent
        }
        LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(list.items, key = { _, m -> m.id }) { i, m ->
                MatchCard(m, featured = i == 0, label = if (i == 0) featuredLabel(status) else null) {
                    nav.navigate(Routes.match(m.id))
                }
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

/**
 * One match: competition and date on top, the two clubs on opposite sides, and in the centre the
 * kick-off time (upcoming) or the score with its state ("● 67′", "HT", "FT"). The first card of a
 * list is the blue featured card; a live card has a red outline.
 */
@Composable
fun MatchCard(m: MatchSummary, featured: Boolean = false, label: String? = null, onClick: () -> Unit) {
    val main = if (featured) Color.White else Ink
    val soft = if (featured) Color.White.copy(alpha = 0.8f) else Muted
    val live = m.status == "LIVE"
    val outline = if (live && !featured) Modifier.border(1.5.dp, Garnet.copy(alpha = 0.5f), RoundedCornerShape(12.dp)) else Modifier
    CardBox(modifier = outline, color = if (featured) Blue else Card, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            m.competition.logoUrl?.let {
                RemoteLogo(it, 16.dp)
                Spacer(Modifier.width(6.dp))
            }
            Text(
                listOfNotNull(label, m.competition.name).joinToString("  ·  "),
                color = if (featured) Gold else soft,
                fontSize = 12.sp,
                fontWeight = if (featured) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(formatDay(m.kickoffAt), color = soft, fontSize = 12.sp)
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TeamSide(m.homeTeam, main, Modifier.weight(1f))
            CardCentre(m, featured, main, soft, Modifier.width(116.dp))
            TeamSide(m.awayTeam, main, Modifier.weight(1f))
        }
        if (m.highlightCount > 0) {
            Spacer(Modifier.height(10.dp))
            Row(Modifier.align(Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                val accent = if (featured) Gold else Garnet
                Icon(Icons.Filled.PlayCircle, null, tint = accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Watch highlights", color = accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun TeamSide(team: Team, color: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        TeamLogo(team, 44.dp)
        Spacer(Modifier.height(6.dp))
        Text(
            team.name,
            color = color,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Score + state for a started match; otherwise the kick-off time (never "0 – 0" for a missing score). */
@Composable
private fun CardCentre(m: MatchSummary, featured: Boolean, main: Color, soft: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        val score = scoreLabel(m.score)
        val status = cardStatus(m)
        when {
            score != null -> {
                FlashingScore(score, main, 28.sp)
                status?.let { StatusLine(m, it, featured, soft) }
            }
            m.status == "LIVE" -> {
                Text("vs", color = main, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                status?.let { StatusLine(m, it, featured, soft) }
            }
            else -> {
                Text(formatTime(m.kickoffAt), color = main, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text(zoneLabel(m.kickoffAt), color = soft, fontSize = 11.sp)
                status?.let {
                    Spacer(Modifier.height(4.dp))
                    Pill(it.uppercase(), if (m.status == "CANCELLED") Muted else Garnet)
                }
            }
        }
    }
}

@Composable
private fun StatusLine(m: MatchSummary, text: String, featured: Boolean, soft: Color) {
    if (m.status == "LIVE") {
        LiveStatus(text, running = isClockRunning(m), color = if (featured) Color.White else Garnet)
    } else {
        Text(text, color = soft, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}
