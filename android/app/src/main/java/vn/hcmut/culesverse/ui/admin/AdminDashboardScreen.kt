package vn.hcmut.culesverse.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.AdminDashboard
import vn.hcmut.culesverse.domain.repository.AdminRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.Routes
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.LoadViewModel
import vn.hcmut.culesverse.ui.common.NavRow
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.SectionTitle
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.UiState
import vn.hcmut.culesverse.ui.common.formatDate
import vn.hcmut.culesverse.ui.common.formatRelative
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Card
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Ink
import vn.hcmut.culesverse.ui.theme.Muted

/** The daily quiz draws 2 easy, 2 medium and 1 hard question (A-13). */
private val QUIZ_NEEDS = listOf("EASY" to 2, "MEDIUM" to 2, "HARD" to 1)

/** "Add easy and hard questions" when the bank cannot fill one daily quiz; null when it can. */
internal fun quizShortage(active: Map<String, Int>): String? {
    val missing = QUIZ_NEEDS.filter { (d, n) -> (active[d] ?: 0) < n }.map { it.first.lowercase() }
    return if (missing.isEmpty()) null else "Add ${missing.joinToString(" and ")} questions"
}

/** "3 drafts", "1 draft", or "No drafts". */
internal fun draftsText(n: Int): String = when (n) {
    0 -> "No drafts"
    1 -> "1 draft"
    else -> "$n drafts"
}

/** One tile: the main number, what it counts, a second line, and whether it needs attention. */
internal data class DashTile(val title: String, val value: String, val detail: String, val alert: Boolean, val route: String)

internal fun dashTiles(d: AdminDashboard): List<DashTile> = listOf(
    DashTile("News", draftsText(d.news.drafts), "${d.news.scheduled} scheduled", d.news.drafts > 0, Routes.ADMIN_NEWS),
    DashTile(
        "Daily stories",
        d.stories.shownToday?.let { "Today: ${formatDate(it)}" } ?: "No story today",
        "${d.stories.upcoming} upcoming · ${draftsText(d.stories.drafts).lowercase()}",
        d.stories.shownToday == null || d.stories.upcoming == 0,
        Routes.ADMIN_STORIES,
    ),
    DashTile(
        "Highlights",
        if (d.highlights.matchesWithoutVideo == 0) "All matches covered" else "${d.highlights.matchesWithoutVideo} without video",
        "Last 30 days · ${draftsText(d.highlights.drafts).lowercase()}",
        d.highlights.matchesWithoutVideo > 0,
        Routes.ADMIN_HIGHLIGHTS,
    ),
    DashTile("Club history", draftsText(d.history.drafts), "Milestones, trophies, legends", d.history.drafts > 0, Routes.ADMIN_HISTORY),
    DashTile(
        "Venues",
        draftsText(d.venues.drafts),
        "${d.venues.upcomingWatchParties} upcoming watch parties",
        d.venues.drafts > 0,
        Routes.ADMIN_VENUES,
    ),
    DashTile("Polls", "${d.polls.open} open", draftsText(d.polls.drafts), false, Routes.ADMIN_POLLS),
    DashTile(
        "Quiz bank",
        "${d.quiz.active.values.sum()} active",
        quizShortage(d.quiz.active) ?: QUIZ_NEEDS.joinToString(" · ") { (k, _) -> "${d.quiz.active[k] ?: 0} ${k.lowercase()}" },
        quizShortage(d.quiz.active) != null,
        Routes.ADMIN_QUIZ,
    ),
    DashTile(
        "Users",
        "${d.users.total} accounts",
        "${d.users.suspended} suspended · ${d.users.moderators} moderators",
        false,
        Routes.ADMIN_USERS,
    ),
)

class AdminDashboardViewModel(repo: AdminRepository) : LoadViewModel<AdminDashboard>({ repo.dashboard() })

/** Profile > Administration: what is waiting, each tile opens its screen (A-21). */
@Composable
fun AdminDashboardScreen() {
    val nav = LocalNav.current
    val vm: AdminDashboardViewModel = viewModel { AdminDashboardViewModel(CulesApp.container.admin) }
    val state by vm.state.collectAsState()
    // Work done on the other screens changes the numbers: reload when coming back (the first
    // load is already running from the ViewModel).
    LaunchedEffect(Unit) { if (vm.state.value !is UiState.Loading) vm.load(showSpinner = false) }

    Screen("Administration", onBack = nav::popBackStack) {
        StateContent(state, { vm.load() }, errorTitle = "Could not load the dashboard") { d ->
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                dashTiles(d).chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                        pair.forEach { tile -> DashboardTile(tile, Modifier.weight(1f)) { nav.navigate(tile.route) } }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                if (d.pendingReports > 0) {
                    Text("${d.pendingReports} report(s) waiting for the moderators", color = Muted, fontSize = 12.sp)
                }

                SectionTitle("System")
                NavRow(
                    Icons.Filled.Sync, "Data sync",
                    "Matches ${d.sync.matchesSyncedAt?.let { formatRelative(it) } ?: "never"} · club ${d.sync.clubSyncedAt?.let { formatRelative(it) } ?: "never"}",
                ) { nav.navigate(Routes.ADMIN_SYNC) }
                NavRow(Icons.Filled.Group, "Users", "Roles and suspended accounts") { nav.navigate(Routes.ADMIN_USERS) }
                NavRow(Icons.Filled.History, "Activity log", "Who changed what") { nav.navigate(Routes.ADMIN_LOG) }

                SectionTitle("Latest activity")
                if (d.recentActivity.isEmpty()) Text("Nothing yet.", color = Muted, fontSize = 13.sp)
                d.recentActivity.forEach { AuditRow(it); Spacer(Modifier.height(8.dp)) }
                if (d.recentActivity.isNotEmpty()) {
                    TextButton(onClick = { nav.navigate(Routes.ADMIN_LOG) }, modifier = Modifier.fillMaxWidth()) { Text("See all activity") }
                }
            }
        }
    }
}

@Composable
private fun DashboardTile(tile: DashTile, modifier: Modifier, onClick: () -> Unit) {
    CardBox(modifier, color = if (tile.alert) Color(0xFFFFF4E5) else Card, onClick = onClick) {
        Text(tile.title, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text(tile.value, color = if (tile.alert) Garnet else Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text(tile.detail, color = if (tile.alert) Garnet else Blue, fontSize = 12.sp)
    }
}
