package vn.hcmut.culesverse.ui.admin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import vn.hcmut.culesverse.domain.model.AdminVenue
import vn.hcmut.culesverse.domain.model.MapPlace
import vn.hcmut.culesverse.domain.model.PhotoChange
import vn.hcmut.culesverse.domain.model.VenueDraft
import vn.hcmut.culesverse.ui.common.FilterPill
import vn.hcmut.culesverse.ui.common.NewsImage
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Muted
import vn.hcmut.culesverse.ui.venues.CITIES
import vn.hcmut.culesverse.ui.venues.openMap

// =====================================================================
// Rules (pure functions, unit tested in VenueFormTest)
// =====================================================================

/** The text to search on the map; null while there is no address. */
internal fun locationQuery(address: String, area: String, city: String): String? =
    if (address.isBlank()) null
    else listOf(address, area, city, "Vietnam").map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", ")

private val COORDINATES = Regex("""(-?\d{1,3}(?:\.\d+)?)\s*,\s*(-?\d{1,3}(?:\.\d+)?)""")

/** "10.776889, 106.700806", as Google Maps copies it; null when it is not a point on the map. */
internal fun parseCoordinates(text: String): Pair<Double, Double>? {
    val (lat, lng) = COORDINATES.matchEntire(text.trim())?.destructured ?: return null
    return (lat.toDouble() to lng.toDouble()).takeIf { (a, b) -> a in -90.0..90.0 && b in -180.0..180.0 }
}

// =====================================================================
// Form
// =====================================================================

/** State of the search for the typed address. */
private sealed interface Lookup {
    data object NoAddress : Lookup
    data object Searching : Lookup
    data class Found(val place: MapPlace) : Lookup
    data class Failed(val reason: String) : Lookup
}

private const val TYPING_PAUSE_MS = 800L

/**
 * FR-26: a new venue, or the fields of [initial] to change (its status stays as it is).
 * Name, city and address are required. The coordinates behind directions and distance (FR-10/11)
 * are looked up from the address; typing them is only the fallback.
 */
@Composable
internal fun VenueDialog(
    initial: AdminVenue?,
    saving: Boolean,
    error: String?,
    locate: suspend (String) -> Result<MapPlace?>,
    onDismiss: () -> Unit,
    onSave: (VenueDraft, PhotoChange) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var city by remember { mutableStateOf(initial?.city ?: CITIES.first()) }
    var area by remember { mutableStateOf(initial?.area ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var photo by remember { mutableStateOf<PhotoChange>(PhotoChange.Keep) }

    val query = locationQuery(address, area, city)
    val savedQuery = remember { query }
    val savedPlace = remember { initial?.let { MapPlace(it.latitude, it.longitude, "Saved position", exact = true) } }
    var lookup by remember { mutableStateOf<Lookup>(Lookup.NoAddress) }
    var manual by remember { mutableStateOf<String?>(null) } // not null: the admin types the coordinates

    // Restarts whenever the address changes, which also cancels the search for the previous one.
    LaunchedEffect(query) {
        lookup = when {
            query == null -> Lookup.NoAddress
            savedPlace != null && query == savedQuery -> Lookup.Found(savedPlace)
            else -> {
                lookup = Lookup.Searching
                delay(TYPING_PAUSE_MS)
                locate(query).fold(
                    onSuccess = { if (it != null) Lookup.Found(it) else Lookup.Failed("Address not found on the map. Check the spelling.") },
                    onFailure = { Lookup.Failed(it.message ?: "Could not search for the address.") },
                )
            }
        }
    }

    val typed = manual
    val point = if (typed != null) parseCoordinates(typed)
    // A place without a street is only the middle of a district or city: it would send fans to the wrong spot.
    else (lookup as? Lookup.Found)?.place?.takeIf { it.exact }?.let { it.latitude to it.longitude }
    val draft = if (name.isNotBlank() && address.isNotBlank() && point != null) {
        VenueDraft(
            name.trim(), address.trim(), city, area.trim().ifEmpty { null }, point.first, point.second,
            phone = phone.trim().ifEmpty { null },
            description = description.trim().ifEmpty { null },
        )
    } else null

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(if (initial == null) "New venue" else "Edit venue") },
        text = {
            Column {
                // Above the scrolling fields, so it is visible wherever the admin has scrolled to.
                if (error != null) Text(error, color = Garnet, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    PhotoField(initial?.imageUrl, photo) { photo = it }
                    OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("City", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CITIES.forEach { c -> FilterPill(c, c == city) { city = c } }
                    }
                    OutlinedTextField(
                        address, { address = it }, label = { Text("Address") },
                        placeholder = { Text("House number and street") }, modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(area, { area = it }, label = { Text("Area (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    LocationField(lookup, typed, point) { manual = it }
                    OutlinedTextField(
                        phone, { phone = it }, label = { Text("Phone (optional)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        description, { description = it }, label = { Text("Description (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { draft?.let { onSave(it, photo) } }, enabled = draft != null && !saving) {
                Text(if (saving) "Saving…" else if (initial == null) "Create draft" else "Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") } },
    )
}

/** The photo as fans will see it. Android's photo picker needs no permission: the app only gets the chosen picture. */
@Composable
private fun PhotoField(current: String?, change: PhotoChange, onChange: (PhotoChange) -> Unit) {
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) onChange(PhotoChange.Upload(uri.toString())) // null: closed without choosing
    }
    val shown = when (change) {
        PhotoChange.Keep -> current
        PhotoChange.Remove -> null
        is PhotoChange.Upload -> change.uri
    }
    NewsImage(shown, Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(12.dp)))
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }) {
            Text(if (shown == null) "Choose photo" else "Change photo")
        }
        if (shown != null) TextButton(onClick = { onChange(PhotoChange.Remove) }) { Text("Remove", color = Garnet) }
    }
}

/** Where the address was found, with a link to check it. [manual] is the typed coordinates, null when the address is used. */
@Composable
private fun LocationField(lookup: Lookup, manual: String?, point: Pair<Double, Double>?, onManualChange: (String?) -> Unit) {
    val context = LocalContext.current
    Spacer(Modifier.height(6.dp))
    if (manual != null) {
        OutlinedTextField(
            manual, onManualChange, label = { Text("Coordinates") }, singleLine = true,
            placeholder = { Text("10.776889, 106.700806") }, isError = manual.isNotBlank() && point == null,
            supportingText = { Text("Google Maps: long-press the place, then copy the numbers.") }, modifier = Modifier.fillMaxWidth(),
        )
    } else {
        when (lookup) {
            Lookup.NoAddress -> Text("The map position is found from the address.", color = Muted, fontSize = 12.sp)
            Lookup.Searching -> Text("Finding the address on the map…", color = Muted, fontSize = 12.sp)
            is Lookup.Failed -> Text(lookup.reason, color = Garnet, fontSize = 12.sp)
            is Lookup.Found -> {
                if (lookup.place.exact) Text("On the map: ${lookup.place.label}", fontSize = 12.sp)
                else Text("Street not found, only ${lookup.place.label}. Correct the address or set the point by hand.", color = Garnet, fontSize = 12.sp)
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (point != null) TextButton(onClick = { openMap(context, point.first, point.second) }) { Text("Check on map") }
        TextButton(onClick = { onManualChange(if (manual == null) "" else null) }) {
            Text(if (manual == null) "Set by hand" else "Use address")
        }
    }
}
