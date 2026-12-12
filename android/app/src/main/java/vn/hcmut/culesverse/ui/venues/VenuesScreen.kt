package vn.hcmut.culesverse.ui.venues

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.Cached
import vn.hcmut.culesverse.domain.model.MatchSummary
import vn.hcmut.culesverse.domain.model.VenueSummary
import vn.hcmut.culesverse.domain.model.WatchParty
import vn.hcmut.culesverse.domain.repository.MatchRepository
import vn.hcmut.culesverse.domain.repository.VenueRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.Routes
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.EmptyState
import vn.hcmut.culesverse.ui.common.FilterPill
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.SectionTitle
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.UiState
import vn.hcmut.culesverse.ui.common.asApiError
import vn.hcmut.culesverse.ui.common.asRefreshingState
import vn.hcmut.culesverse.ui.common.failedWith
import vn.hcmut.culesverse.ui.common.rememberMessage
import vn.hcmut.culesverse.ui.common.reloading
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Card
import vn.hcmut.culesverse.ui.theme.Muted

/** Cities with venues. The admin venue form offers the same list, so a new venue shows up under one of them. */
val CITIES = listOf("Ho Chi Minh City", "Hanoi")

/**
 * The Venues tab (change log M-09): the next match, the city's watch parties, then its venues
 * (FR-10, FR-12). Opened from a match page, [focusMatchId] is that match: it replaces the next match
 * and the "This match" filter starts on. With the filter on, venues showing the match come first.
 *
 * Three separate loads: only the venue list decides the state of the screen, so it still works
 * offline from the copy saved on the device (NFR-02/03) when the match or the parties do not load.
 * Only the city goes to the server; the device location is used locally for distances (NFR-07).
 */
class VenuesViewModel(
    private val focusMatchId: String?,
    private val venueRepo: VenueRepository,
    private val matchRepo: MatchRepository,
) : ViewModel() {
    private val _venues = MutableStateFlow<UiState<List<VenueSummary>>>(UiState.Loading)
    val venues = _venues.asStateFlow()
    private val _parties = MutableStateFlow<UiState<List<WatchParty>>>(UiState.Loading)
    val parties = _parties.asStateFlow()

    var city by mutableStateOf(CITIES.first())
        private set
    var match by mutableStateOf<MatchSummary?>(null) // the card at the top; null = not loaded or none planned
        private set
    var matchFilter by mutableStateOf(focusMatchId != null)
        private set
    var myLocation by mutableStateOf<Location?>(null) // "Near me"; kept here so it is still on after visiting a venue
    private var loadedFilter = focusMatchId != null // the filter of the venues on screen
    private var cityChosen = false
    private var shownBefore = false
    private var venuesJob: Job? = null
    private var partiesJob: Job? = null

    init {
        viewModelScope.launch {
            // Reopen on the last city the user looked at, before anything is asked for a city.
            val lastCity = venueRepo.savedVenues()?.data?.city
            if (!cityChosen) {
                if (lastCity != null) city = lastCity
                load()
            }
        }
    }

    /** Retry keeps what is on screen; changing the city clears it first ([clear]). */
    fun load(clear: Boolean = false, showProgress: Boolean = true) {
        loadMatch()
        loadVenues(clear, showProgress)
        loadParties(clear)
    }

    /** Back from a party or another tab: refresh the counts quietly. The first call is skipped: init already loads. */
    fun onScreenResumed() {
        if (shownBefore) load(showProgress = false) else shownBefore = true
    }

    fun changeCity(newCity: String) {
        cityChosen = true
        city = newCity
        load(clear = true)
    }

    /** "This match": venues showing the match of the card come first, or back to the plain list. */
    fun toggleMatchFilter() {
        if (!matchFilter && focusMatchId == null && match == null) return
        matchFilter = !matchFilter
        loadVenues()
    }

    private fun loadMatch() {
        // The list on screen is filtered by this match: do not swap it for the next one meanwhile.
        if (focusMatchId == null && matchFilter) return
        viewModelScope.launch {
            if (focusMatchId != null) {
                matchRepo.match(focusMatchId).onSuccess { match = it }
            } else {
                matchRepo.matches("upcoming", limit = 5) // "upcoming" also lists postponed matches
                    .onSuccess { page ->
                        // The filter may have been switched on while this was loading.
                        if (!matchFilter) match = page.items.firstOrNull { it.status == "SCHEDULED" }
                    }
            }
        }
    }

    private fun loadVenues(clear: Boolean = false, showProgress: Boolean = true) {
        venuesJob?.cancel() // a late answer for another city or filter must not replace this one
        _venues.value = if (clear) UiState.Loading else _venues.value.reloading(showProgress)
        val filter = matchFilter
        val matchId = if (filter) focusMatchId ?: match?.id else null
        venuesJob = viewModelScope.launch {
            if (!filter && _venues.value is UiState.Loading) showSaved()
            venueRepo.venues(city, matchId)
                .onSuccess {
                    _venues.value = UiState.Success(it)
                    loadedFilter = filter
                }
                .onFailure {
                    _venues.value = _venues.value.failedWith(it.asApiError())
                    // The old list stays on screen, so the filter button must say what that list is.
                    if (_venues.value is UiState.Success) matchFilter = loadedFilter
                }
        }
    }

    private suspend fun showSaved() {
        val saved = venueRepo.savedVenues() ?: return
        if (saved.data.city != city) return
        _venues.value = Cached(saved.data.venues, saved.savedAt).asRefreshingState()
        loadedFilter = false // only the list without a filter is saved
    }

    private fun loadParties(clear: Boolean) {
        partiesJob?.cancel()
        _parties.value = if (clear) UiState.Loading else _parties.value.reloading(showProgress = false)
        partiesJob = viewModelScope.launch {
            venueRepo.watchParties(city, focusMatchId)
                .onSuccess { _parties.value = UiState.Success(it) }
                .onFailure { _parties.value = _parties.value.failedWith(it.asApiError()) }
        }
    }
}

/**
 * Figma 05: Venues. As a tab it has no back arrow; opened from a match ("Watch parties") it
 * receives [onBack], so the user can return to that match.
 */
@Composable
fun VenuesScreen(matchId: String?, onBack: (() -> Unit)? = null) {
    val vm: VenuesViewModel = viewModel(key = "venues-$matchId") { VenuesViewModel(matchId, CulesApp.container.venues, CulesApp.container.matches) }
    val nav = LocalNav.current
    val context = LocalContext.current
    val message = rememberMessage()
    val venuesState by vm.venues.collectAsState()
    val partiesState by vm.parties.collectAsState()
    var pickCity by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.onScreenResumed() }

    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.myLocation = if (granted) lastKnownLocation(context) else null
        if (vm.myLocation == null) message(if (granted) "Location not available yet" else "Location permission denied")
    }

    Screen("Venues", onBack = onBack) {
        CityCard(vm.city) { pickCity = true }
        StateContent(venuesState, { vm.load() }, errorTitle = "Could not load venues") { venues ->
            val match = vm.match
            val distanceOf: ((VenueSummary) -> Double)? = vm.myLocation?.let { here -> { v -> distanceKm(here, v) } }
            val ordered = orderVenues(venues, distanceOf)
            LazyColumn(
                contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (match != null) item(key = "match") {
                    val summary = (partiesState as? UiState.Success)?.let { partySummary(it.data, match.id, vm.city) }
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        MatchCard(match, if (matchId == null) "NEXT MATCH" else "THIS MATCH", summary) {
                            nav.navigate(Routes.match(match.id))
                        }
                    }
                }
                item(key = "parties") {
                    SectionTitle(if (matchId == null) "Watch parties" else "Watch parties for this match", Modifier.padding(horizontal = 16.dp))
                    PartiesRow(
                        partiesState, vm.city,
                        // The party list has no coordinates; the venue list does.
                        distance = { party -> venues.firstOrNull { it.id == party.venue.id }?.let { v -> distanceOf?.invoke(v) } },
                        onRetry = { vm.load() },
                        onOpen = { nav.navigate(Routes.party(it.id)) },
                    )
                }
                item(key = "filters") {
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        SectionTitle("All venues")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (match != null || matchId != null) FilterPill("This match", selected = vm.matchFilter, onClick = vm::toggleMatchFilter)
                            FilterPill("Near me", selected = vm.myLocation != null) {
                                if (vm.myLocation != null) vm.myLocation = null
                                else locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                            }
                        }
                    }
                }
                if (ordered.isEmpty()) item(key = "empty") {
                    EmptyState(
                        Icons.Filled.Place, "No venues found",
                        "No published venues in ${vm.city} yet. Try another city.",
                        actionLabel = "Change city", onAction = { pickCity = true },
                    )
                }
                items(ordered, key = { it.id }) { v ->
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        VenueRow(v, match, distanceOf?.invoke(v)) { nav.navigate(Routes.venue(v.id)) }
                    }
                }
            }
        }
    }

    if (pickCity) {
        AlertDialog(
            onDismissRequest = { pickCity = false },
            title = { Text("Choose a city") },
            text = {
                Column {
                    CITIES.forEach { c ->
                        Text(c, fontSize = 16.sp, modifier = Modifier.fillMaxWidth().clickable { pickCity = false; vm.changeCity(c) }.padding(vertical = 12.dp))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickCity = false }) { Text("Close") } },
        )
    }
}

/** The swipeable watch parties with their own loading, empty and error states, so the venues below never wait for them. */
@Composable
private fun PartiesRow(
    state: UiState<List<WatchParty>>,
    city: String,
    distance: (WatchParty) -> Double?,
    onRetry: () -> Unit,
    onOpen: (WatchParty) -> Unit,
) {
    val side = Modifier.padding(horizontal = 16.dp)
    when (state) {
        is UiState.Loading -> Box(side.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(12.dp)).background(Card))
        is UiState.Error -> CardBox(side) {
            Text("Could not load watch parties", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = onRetry) { Text("Retry") }
        }
        is UiState.Success -> if (state.data.isEmpty()) {
            CardBox(side) {
                Text("No watch party in $city yet", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("Browse the venues below or check another city.", color = Muted, fontSize = 13.sp)
            }
        } else {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(state.data, key = { it.id }) { party -> PartyCard(party, distance(party)) { onOpen(party) } }
            }
        }
    }
}

@Composable
private fun CityCard(city: String, onChange: () -> Unit) {
    Row(
        Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp).fillMaxWidth()
            .clip(CircleShape).background(Card).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Place, null, tint = Blue)
        Spacer(Modifier.width(10.dp))
        Text(city, fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        Text("Change", color = Blue, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onChange))
    }
}

private fun distanceKm(from: Location, v: VenueSummary): Double {
    val result = FloatArray(1)
    Location.distanceBetween(from.latitude, from.longitude, v.latitude, v.longitude, result)
    return result[0] / 1000.0
}

/** Last known position from any provider; good enough to sort venues by distance. */
@SuppressLint("MissingPermission") // only called after the permission was granted
private fun lastKnownLocation(context: Context): Location? {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    return lm.getProviders(true).mapNotNull { lm.getLastKnownLocation(it) }.maxByOrNull { it.time }
}
