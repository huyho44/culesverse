package vn.hcmut.culesverse.ui.venues

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.MatchSummary
import vn.hcmut.culesverse.domain.model.WatchParty
import vn.hcmut.culesverse.domain.repository.VenueRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.Routes
import vn.hcmut.culesverse.ui.common.BorderButton
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.GoldButton
import vn.hcmut.culesverse.ui.common.LightButton
import vn.hcmut.culesverse.ui.common.LoadViewModel
import vn.hcmut.culesverse.ui.common.Pill
import vn.hcmut.culesverse.ui.common.ProgressBar
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.UiState
import vn.hcmut.culesverse.ui.common.formatDateTime
import vn.hcmut.culesverse.ui.common.rememberMessage
import vn.hcmut.culesverse.ui.rememberRequireLogin
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Green
import vn.hcmut.culesverse.ui.theme.Muted

/** FR-12/13: watch party details and attendance (PUT/DELETE /attendance, both idempotent). */
class WatchPartyViewModel(private val id: String, private val repo: VenueRepository) :
    LoadViewModel<WatchParty>({ repo.watchParty(id) }) {
    var busy by mutableStateOf(false)
        private set

    fun toggleAttendance(onError: (String) -> Unit) {
        val party = (state.value as? UiState.Success)?.data ?: return
        busy = true
        viewModelScope.launch {
            repo.setAttendance(id, attending = party.attending != true)
                .onSuccess { r -> update { it.copy(attending = r.attending, attendeeCount = r.attendeeCount) } }
                .onFailure { onError(it.message ?: "Could not update attendance") }
            busy = false
        }
    }
}

/** Figma 07: Watch party (layout of change log M-09). */
@Composable
fun WatchPartyScreen(id: String) {
    val vm: WatchPartyViewModel = viewModel(key = "party-$id") { WatchPartyViewModel(id, CulesApp.container.venues) }
    val nav = LocalNav.current
    val context = LocalContext.current
    val message = rememberMessage()
    val requireLogin = rememberRequireLogin()
    val state by vm.state.collectAsState()

    val party = (state as? UiState.Success)?.data
    // A cancelled or started party cannot be joined any more: nothing to share or to plan.
    val open = party != null && !party.cancelled && !party.hasStarted
    val share: () -> Unit = { if (party != null && !shareParty(context, party)) message("No app to share with") }

    Screen("Watch party", onBack = nav::popBackStack, actions = {
        if (open) IconButton(onClick = share) { Icon(Icons.Filled.Share, "Share", tint = Color.White) }
    }) {
        StateContent(state, { vm.load() }, errorTitle = "Could not load the watch party") { p ->
            Column(Modifier.verticalScroll(rememberScrollState())) {
                MatchHeader(p.match) { nav.navigate(Routes.match(p.match.id)) }
                Column(Modifier.padding(16.dp)) {
                    if (p.cancelled) {
                        Pill("CANCELLED", Garnet)
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(p.title, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    p.organizerName?.let { Text("Hosted by $it", color = Muted, fontSize = 13.sp) }
                    p.description?.let { Text(it, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp)) }

                    Spacer(Modifier.height(14.dp))
                    CardBox {
                        InfoRow(Icons.Filled.Schedule, "Starts ${formatDateTime(p.startsAt)}", beforeKickoff(p.startsAt, p.match.kickoffAt))
                    }
                    Spacer(Modifier.height(8.dp))
                    CardBox(onClick = { nav.navigate(Routes.venue(p.venue.id)) }) {
                        InfoRow(
                            Icons.Filled.Place, p.venue.name,
                            listOfNotNull(p.venue.address, p.venue.area ?: p.venue.city).joinToString(", "),
                            opens = true,
                        )
                    }

                    Spacer(Modifier.height(20.dp))
                    Attendance(p)
                    Spacer(Modifier.height(16.dp))
                    when {
                        p.cancelled -> Text("This watch party was cancelled.", color = Garnet)
                        p.hasStarted -> Text("This watch party has already started.", color = Muted)
                        p.attending == true -> {
                            Text("✓ You're going", color = Green, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            BorderButton("Cancel attendance", { vm.toggleAttendance(message) }, color = Garnet)
                        }
                        else -> GoldButton(
                            "Attend",
                            onClick = { requireLogin { vm.toggleAttendance(message) } },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !vm.busy,
                            icon = Icons.Filled.Check,
                        )
                    }
                    if (open) {
                        Spacer(Modifier.height(8.dp))
                        LightButton("Add to calendar", {
                            if (!addToCalendar(context, p)) message("No calendar app installed")
                        }, Modifier.fillMaxWidth(), icon = Icons.Filled.Event)
                        Spacer(Modifier.height(8.dp))
                        LightButton("Share with friends", share, Modifier.fillMaxWidth(), icon = Icons.Filled.Share)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Attending is a non-binding intention, not a ticket. Only the total is public.",
                        color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** Blue header under the top bar: both crests, the teams and the kick-off time; opens the match page. */
@Composable
private fun MatchHeader(match: MatchSummary, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(Blue).clickable(onClick = onClick).padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CrestDisc(match.homeTeam, 52.dp)
            Text("vs", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 18.dp))
            CrestDisc(match.awayTeam, 52.dp)
        }
        Spacer(Modifier.height(10.dp))
        Text(matchName(match), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text("Kick-off ${formatDateTime(match.kickoffAt)}", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
    }
}

@Composable
private fun InfoRow(icon: ImageVector, title: String, note: String?, opens: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Blue)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            note?.let { Text(it, color = Muted, fontSize = 12.sp) }
        }
        if (opens) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Muted)
    }
}

/** The public total (FR-13); the bar appears only when the organiser gave a capacity, which is not enforced. */
@Composable
private fun Attendance(p: WatchParty) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text("${p.attendeeCount}", color = Garnet, fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(8.dp))
        Text(
            if (p.attendeeCount == 1) "fan plans to attend" else "fans plan to attend",
            color = Muted, modifier = Modifier.weight(1f).padding(bottom = 5.dp),
        )
        p.capacity?.let { Text("Capacity $it", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 5.dp)) }
    }
    p.capacity?.let { ProgressBar(p.attendeeCount / it.toFloat(), Garnet, Modifier.padding(top = 6.dp)) }
}
