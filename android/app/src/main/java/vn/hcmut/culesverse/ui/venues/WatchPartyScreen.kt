package vn.hcmut.culesverse.ui.venues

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
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.WatchParty
import vn.hcmut.culesverse.domain.repository.VenueRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.Routes
import vn.hcmut.culesverse.ui.common.BorderButton
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.Crest
import vn.hcmut.culesverse.ui.common.GoldButton
import vn.hcmut.culesverse.ui.common.LoadViewModel
import vn.hcmut.culesverse.ui.common.Pill
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.UiState
import vn.hcmut.culesverse.ui.common.formatDateTime
import vn.hcmut.culesverse.ui.common.formatTimeWithZone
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

/** Figma 07: Watch party. */
@Composable
fun WatchPartyScreen(id: String) {
    val vm: WatchPartyViewModel = viewModel(key = "party-$id") { WatchPartyViewModel(id, CulesApp.container.venues) }
    val nav = LocalNav.current
    val message = rememberMessage()
    val requireLogin = rememberRequireLogin()
    val state by vm.state.collectAsState()

    Screen("Watch party", onBack = nav::popBackStack) {
        StateContent(state, { vm.load() }, errorTitle = "Could not load the watch party") { p ->
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                // Match card
                CardBox(color = Blue, onClick = { nav.navigate(Routes.match(p.match.id)) }) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Crest(p.match.homeTeam, 44.dp)
                        Text("vs", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp))
                        Crest(p.match.awayTeam, 44.dp)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("${p.match.homeTeam.name} vs ${p.match.awayTeam.name}", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Text(formatDateTime(p.match.kickoffAt), color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(12.dp))

                // Venue row
                CardBox(onClick = { nav.navigate(Routes.venue(p.venue.id)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Place, null, tint = Blue)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.venue.name, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("${p.venue.area ?: p.venue.city}  |  Starts ${formatTimeWithZone(p.startsAt)}", color = Muted, fontSize = 12.sp)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Muted)
                    }
                }

                // Attendance count
                Spacer(Modifier.height(20.dp))
                if (p.cancelled) Pill("CANCELLED", Garnet)
                Text("${p.attendeeCount}", color = Garnet, fontSize = 44.sp, fontWeight = FontWeight.Bold)
                Text("fans plan to attend" + (p.capacity?.let { " · capacity $it" } ?: ""), color = Muted)
                Spacer(Modifier.height(20.dp))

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
                Spacer(Modifier.height(12.dp))
                Text(
                    "Attending is a non-binding intention, not a ticket. Only the total is public.",
                    color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center,
                )
            }
        }
    }
}
