package vn.hcmut.culesverse.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.AdminHighlight
import vn.hcmut.culesverse.domain.model.HighlightDraft
import vn.hcmut.culesverse.domain.repository.AdminRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.EmptyState
import vn.hcmut.culesverse.ui.common.ListPadding
import vn.hcmut.culesverse.ui.common.NewsImage
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.formatDate
import vn.hcmut.culesverse.ui.common.loadMoreItem
import vn.hcmut.culesverse.ui.common.rememberMessage
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Muted

/** FR-25: add or edit the video of a match, then publish or withdraw it. One ViewModel per status tab. */
class AdminHighlightsViewModel(status: String, private val repo: AdminRepository) :
    AdminContentViewModel<AdminHighlight, HighlightDraft>({ cursor -> repo.highlights(status, cursor) }) {

    override suspend fun send(id: String?, draft: HighlightDraft) =
        (if (id == null) repo.createHighlight(draft) else repo.updateHighlight(id, draft)).map { SavedItem(it.id, it.status) }

    override suspend fun sendStatus(id: String, status: String) = repo.setHighlightStatus(id, status)
}

/**
 * Opened from Profile > Manage content > Match highlights. Most videos are found by the server's
 * import (A-16); here an administrator withdraws a wrong one or adds one the import did not find.
 */
@Composable
fun AdminHighlightsScreen() {
    val nav = LocalNav.current
    // Starts on Published: imported videos are there, and withdrawing one is the usual task.
    var tab by rememberSaveable { mutableIntStateOf(1) }
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<AdminHighlight?>(null) }
    val status = STATUSES[tab].first
    val vm: AdminHighlightsViewModel =
        viewModel(key = "admin-highlights-$status") { AdminHighlightsViewModel(status, CulesApp.container.admin) }
    val message = rememberMessage()
    val state by vm.state.collectAsState()
    // An action in another tab may have moved videos here.
    LaunchedEffect(status) { vm.refresh(showProgress = false) }

    Screen("Manage highlights", onBack = nav::popBackStack, actions = {
        IconButton(onClick = { creating = true }) { Icon(Icons.Filled.Add, "New highlight", tint = Color.White) }
    }) {
        StatusTabsOrSelection(vm, tab, { tab = it }, message)
        StateContent(state, { vm.refresh() }, errorTitle = "Could not load highlights") { list ->
            if (list.items.isEmpty()) {
                EmptyState(Icons.Filled.SmartDisplay, "Nothing here", "No highlights with this status.", "New highlight") { creating = true }
                return@StateContent
            }
            // A new video is added above the others: show it (the list otherwise keeps its position).
            val listState = rememberLazyListState()
            LaunchedEffect(list.items.first().id) { listState.scrollToItem(0) }
            LazyColumn(state = listState, contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(list.items, key = { it.id }) { h ->
                    AdminHighlightCard(h, vm.cardClicks(h.id) { editing = h }, onEdit = { editing = h }) { vm.setStatus(h.id, it, message) }
                }
                loadMoreItem(list, vm::loadMore)
            }
        }
    }

    if (creating || editing != null) {
        val initial = editing
        val close = { creating = false; editing = null; vm.clearSaveError() }
        HighlightEditorDialog(initial, vm.saving, vm.saveError, onDismiss = close) { draft, publish ->
            vm.save(initial?.id, draft, publish) { result -> close(); message(result) }
        }
    }
}

@Composable
private fun AdminHighlightCard(h: AdminHighlight, clicks: CardClicks, onEdit: () -> Unit, onSetStatus: (String) -> Unit) {
    CardBox(color = cardColor(clicks), onClick = clicks.onClick, onLongClick = clicks.onLongClick) {
        Row {
            NewsImage(h.thumbnailUrl, Modifier.size(width = 96.dp, height = 54.dp).clip(RoundedCornerShape(8.dp)), stripes = 2)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(h.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                h.match?.let {
                    Text("${it.homeTeam.name} vs ${it.awayTeam.name} · ${formatDate(it.kickoffAt)}", fontSize = 12.sp)
                }
                Text(h.sourceName, color = Muted, fontSize = 12.sp)
            }
        }
        Text(h.videoUrl, color = Blue, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(8.dp))
        EditAndStatusButtons(h.status, onEdit, onSetStatus)
    }
}
