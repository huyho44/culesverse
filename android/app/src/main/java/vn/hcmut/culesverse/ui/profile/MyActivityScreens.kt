package vn.hcmut.culesverse.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.MyVenueReview
import vn.hcmut.culesverse.domain.model.WatchParty
import vn.hcmut.culesverse.domain.repository.ProfileRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.Routes
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.ChipRow
import vn.hcmut.culesverse.ui.common.EmptyState
import vn.hcmut.culesverse.ui.common.ListPadding
import vn.hcmut.culesverse.ui.common.PagedViewModel
import vn.hcmut.culesverse.ui.common.Pill
import vn.hcmut.culesverse.ui.common.Rating
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.formatDate
import vn.hcmut.culesverse.ui.common.formatDateTime
import vn.hcmut.culesverse.ui.common.loadMoreItem
import vn.hcmut.culesverse.ui.openTab
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Gold
import vn.hcmut.culesverse.ui.theme.Ink
import vn.hcmut.culesverse.ui.theme.Muted
import vn.hcmut.culesverse.ui.venues.matchName

/*
 * The user's watch parties and reviews, opened from the Profile tab (change log A-19, M-13).
 * Both lists reload quietly when the user comes back from a party or a venue, where they may have
 * cancelled the registration or edited the review.
 */

class MyWatchPartiesViewModel(upcoming: Boolean, repo: ProfileRepository) :
    PagedViewModel<WatchParty>({ cursor -> repo.watchParties(upcoming, cursor) })

class MyReviewsViewModel(repo: ProfileRepository) :
    PagedViewModel<MyVenueReview>({ cursor -> repo.reviews(cursor) })

/** FR-13: every party the user registered for, also a cancelled one (FR-26). */
@Composable
fun MyWatchPartiesScreen() {
    val nav = LocalNav.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val upcoming = tab == 0
    val vm: MyWatchPartiesViewModel = viewModel(key = "my-parties-$upcoming") {
        MyWatchPartiesViewModel(upcoming, CulesApp.container.profile)
    }
    val state by vm.state.collectAsState()
    LaunchedEffect(upcoming) { vm.refresh(showProgress = false) }

    Screen("Your watch parties", onBack = nav::popBackStack) {
        ChipRow(listOf("Upcoming", "Past"), tab, { tab = it })
        StateContent(state, vm::refresh, errorTitle = "Could not load your watch parties") { list ->
            if (list.items.isEmpty()) {
                if (upcoming) NoUpcomingParties { nav.openTab(Routes.VENUES) }
                else EmptyState(Icons.Filled.CalendarMonth, "No past watch parties", "Parties you registered for appear here after they start.")
                return@StateContent
            }
            LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(list.items, key = { it.id }) { party -> MyPartyCard(party, upcoming) { nav.navigate(Routes.party(party.id)) } }
                loadMoreItem(list, vm::loadMore)
            }
        }
    }
}

@Composable
private fun NoUpcomingParties(onFind: () -> Unit) =
    EmptyState(Icons.Filled.CalendarMonth, "No upcoming watch parties", "Find a place to watch the next match with other fans.", "Find a venue", onFind)

@Composable
private fun MyPartyCard(party: WatchParty, upcoming: Boolean, onClick: () -> Unit) {
    CardBox(onClick = onClick) {
        Text(matchName(party.match), fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(party.title, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(listOfNotNull(party.venue.name, party.venue.area).joinToString(" · "), color = Muted, fontSize = 13.sp)
        Text(formatDateTime(party.startsAt), color = Muted, fontSize = 13.sp)
        if (party.cancelled || upcoming) {
            Spacer(Modifier.height(8.dp))
            if (party.cancelled) Pill("CANCELLED", Garnet) else Pill("${party.attendeeCount} GOING", Gold, Ink)
        }
    }
}

/** FR-14: the user's reviews. Tapping one opens the venue, where it can be edited. */
@Composable
fun MyReviewsScreen() {
    val nav = LocalNav.current
    val vm: MyReviewsViewModel = viewModel { MyReviewsViewModel(CulesApp.container.profile) }
    val state by vm.state.collectAsState()
    LaunchedEffect(Unit) { vm.refresh(showProgress = false) }

    Screen("Your venue reviews", onBack = nav::popBackStack) {
        StateContent(state, vm::refresh, errorTitle = "Could not load your reviews") { list ->
            if (list.items.isEmpty()) {
                EmptyState(Icons.Filled.Star, "No reviews yet", "Tell other fans what a venue is like.", "Find a venue") {
                    nav.openTab(Routes.VENUES)
                }
                return@StateContent
            }
            LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(list.items, key = { it.id }) { review -> MyReviewCard(review) { nav.navigate(Routes.venue(review.venue.id)) } }
                loadMoreItem(list, vm::loadMore)
            }
        }
    }
}

@Composable
private fun MyReviewCard(review: MyVenueReview, onClick: () -> Unit) {
    CardBox(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(review.venue.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Rating(review.rating.toDouble(), 0, showCount = false)
        }
        review.content?.let { Text(it, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp)) }
        Text(formatDate(review.createdAt), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        if (review.status == "HIDDEN") Text("Your review was hidden by a moderator.", color = Garnet, fontSize = 13.sp)
    }
}
