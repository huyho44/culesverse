package vn.hcmut.culesverse.ui.admin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.AdminVenue
import vn.hcmut.culesverse.domain.model.AdminWatchParty
import vn.hcmut.culesverse.domain.model.MatchSummary
import vn.hcmut.culesverse.domain.model.VenueDraft
import vn.hcmut.culesverse.domain.model.WatchPartyDraft
import vn.hcmut.culesverse.domain.repository.AdminRepository
import vn.hcmut.culesverse.domain.repository.MatchRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.common.BlueButton
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.ChipRow
import vn.hcmut.culesverse.ui.common.EmptyState
import vn.hcmut.culesverse.ui.common.FilterPill
import vn.hcmut.culesverse.ui.common.LightButton
import vn.hcmut.culesverse.ui.common.ListPadding
import vn.hcmut.culesverse.ui.common.Pill
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.TextTabs
import vn.hcmut.culesverse.ui.common.UiState
import vn.hcmut.culesverse.ui.common.asApiError
import vn.hcmut.culesverse.ui.common.combineResults
import vn.hcmut.culesverse.ui.common.formatDateTime
import vn.hcmut.culesverse.ui.common.rememberMessage
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Muted
import vn.hcmut.culesverse.ui.venues.CITIES
import java.time.Instant

private val STATUSES = listOf("DRAFT" to "Drafts", "PUBLISHED" to "Published", "WITHDRAWN" to "Withdrawn")

// =====================================================================
// ViewModels
// =====================================================================

/**
 * An admin list filtered by publish status (the Drafts / Published / Withdrawn chips).
 * One ViewModel per list: changing the chip reloads the same ViewModel, so a new draft
 * always appears when the Drafts chip is shown again.
 */
open class StatusListViewModel<T>(private val loader: suspend (status: String) -> Result<List<T>>) : ViewModel() {
    var status by mutableStateOf(STATUSES.first().first)
        private set
    private val _state = MutableStateFlow<UiState<List<T>>>(UiState.Loading)
    val state: StateFlow<UiState<List<T>>> = _state.asStateFlow()
    private var job: Job? = null

    init { load() }

    fun show(newStatus: String) {
        status = newStatus
        load()
    }

    fun load(showSpinner: Boolean = true) {
        if (showSpinner) _state.value = UiState.Loading
        job?.cancel() // a late answer for the previous chip must not replace this one
        job = viewModelScope.launch {
            loader(status)
                .onSuccess { _state.value = UiState.Success(it) }
                .onFailure { _state.value = UiState.Error(it.asApiError()) }
        }
    }

    /** Runs a create / publish / withdraw call, shows its outcome, then refreshes the list. */
    protected fun runAction(success: String, onResult: (String) -> Unit, showDrafts: Boolean = false, action: suspend () -> Result<*>) {
        viewModelScope.launch {
            action()
                .onSuccess {
                    onResult(success)
                    if (showDrafts) show("DRAFT") else load(showSpinner = false)
                }
                .onFailure { onResult(it.message ?: "Could not save") }
        }
    }
}

/** FR-26: venues are created as drafts, then published or withdrawn. */
class AdminVenuesViewModel(private val repo: AdminRepository) :
    StatusListViewModel<AdminVenue>({ status -> repo.venues(status) }) {

    fun create(draft: VenueDraft, onResult: (String) -> Unit) =
        runAction("Venue draft created", onResult, showDrafts = true) { repo.createVenue(draft) }

    fun edit(id: String, draft: VenueDraft, onResult: (String) -> Unit) =
        runAction("Venue saved", onResult) { repo.updateVenue(id, draft) }

    fun setStatus(id: String, status: String, onResult: (String) -> Unit) =
        runAction("Venue ${status.lowercase()}", onResult) { repo.setVenueStatus(id, status) }
}

/** What the "new watch party" form offers: published venues and upcoming matches. */
data class PartyFormOptions(val venues: List<AdminVenue>, val matches: List<MatchSummary>)

/** FR-26: a watch party must reference an existing match and venue; withdrawn = cancelled for registered fans. */
class AdminPartiesViewModel(
    private val repo: AdminRepository,
    private val matchRepo: MatchRepository,
) : StatusListViewModel<AdminWatchParty>({ status -> repo.watchParties(status) }) {

    var options by mutableStateOf<PartyFormOptions?>(null)
        private set

    /** Loads the venue and match choices each time the form opens (both requests run in parallel). */
    fun loadOptions(onError: (String) -> Unit) {
        viewModelScope.launch {
            combineResults {
                val venues = async { repo.venues("PUBLISHED") }
                val matches = async { matchRepo.matches("upcoming", limit = 50) }
                PartyFormOptions(venues.await().getOrThrow(), matches.await().getOrThrow().items)
            }
                .onSuccess { options = it }
                .onFailure { onError(it.message ?: "Could not load venues and matches") }
        }
    }

    fun create(draft: WatchPartyDraft, onResult: (String) -> Unit) =
        runAction("Watch party draft created", onResult, showDrafts = true) { repo.createWatchParty(draft) }

    fun setStatus(id: String, status: String, onResult: (String) -> Unit) =
        runAction("Watch party ${status.lowercase()}", onResult) { repo.setWatchPartyStatus(id, status) }
}

// =====================================================================
// Screen
// =====================================================================

/** Admin screen for FR-26, opened from Profile → "Manage venues & watch parties". */
@Composable
fun AdminVenuesScreen() {
    val nav = LocalNav.current
    val message = rememberMessage()
    var kind by rememberSaveable { mutableIntStateOf(0) } // 0 = venues, 1 = watch parties
    var creating by remember { mutableStateOf(false) }
    val venuesVm: AdminVenuesViewModel = viewModel { AdminVenuesViewModel(CulesApp.container.admin) }
    val partiesVm: AdminPartiesViewModel = viewModel {
        AdminPartiesViewModel(CulesApp.container.admin, CulesApp.container.matches)
    }

    Screen("Manage venues", onBack = nav::popBackStack, actions = {
        IconButton(onClick = { creating = true }) {
            Icon(Icons.Filled.Add, if (kind == 0) "New venue" else "New watch party", tint = Color.White)
        }
    }) {
        TextTabs(listOf("Venues", "Watch parties"), kind) { kind = it }
        if (kind == 0) VenueList(venuesVm, message) { creating = true }
        else PartyList(partiesVm, message) { creating = true }
    }

    if (creating) {
        if (kind == 0) {
            VenueDialog(initial = null, onDismiss = { creating = false }) { draft ->
                creating = false
                venuesVm.create(draft, message)
            }
        } else {
            CreatePartyDialog(partiesVm, message, onDismiss = { creating = false }) { draft ->
                creating = false
                partiesVm.create(draft, message)
            }
        }
    }
}

@Composable
private fun StatusChips(vm: StatusListViewModel<*>) {
    val selected = STATUSES.indexOfFirst { it.first == vm.status }
    ChipRow(STATUSES.map { it.second }, selected) { vm.show(STATUSES[it].first) }
}

/** Publish a draft or a withdrawn item; withdraw a published one. */
@Composable
private fun StatusAction(current: String, onChange: (String) -> Unit) {
    if (current == "PUBLISHED") LightButton("Withdraw", { onChange("WITHDRAWN") }, Modifier.fillMaxWidth())
    else BlueButton("Publish", { onChange("PUBLISHED") }, Modifier.fillMaxWidth())
}

@Composable
private fun VenueList(vm: AdminVenuesViewModel, message: (String) -> Unit, onCreate: () -> Unit) {
    val state by vm.state.collectAsState()
    var editing by remember { mutableStateOf<AdminVenue?>(null) }
    editing?.let { venue ->
        VenueDialog(venue, onDismiss = { editing = null }) { draft ->
            editing = null
            vm.edit(venue.id, draft, message)
        }
    }
    StatusChips(vm)
    StateContent(state, { vm.load() }, errorTitle = "Could not load venues") { venues ->
        if (venues.isEmpty()) {
            EmptyState(Icons.Filled.Place, "Nothing here", "No venues with this status.", "New venue", onCreate)
            return@StateContent
        }
        LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(venues, key = { it.id }) { v ->
                CardBox {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(v.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        TextButton(onClick = { editing = v }) { Text("Edit") }
                    }
                    Text(listOfNotNull(v.address, v.area, v.city).joinToString(" · "), color = Muted, fontSize = 12.sp)
                    if (v.imageUrl == null) Text("No photo: fans see the club stripes.", color = Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    StatusAction(v.status) { vm.setStatus(v.id, it, message) }
                }
            }
        }
    }
}

@Composable
private fun PartyList(vm: AdminPartiesViewModel, message: (String) -> Unit, onCreate: () -> Unit) {
    val state by vm.state.collectAsState()
    StatusChips(vm)
    StateContent(state, { vm.load() }, errorTitle = "Could not load watch parties") { parties ->
        if (parties.isEmpty()) {
            EmptyState(Icons.Filled.Groups, "Nothing here", "No watch parties with this status.", "New watch party", onCreate)
            return@StateContent
        }
        LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(parties, key = { it.id }) { p -> PartyCard(p) { vm.setStatus(p.id, it, message) } }
        }
    }
}

@Composable
private fun PartyCard(p: AdminWatchParty, onStatus: (String) -> Unit) {
    CardBox {
        Text(p.title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        p.match?.let { Text("${it.homeTeam.name} vs ${it.awayTeam.name}", fontSize = 13.sp) }
        Text(listOfNotNull(p.venue?.name, "Starts ${formatDateTime(p.startsAt)}").joinToString(" · "), color = Muted, fontSize = 12.sp)
        Text("${p.attendeeCount} going" + (p.capacity?.let { " · capacity $it" } ?: ""), color = Muted, fontSize = 12.sp)
        // A party at an unpublished venue is hidden from fans even when the party itself is published.
        if (p.venue != null && p.venue.status != "PUBLISHED") {
            Spacer(Modifier.height(6.dp))
            Pill("VENUE NOT PUBLISHED", Garnet)
        }
        if (p.status == "WITHDRAWN") {
            Text("Registered fans see this party as cancelled.", color = Garnet, fontSize = 12.sp)
        }
        Spacer(Modifier.height(8.dp))
        StatusAction(p.status, onStatus)
    }
}

// =====================================================================
// Create dialogs
// =====================================================================

/**
 * FR-26: a new venue, or the fields of [initial] to change (its status stays as it is).
 * Name, city and address are required; the coordinates drive directions and distance (FR-10/11).
 */
@Composable
private fun VenueDialog(initial: AdminVenue?, onDismiss: () -> Unit, onSave: (VenueDraft) -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var city by remember { mutableStateOf(initial?.city ?: CITIES.first()) }
    var area by remember { mutableStateOf(initial?.area ?: "") }
    var latitude by remember { mutableStateOf(initial?.latitude?.toString() ?: "") }
    var longitude by remember { mutableStateOf(initial?.longitude?.toString() ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var imageUrl by remember { mutableStateOf(initial?.imageUrl ?: "") }

    val lat = latitude.trim().toDoubleOrNull()?.takeIf { it in -90.0..90.0 }
    val lng = longitude.trim().toDoubleOrNull()?.takeIf { it in -180.0..180.0 }
    val imageValid = isHttpsOrEmpty(imageUrl)
    val draft = if (name.isNotBlank() && address.isNotBlank() && lat != null && lng != null && imageValid) {
        VenueDraft(
            name.trim(), address.trim(), city, area.trim().ifEmpty { null }, lat, lng,
            phone = phone.trim().ifEmpty { null },
            description = description.trim().ifEmpty { null },
            imageUrl = imageUrl.trim().ifEmpty { null },
        )
    } else null
    val decimal = KeyboardOptions(keyboardType = KeyboardType.Decimal)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New venue" else "Edit venue") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(address, { address = it }, label = { Text("Address") })
                Text("City", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CITIES.forEach { c -> FilterPill(c, c == city) { city = c } }
                }
                OutlinedTextField(area, { area = it }, label = { Text("Area (optional)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        latitude, { latitude = it }, label = { Text("Latitude") }, singleLine = true,
                        isError = latitude.isNotBlank() && lat == null, keyboardOptions = decimal, modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        longitude, { longitude = it }, label = { Text("Longitude") }, singleLine = true,
                        isError = longitude.isNotBlank() && lng == null, keyboardOptions = decimal, modifier = Modifier.weight(1f),
                    )
                }
                Text("Google Maps: long-press the place, then copy the coordinates.", color = Muted, fontSize = 12.sp)
                OutlinedTextField(
                    phone, { phone = it }, label = { Text("Phone (optional)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                )
                OutlinedTextField(description, { description = it }, label = { Text("Description (optional)") }, minLines = 2)
                OutlinedTextField(
                    imageUrl, { imageUrl = it }, label = { Text("Photo link, https://… (optional)") }, singleLine = true,
                    isError = !imageValid, supportingText = if (imageValid) null else { { Text("Not a valid https:// link") } },
                )
            }
        },
        confirmButton = { Button(onClick = { draft?.let(onSave) }, enabled = draft != null) { Text(if (initial == null) "Create draft" else "Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/**
 * FR-26: the admin picks an upcoming match and a published venue, so the party always references
 * existing records. The start time is kick-off minus N minutes, which keeps it in the future.
 */
@Composable
private fun CreatePartyDialog(
    vm: AdminPartiesViewModel,
    message: (String) -> Unit,
    onDismiss: () -> Unit,
    onCreate: (WatchPartyDraft) -> Unit,
) {
    LaunchedEffect(Unit) { vm.loadOptions(message) }
    val options = vm.options
    var matchId by remember { mutableStateOf<String?>(null) }
    var venueId by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var minutesBefore by remember { mutableStateOf("30") }
    var capacity by remember { mutableStateOf("") }
    var organizer by remember { mutableStateOf("") }

    val match = options?.matches?.firstOrNull { it.id == matchId }
    val minutes = minutesBefore.trim().toLongOrNull()?.takeIf { it in 0..600 }
    val startsAt = if (match != null && minutes != null) startTime(match.kickoffAt, minutes) else null
    val capacityValue = capacity.trim().toIntOrNull()?.takeIf { it >= 1 }
    val capacityValid = capacity.isBlank() || capacityValue != null
    val chosenVenue = venueId
    val draft = if (match != null && chosenVenue != null && title.isNotBlank() && startsAt != null && capacityValid) {
        WatchPartyDraft(chosenVenue, match.id, title.trim(), startsAt, organizer.trim().ifEmpty { null }, capacityValue)
    } else null
    val number = KeyboardOptions(keyboardType = KeyboardType.Number)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New watch party") },
        text = {
            if (options == null) {
                Text("Loading venues and matches…", color = Muted)
            } else {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    FormLabel("Match (upcoming)")
                    if (options.matches.isEmpty()) Text("No upcoming match.", color = Muted, fontSize = 13.sp)
                    options.matches.forEach { m ->
                        val label = "${m.homeTeam.name} vs ${m.awayTeam.name}"
                        ChoiceRow(label, formatDateTime(m.kickoffAt), m.id == matchId) {
                            matchId = m.id
                            if (title.isBlank()) title = "$label watch party"
                        }
                    }
                    FormLabel("Venue (published)")
                    if (options.venues.isEmpty()) Text("Publish a venue first.", color = Muted, fontSize = 13.sp)
                    options.venues.forEach { v ->
                        ChoiceRow(v.name, listOfNotNull(v.area, v.city).joinToString(", "), v.id == venueId) { venueId = v.id }
                    }
                    OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(
                        minutesBefore, { minutesBefore = it }, label = { Text("Starts how many minutes before kick-off") },
                        singleLine = true, isError = minutes == null, keyboardOptions = number,
                    )
                    if (startsAt != null) Text("Starts ${formatDateTime(startsAt)}", color = Blue, fontSize = 13.sp)
                    OutlinedTextField(
                        capacity, { capacity = it }, label = { Text("Capacity (optional)") },
                        singleLine = true, isError = !capacityValid, keyboardOptions = number,
                    )
                    OutlinedTextField(organizer, { organizer = it }, label = { Text("Organizer (optional)") }, singleLine = true)
                }
            }
        },
        confirmButton = { Button(onClick = { draft?.let(onCreate) }, enabled = draft != null) { Text("Create draft") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun FormLabel(text: String) {
    Text(text, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
}

/** One radio-button choice (a match or a venue) in the watch party form. */
@Composable
private fun ChoiceRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Muted, fontSize = 12.sp)
        }
    }
}

/** Kick-off minus [minutes], as the ISO 8601 UTC instant the backend expects ("2026-12-06T19:30:00Z"). */
private fun startTime(kickoffAt: String, minutes: Long): String? =
    runCatching { Instant.parse(kickoffAt).minusSeconds(minutes * 60).toString() }.getOrNull()
