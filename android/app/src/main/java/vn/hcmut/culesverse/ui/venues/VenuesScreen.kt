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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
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
import vn.hcmut.culesverse.domain.repository.MatchRepository
import vn.hcmut.culesverse.domain.repository.VenueRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.Routes
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.FilterPill
import vn.hcmut.culesverse.ui.common.EmptyState
import vn.hcmut.culesverse.ui.common.Rating
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.UiState
import vn.hcmut.culesverse.ui.common.asApiError
import vn.hcmut.culesverse.ui.common.asRefreshingState
import vn.hcmut.culesverse.ui.common.failedWith
import vn.hcmut.culesverse.ui.common.reloading
import vn.hcmut.culesverse.ui.common.formatDay
import vn.hcmut.culesverse.ui.common.rememberMessage
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Card
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Green
import vn.hcmut.culesverse.ui.theme.Muted

/** Cities with venues. The admin venue form offers the same list, so a new venue shows up under one of them. */
val CITIES = listOf("Ho Chi Minh City", "Hanoi")

/**
 * FR-10: venues of a city. Optional match filter ("This match"): venues screening it come first.
 * Only the city goes to the server; the device location is used locally for distances (NFR-07).
 * NFR-02: without a match filter the list saved on the device shows first (and the screen opens on
 * its city), then it is refreshed; a failed refresh keeps it on screen (NFR-03).
 */
class VenuesViewModel(
    matchId: String?,
    private val venueRepo: VenueRepository,
    private val matchRepo: MatchRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<UiState<List<VenueSummary>>>(UiState.Loading)
    val state = _state.asStateFlow()

    var city by mutableStateOf(CITIES.first())
        private set
    var match by mutableStateOf<MatchSummary?>(null) // the selected match, or null for no filter
        private set
    private var matchId: String? = matchId
    private var firstLoad = true
    private var job: Job? = null

    init { load() }

    /** Retry keeps the list on screen; changing the city or the filter clears it first ([clear]). */
    fun load(clear: Boolean = false) {
        job?.cancel()
        _state.value = if (clear) UiState.Loading else _state.value.reloading()
        job = viewModelScope.launch {
            val id = matchId
            if (id == null && _state.value is UiState.Loading) showSaved()
            firstLoad = false
            if (id != null && match?.id != id) match = matchRepo.match(id).getOrNull()
            venueRepo.venues(city, id)
                .onSuccess { _state.value = UiState.Success(it) }
                .onFailure { _state.value = _state.value.failedWith(it.asApiError()) }
        }
    }

    private suspend fun showSaved() {
        val saved = venueRepo.savedVenues() ?: return
        if (firstLoad) city = saved.data.city // reopen on the last city the user looked at
        if (saved.data.city == city) _state.value = Cached(saved.data.venues, saved.savedAt).asRefreshingState()
    }

    fun changeCity(newCity: String) {
        firstLoad = false
        city = newCity
        load(clear = true)
    }

    /** "This match": filter by the next Barça match, or remove the filter. */
    fun toggleMatchFilter() {
        if (matchId != null) {
            matchId = null
            match = null
            load(clear = true)
            return
        }
        viewModelScope.launch {
            val next = matchRepo.matches("upcoming", limit = 1).getOrNull()?.items?.firstOrNull()
            matchId = next?.id
            match = next
            load(clear = true)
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
    val state by vm.state.collectAsState()
    var myLocation by remember { mutableStateOf<Location?>(null) }
    var pickCity by remember { mutableStateOf(false) }

    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        myLocation = if (granted) lastKnownLocation(context) else null
        if (myLocation == null) message(if (granted) "Location not available yet" else "Location permission denied")
    }

    Screen("Venues", onBack = onBack) {
        CityCard(vm.city) { pickCity = true }
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterPill("Use my location", selected = myLocation != null) {
                if (myLocation != null) myLocation = null
                else locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
            FilterPill("This match", selected = vm.match != null, onClick = vm::toggleMatchFilter)
        }
        vm.match?.let {
            Text(
                "Showing ${it.homeTeam.name} vs ${it.awayTeam.name}",
                fontWeight = FontWeight.Bold, fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        StateContent(state, { vm.load() }, errorTitle = "Could not load venues") { venues ->
            if (venues.isEmpty()) {
                EmptyState(
                    Icons.Filled.Place, "No venues found",
                    "No published venues match this city yet. Try another city or remove the match filter.",
                    actionLabel = "Change city", onAction = { pickCity = true },
                )
                return@StateContent
            }
            val loc = myLocation
            val sorted = if (loc == null) venues else venues.sortedBy { distanceKm(loc, it) }
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(sorted, key = { _, v -> v.id }) { i, v ->
                    VenueRow(v, if (i % 2 == 0) Blue else Garnet, loc?.let { distanceKm(it, v) }) {
                        nav.navigate(Routes.venue(v.id))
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

/** Coloured square with a pin, name, "District 1 | 0.8 km", rating and next screening. */
@Composable
private fun VenueRow(v: VenueSummary, color: Color, distance: Double?, onClick: () -> Unit) {
    CardBox(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(68.dp).clip(RoundedCornerShape(10.dp)).background(color), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Place, null, tint = Color.White, modifier = Modifier.size(32.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(v.name, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(listOfNotNull(v.area, distance?.let { "%.1f km".format(it) }).joinToString("  |  "), color = Muted, fontSize = 13.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Rating(v.avgRating, v.reviewCount)
                    Spacer(Modifier.width(10.dp))
                    val next = v.nextScreening
                    if (next != null) Text("Screening ${formatDay(next.startsAt)}", color = Green, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    else Text("No watch party yet", color = Muted, fontSize = 13.sp)
                }
            }
        }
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
