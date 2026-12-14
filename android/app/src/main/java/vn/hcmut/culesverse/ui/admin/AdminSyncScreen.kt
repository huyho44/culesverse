package vn.hcmut.culesverse.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.repository.AdminRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.LightButton
import vn.hcmut.culesverse.ui.common.ListPadding
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.asApiError
import vn.hcmut.culesverse.ui.common.formatRelative
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Muted

/** One job of the server that an administrator can run now instead of waiting for its schedule. */
internal data class SyncJob(val id: String, val title: String, val text: String)

/**
 * The jobs of AdminSyncController and the highlight import (A-02, A-11, A-12, A-16), in the order
 * a first import needs them. "requests" are calls to the football provider, which has a daily quota.
 */
internal val SYNC_JOBS = listOf(
    SyncJob("fixtures", "Fixtures and results", "Every match of the season, scores included. 1 request."),
    SyncJob("details", "Finished match details", "Statistics, events and lineups of matches that need them. 1 request per match."),
    SyncJob("backfill", "Missing match details", "Up to 10 older matches imported without details. About 1 minute."),
    SyncJob("standings", "Standings", "League tables of the competitions. 1 request per competition."),
    SyncJob("club", "Club, squad and transfers", "Profile, coach, players' numbers and transfers. About 6 requests."),
    SyncJob("h2h", "Head-to-head", "Earlier meetings with this season's opponents. 1 request per opponent due."),
    SyncJob("highlight-import", "Highlights from YouTube", "New videos of FC Barcelona's channel, matched to finished matches. No provider request."),
)

/** What the screen shows under a job. */
internal sealed interface JobState {
    data object Running : JobState
    data class Done(val counts: List<Pair<String, String>>, val at: Long) : JobState
    data class Failed(val message: String) : JobState
}

/** Runs the jobs; several can run at once, each only once at a time. */
class AdminSyncViewModel(private val repo: AdminRepository) : ViewModel() {
    internal val states = mutableStateMapOf<String, JobState>()

    fun run(job: String) {
        if (states[job] == JobState.Running) return
        states[job] = JobState.Running
        viewModelScope.launch {
            states[job] = repo.runJob(job).fold(
                onSuccess = { JobState.Done(it, System.currentTimeMillis()) },
                onFailure = { JobState.Failed(it.asApiError().message) },
            )
        }
    }
}

/** Opened from Profile > Manage content > Data sync. Every job also runs on its own schedule on the server. */
@Composable
fun AdminSyncScreen() {
    val nav = LocalNav.current
    val vm: AdminSyncViewModel = viewModel { AdminSyncViewModel(CulesApp.container.admin) }

    Screen("Data sync", onBack = nav::popBackStack) {
        LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text(
                    "These jobs already run on a schedule. Run one now after a match, or for a first import. " +
                        "Requests count against the football provider's daily limit.",
                    color = Muted, fontSize = 13.sp,
                )
            }
            items(SYNC_JOBS, key = { it.id }) { job -> SyncJobCard(job, vm.states[job.id]) { vm.run(job.id) } }
        }
    }
}

@Composable
private fun SyncJobCard(job: SyncJob, state: JobState?, onRun: () -> Unit) {
    CardBox {
        Text(job.title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(job.text, color = Muted, fontSize = 12.sp)
        when (state) {
            null -> Unit
            JobState.Running -> Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Text("  Running…", color = Muted, fontSize = 13.sp)
            }
            is JobState.Done -> Column(Modifier.padding(top = 8.dp)) {
                Text("Done ${formatRelative(state.at)}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                state.counts.forEach { (label, value) -> Text("$label: $value", color = Muted, fontSize = 12.sp) }
            }
            is JobState.Failed -> Text(state.message, color = Garnet, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(8.dp))
        LightButton(if (state == JobState.Running) "Running…" else "Run now", onRun)
    }
}
