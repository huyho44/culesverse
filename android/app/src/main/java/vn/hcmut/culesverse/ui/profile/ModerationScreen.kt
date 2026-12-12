package vn.hcmut.culesverse.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.Author
import vn.hcmut.culesverse.domain.model.QueuedReport
import vn.hcmut.culesverse.domain.repository.ModerationRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.common.Avatar
import vn.hcmut.culesverse.ui.common.BlueButton
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.ChipRow
import vn.hcmut.culesverse.ui.common.EmptyState
import vn.hcmut.culesverse.ui.common.LightButton
import vn.hcmut.culesverse.ui.common.ListPadding
import vn.hcmut.culesverse.ui.common.PagedViewModel
import vn.hcmut.culesverse.ui.common.Pill
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.formatRelative
import vn.hcmut.culesverse.ui.common.humanize
import vn.hcmut.culesverse.ui.common.loadMoreItem
import vn.hcmut.culesverse.ui.common.rememberMessage
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Muted

/** FR-24: moderator report queue. HIDE hides the comment/review; DISMISS keeps it. */
class ModerationViewModel(status: String, private val repo: ModerationRepository) :
    PagedViewModel<QueuedReport>({ cursor -> repo.reportQueue(status, cursor) }) {
    fun decide(reportId: String, action: String, onResult: (String) -> Unit) {
        viewModelScope.launch {
            repo.decide(reportId, action)
                .onSuccess { onResult(if (action == "HIDE") "Content hidden" else "Report dismissed"); refresh() }
                .onFailure { onResult(it.message ?: "Could not save the decision") }
        }
    }

    /** A-18: the report itself stays open, because its text still needs a decision. */
    fun removeAvatar(userId: String, onResult: (String) -> Unit) {
        viewModelScope.launch {
            repo.removeAvatar(userId)
                .onSuccess { onResult("Photo removed"); refresh() }
                .onFailure { onResult(it.message ?: "Could not remove the photo") }
        }
    }
}

private val STATUSES = listOf("PENDING" to "Pending", "ACTIONED" to "Hidden", "DISMISSED" to "Dismissed")

@Composable
fun ModerationScreen() {
    val nav = LocalNav.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Screen("Report queue", onBack = nav::popBackStack) {
        ChipRow(STATUSES.map { it.second }, tab, { tab = it })
        ReportList(STATUSES[tab].first)
    }
}

@Composable
private fun ReportList(status: String) {
    val vm: ModerationViewModel = viewModel(key = "reports-$status") { ModerationViewModel(status, CulesApp.container.moderation) }
    val message = rememberMessage()
    val state by vm.state.collectAsState()
    StateContent(state, vm::refresh, errorTitle = "Could not load reports") { list ->
        if (list.items.isEmpty()) {
            EmptyState(Icons.Filled.Flag, "Nothing to review", "There are no reports in this list.")
            return@StateContent
        }
        LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(list.items, key = { it.id }) { r ->
                ReportCard(
                    r,
                    onDecide = { action -> vm.decide(r.id, action, message) },
                    onRemovePhoto = { userId -> vm.removeAvatar(userId, message) },
                )
            }
            loadMoreItem(list, vm::loadMore)
        }
    }
}

@Composable
private fun ReportCard(r: QueuedReport, onDecide: (String) -> Unit, onRemovePhoto: (userId: String) -> Unit) {
    CardBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(humanize(r.reason).uppercase(), Garnet)
            Spacer(Modifier.width(8.dp))
            Text("${humanize(r.target.type)} · ${formatRelative(r.createdAt)}", color = Muted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(8.dp))
        r.target.rating?.let { Text("★ $it", fontWeight = FontWeight.Bold) }
        Text(r.target.content ?: "(no text)", fontSize = 15.sp)
        Spacer(Modifier.height(6.dp))
        ReportedAuthor(r.target.author, onRemovePhoto)
        Text("Reported by ${r.reporter.displayName}", color = Muted, fontSize = 12.sp)
        r.note?.let { Text("Note: $it", color = Muted, fontSize = 12.sp) }
        if (r.status == "PENDING") {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BlueButton("Hide", { onDecide("HIDE") }, Modifier.weight(1f))
                LightButton("Dismiss", { onDecide("DISMISS") }, Modifier.weight(1f))
            }
        }
    }
}

/** Who wrote it, with the picture as everybody sees it: the picture can be what was reported (A-18). */
@Composable
private fun ReportedAuthor(author: Author?, onRemovePhoto: (userId: String) -> Unit) {
    val name = author?.displayName ?: "unknown"
    var confirming by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Avatar(name, background = Color.White, url = author?.avatarUrl)
        Spacer(Modifier.width(10.dp))
        Text("by $name", color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
        if (author?.avatarUrl != null) TextButton(onClick = { confirming = true }) { Text("Remove photo", color = Garnet) }
    }
    if (confirming && author != null) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text("Remove this photo?") },
            text = { Text("The photo of $name disappears everywhere in the app. This cannot be undone.") },
            confirmButton = { Button(onClick = { confirming = false; onRemovePhoto(author.id) }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text("Cancel") } },
        )
    }
}
