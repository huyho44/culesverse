package vn.hcmut.culesverse.ui.community

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.Comment
import vn.hcmut.culesverse.domain.model.CommentPage
import vn.hcmut.culesverse.domain.repository.CommunityRepository
import vn.hcmut.culesverse.domain.repository.ModerationRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.common.Avatar
import vn.hcmut.culesverse.ui.common.EmptyState
import vn.hcmut.culesverse.ui.common.ReportDialog
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.UiState
import vn.hcmut.culesverse.ui.common.asApiError
import vn.hcmut.culesverse.ui.common.formatRelative
import vn.hcmut.culesverse.ui.common.rememberMessage
import vn.hcmut.culesverse.ui.currentSession
import vn.hcmut.culesverse.ui.rememberRequireLogin
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Card
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Line
import vn.hcmut.culesverse.ui.theme.Muted

/** FR-17..19: comments with one level of replies, post / reply / delete / report. */
class DiscussionViewModel(
    private val id: String,
    private val communityRepo: CommunityRepository,
    private val moderationRepo: ModerationRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<UiState<CommentPage>>(UiState.Loading)
    val state = _state.asStateFlow()

    init { load() }

    fun load() {
        viewModelScope.launch {
            communityRepo.comments(id)
                .onSuccess { _state.value = UiState.Success(it) }
                .onFailure { _state.value = UiState.Error(it.asApiError()) }
        }
    }

    fun loadMore() {
        val page = (_state.value as? UiState.Success)?.data ?: return
        val cursor = page.nextCursor ?: return
        viewModelScope.launch {
            communityRepo.comments(id, cursor).onSuccess { next ->
                _state.value = UiState.Success(next.copy(items = page.items + next.items))
            }
        }
    }

    /** One message = its text + the comment it replies to (null for a top-level comment). */
    private data class Draft(val text: String, val parentId: String?)
    private val requestIds = RequestIds<Draft>()

    /**
     * FR-18: a retry of the same message reuses its clientRequestId (see [RequestIds]), so a retry after
     * a lost response returns the comment already created instead of posting it twice.
     * On failure the composer keeps the text, and pressing Send again is the retry.
     */
    fun post(text: String, parentId: String?, onResult: (ok: Boolean, error: String?) -> Unit) {
        val draft = Draft(text, parentId)
        val requestId = requestIds.idFor(draft)
        viewModelScope.launch {
            communityRepo.postComment(id, requestId, text, parentId)
                .onSuccess { requestIds.sent(draft); onResult(true, null); load() }
                .onFailure { onResult(false, it.message) }
        }
    }

    fun delete(commentId: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            communityRepo.deleteComment(commentId)
                .onSuccess { load() }
                .onFailure { onError(it.message ?: "Could not delete") }
        }
    }

    fun report(commentId: String, reason: String, note: String?, onResult: (String) -> Unit) {
        viewModelScope.launch {
            moderationRepo.report("COMMENT", commentId, reason, note)
                .onSuccess { onResult("Reported. A moderator will check it.") }
                .onFailure { onResult(it.message ?: "Could not report") }
        }
    }
}

@Composable
private fun discussionViewModel(id: String): DiscussionViewModel =
    viewModel(key = "discussion-$id") { DiscussionViewModel(id, CulesApp.container.community, CulesApp.container.moderation) }

/** Figma 09: Match discussion. */
@Composable
fun DiscussionScreen(id: String) {
    val vm = discussionViewModel(id)
    val nav = LocalNav.current
    val state by vm.state.collectAsState()
    val title = (state as? UiState.Success)?.data?.discussion?.title ?: "Discussion"
    Screen(title, onBack = nav::popBackStack) {
        DiscussionBody(vm, inline = false)
    }
}

/**
 * The match page's Comments tab (change log M-07): the same discussion inside a page that
 * already scrolls, so the comments are plain rows and the composer sits above them.
 */
@Composable
fun DiscussionInline(id: String) {
    Column { DiscussionBody(discussionViewModel(id), inline = true) }
}

/** Comments with replies, the composer and the report dialog: shared by the screen and the inline tab. */
@Composable
private fun ColumnScope.DiscussionBody(vm: DiscussionViewModel, inline: Boolean) {
    val message = rememberMessage()
    val requireLogin = rememberRequireLogin()
    val myId = currentSession()?.userId
    val state by vm.state.collectAsState()
    var replyTo by remember { mutableStateOf<Comment?>(null) }
    var reporting by remember { mutableStateOf<String?>(null) }

    StateContent(state, vm::load, errorTitle = "Could not load comments") { page ->
        val actions = CommentActions(
            onReply = { c -> requireLogin { replyTo = c } },
            onReport = { c -> requireLogin { reporting = c.id } },
            onDelete = { c -> vm.delete(c.id, message) },
            myId = myId,
        )
        val composer: @Composable () -> Unit = {
            if (page.discussion.isOpen) {
                Composer(replyTo, onCancelReply = { replyTo = null }, imePadding = !inline) { text, done ->
                    if (myId == null) {
                        done(false)
                        requireLogin {} // shows "Sign in to continue"
                    } else {
                        vm.post(text, replyTo?.id) { ok, error ->
                            if (ok) replyTo = null
                            else message("${error ?: "Could not post"}\nYour text is kept: tap Send to retry.")
                            done(ok)
                        }
                    }
                }
            } else {
                Text("This discussion is closed.", color = Muted, modifier = Modifier.fillMaxWidth().background(Card).padding(16.dp))
            }
        }
        if (inline) {
            composer()
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                if (page.items.isEmpty()) {
                    Text("No comments yet. Start the conversation.", color = Muted, modifier = Modifier.padding(vertical = 16.dp))
                }
                page.items.forEach { c ->
                    CommentItem(c, isReply = false, actions)
                    c.replies.forEach { r -> CommentItem(r, isReply = true, actions) }
                }
                if (page.nextCursor != null) {
                    Text("Load more", color = Blue, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = vm::loadMore).padding(8.dp))
                }
            }
            return@StateContent
        }
        if (page.items.isEmpty()) {
            Column(Modifier.weight(1f)) {
                EmptyState(Icons.AutoMirrored.Filled.Chat, "No comments yet", "Start the conversation.")
            }
        } else {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp)) {
                items(page.items, key = { it.id }) { c ->
                    CommentItem(c, isReply = false, actions)
                    c.replies.forEach { r -> CommentItem(r, isReply = true, actions) }
                }
                if (page.nextCursor != null) item {
                    Text("Load more", color = Blue, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = vm::loadMore).padding(8.dp))
                }
            }
        }
        composer()
    }
    reporting?.let { commentId ->
        ReportDialog(onDismiss = { reporting = null }) { reason, note ->
            reporting = null
            vm.report(commentId, reason, note, message)
        }
    }
}

private class CommentActions(
    val onReply: (Comment) -> Unit,
    val onReport: (Comment) -> Unit,
    val onDelete: (Comment) -> Unit,
    val myId: String?,
)

/** Avatar, name, time, text and "Reply · Report" (or "Delete" for your own comment). */
@Composable
private fun CommentItem(c: Comment, isReply: Boolean, actions: CommentActions) {
    Row(Modifier.padding(start = if (isReply) 42.dp else 0.dp, top = 6.dp, bottom = 6.dp)) {
        Avatar(c.author?.displayName ?: "?", url = c.author?.avatarUrl)
        Spacer(Modifier.width(12.dp))
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(c.author?.displayName ?: "Removed", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.width(8.dp))
                Text(formatRelative(c.createdAt) + if (c.editedAt != null) " · edited" else "", color = Muted, fontSize = 12.sp)
            }
            // A removed comment keeps its place only to hold its replies (no text, no author).
            Text(c.content ?: "This comment was removed.", color = if (c.content == null) Muted else Color.Unspecified, fontSize = 15.sp)
            if (c.status == "VISIBLE") {
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!isReply) Action("Reply", Blue) { actions.onReply(c) }
                    if (c.author?.id == actions.myId) Action("Delete", Garnet) { actions.onDelete(c) }
                    else Row(Modifier.clickable { actions.onReport(c) }, verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Flag, null, tint = Muted, modifier = Modifier.size(16.dp))
                        Text("Report", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun Action(label: String, color: Color, onClick: () -> Unit) {
    Text(label, color = color, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.clickable(onClick = onClick).padding(end = 20.dp))
}

/** "Add a comment" field with the round blue send button. */
@Composable
private fun Composer(
    replyTo: Comment?,
    onCancelReply: () -> Unit,
    imePadding: Boolean = true,
    onSend: (String, done: (Boolean) -> Unit) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    Column(if (imePadding) Modifier.imePadding() else Modifier) {
        HorizontalDivider(color = Line)
        if (replyTo != null) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Replying to ${replyTo.author?.displayName}", color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = onCancelReply) { Icon(Icons.Filled.Close, "Cancel reply", tint = Muted) }
            }
        }
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            TextField(
                value = text,
                onValueChange = { if (it.length <= 2000) text = it },
                placeholder = { Text("Add a comment") },
                shape = CircleShape,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Card, unfocusedContainerColor = Card,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = {
                    sending = true
                    onSend(text.trim()) { ok -> sending = false; if (ok) text = "" }
                },
                enabled = text.isNotBlank() && !sending,
                colors = IconButtonDefaults.iconButtonColors(containerColor = Blue, contentColor = Color.White),
                modifier = Modifier.size(52.dp),
            ) { Icon(Icons.AutoMirrored.Filled.Send, "Send") }
        }
    }
}
