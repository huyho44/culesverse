package vn.hcmut.culesverse.ui.venues

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.MyReview
import vn.hcmut.culesverse.domain.model.Review
import vn.hcmut.culesverse.domain.model.Screening
import vn.hcmut.culesverse.domain.model.VenueDetail
import vn.hcmut.culesverse.domain.repository.ModerationRepository
import vn.hcmut.culesverse.domain.repository.VenueRepository
import vn.hcmut.culesverse.ui.common.combineResults
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.Routes
import vn.hcmut.culesverse.ui.common.BlueButton
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.LightButton
import vn.hcmut.culesverse.ui.common.LoadViewModel
import vn.hcmut.culesverse.ui.common.Pill
import vn.hcmut.culesverse.ui.common.Rating
import vn.hcmut.culesverse.ui.common.ReportDialog
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.SectionTitle
import vn.hcmut.culesverse.ui.common.StarPicker
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.UiState
import vn.hcmut.culesverse.ui.common.formatDateTime
import vn.hcmut.culesverse.ui.common.rememberMessage
import vn.hcmut.culesverse.ui.rememberRequireLogin
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Gold
import vn.hcmut.culesverse.ui.theme.Ink
import vn.hcmut.culesverse.ui.theme.Line
import vn.hcmut.culesverse.ui.theme.Muted

data class VenueData(val venue: VenueDetail, val reviews: List<Review>)

/** FR-11 details + FR-14 reviews. */
class VenueDetailViewModel(
    private val id: String,
    private val venueRepo: VenueRepository,
    private val moderationRepo: ModerationRepository,
) : LoadViewModel<VenueData>({
    combineResults {
        val reviews = async { venueRepo.reviews(id) }
        VenueData(venueRepo.venue(id).getOrThrow(), reviews.await().getOrThrow())
    }
}) {
    /** First review: POST. Already reviewed: PATCH (design-changes.md A-03). */
    fun saveReview(mine: MyReview?, rating: Int, text: String?, onResult: (String) -> Unit) {
        viewModelScope.launch {
            venueRepo.saveReview(id, mine?.id, rating, text)
                .onSuccess { onResult("Review saved"); load(showSpinner = false) }
                .onFailure { onResult(it.message ?: "Could not save the review") }
        }
    }

    fun report(reviewId: String, reason: String, note: String?, onResult: (String) -> Unit) {
        viewModelScope.launch {
            moderationRepo.report("REVIEW", reviewId, reason, note)
                .onSuccess { onResult("Reported. A moderator will check it.") }
                .onFailure { onResult(it.message ?: "Could not report") }
        }
    }
}

/** Figma 06: Venue details. */
@Composable
fun VenueDetailScreen(id: String) {
    val vm: VenueDetailViewModel = viewModel(key = "venue-$id") { VenueDetailViewModel(id, CulesApp.container.venues, CulesApp.container.moderation) }
    val nav = LocalNav.current
    val context = LocalContext.current
    val message = rememberMessage()
    val requireLogin = rememberRequireLogin()
    val state by vm.state.collectAsState()
    var writing by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf<String?>(null) } // review id

    val title = (state as? UiState.Success)?.data?.venue?.name ?: "Venue"
    Screen(title, onBack = nav::popBackStack) {
        StateContent(state, { vm.load() }, errorTitle = "Could not load the venue") { (v, reviews) ->
            Column(Modifier.verticalScroll(rememberScrollState())) {
                // Banner: garnet stripes on the blue bar colour, as in the design
                Row(Modifier.fillMaxWidth().height(110.dp).background(Blue).padding(horizontal = 40.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    repeat(4) { Box(Modifier.width(40.dp).fillMaxHeight().background(Garnet)) }
                }
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(listOfNotNull(v.address, v.area).joinToString(", "), color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Rating(v.avgRating, v.reviewCount)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        BlueButton("Directions", {
                            // Opens the maps app; the location never leaves the device (NFR-07)
                            val uri = "geo:${v.latitude},${v.longitude}?q=${v.latitude},${v.longitude}(${v.name})".toUri()
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }.onFailure { message("No maps app installed") }
                        }, Modifier.weight(1f), icon = Icons.Filled.Directions)
                        LightButton(if (v.myReview == null) "Write a review" else "Edit review", { requireLogin { writing = true } }, Modifier.weight(1f))
                    }
                    if (v.myReview?.status == "HIDDEN") {
                        Text("Your review was hidden by a moderator.", color = Garnet, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                    }

                    SectionTitle("Upcoming screenings")
                    if (v.screenings.isEmpty()) Text("No screenings scheduled.", color = Muted)
                    v.screenings.forEach { s -> ScreeningRow(s) { nav.navigate(Routes.party(s.watchPartyId)) } }

                    SectionTitle("Reviews")
                    if (reviews.isEmpty()) Text("No reviews yet. Be the first!", color = Muted)
                    reviews.forEach { r -> ReviewRow(r) { requireLogin { reporting = r.id } } }
                }
            }
            if (writing) {
                ReviewDialog(v.myReview, onDismiss = { writing = false }) { rating, text ->
                    writing = false
                    vm.saveReview(v.myReview, rating, text, message)
                }
            }
        }
    }
    reporting?.let { reviewId ->
        ReportDialog(onDismiss = { reporting = null }) { reason, note ->
            reporting = null
            vm.report(reviewId, reason, note, message)
        }
    }
}

@Composable
private fun ScreeningRow(s: Screening, onClick: () -> Unit) {
    CardBox(Modifier.padding(bottom = 8.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CalendarMonth, null, tint = Blue)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("${s.match.homeTeam.name} vs ${s.match.awayTeam.name}", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(formatDateTime(s.startsAt), color = Muted, fontSize = 12.sp)
            }
            Pill("${s.attendeeCount} GOING", Gold, Ink)
        }
    }
}

@Composable
private fun ReviewRow(r: Review, onReport: () -> Unit) {
    Column(Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(r.author.displayName, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Rating(r.rating.toDouble(), 0, showCount = false)
            IconButton(onClick = onReport) { Icon(Icons.Filled.Flag, "Report", tint = Muted) }
        }
        r.content?.let { Text(it, fontSize = 14.sp) }
        HorizontalDivider(color = Line, modifier = Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun ReviewDialog(mine: MyReview?, onDismiss: () -> Unit, onSave: (Int, String?) -> Unit) {
    var rating by remember { mutableIntStateOf(mine?.rating ?: 5) }
    var text by remember { mutableStateOf(mine?.content.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (mine == null) "Write a review" else "Edit your review") },
        text = {
            Column {
                StarPicker(rating) { rating = it }
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 1000) text = it },
                    label = { Text("Your experience (optional)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { Button(onClick = { onSave(rating, text.trim().ifEmpty { null }) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
