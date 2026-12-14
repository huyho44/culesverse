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
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.NewsDraft
import vn.hcmut.culesverse.domain.model.NewsItem
import vn.hcmut.culesverse.domain.repository.AdminRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.EmptyState
import vn.hcmut.culesverse.ui.common.ListPadding
import vn.hcmut.culesverse.ui.common.NewsImage
import vn.hcmut.culesverse.ui.common.Pill
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.asApiError
import vn.hcmut.culesverse.ui.common.formatRelative
import vn.hcmut.culesverse.ui.common.loadMoreItem
import vn.hcmut.culesverse.ui.common.rememberMessage
import vn.hcmut.culesverse.ui.news.NewsArticle
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Gold
import vn.hcmut.culesverse.ui.theme.Ink
import vn.hcmut.culesverse.ui.theme.Muted

/** FR-25: write, edit or import news, then publish or withdraw it. One ViewModel per status tab. */
class AdminNewsViewModel(
    status: String,
    private val repo: AdminRepository,
) : AdminContentViewModel<NewsItem, NewsDraft>({ cursor -> repo.news(status, cursor) }) {

    override suspend fun send(id: String?, draft: NewsDraft) =
        (if (id == null) repo.createNews(draft) else repo.updateNews(id, draft)).map { SavedItem(it.id, it.status) }

    override suspend fun sendStatus(id: String, status: String) = repo.setNewsStatus(id, status)

    /** Reads the news sources on the server; new articles are published at once (server default). */
    fun importFromSources(onResult: (String) -> Unit) {
        viewModelScope.launch {
            repo.importNews()
                .onSuccess { result ->
                    val failed = result.sources.filter { it.error != null }.map { it.publisher }
                    val where = if (result.status == "PUBLISHED") "published" else "in Drafts"
                    onResult(
                        "${result.created} new article(s) $where" +
                            (if (failed.isEmpty()) "" else " · could not read ${failed.joinToString()}"),
                    )
                    refresh(showProgress = false)
                }
                .onFailure { onResult(it.asApiError().message) }
        }
    }
}

/** What the editor is open for: a new article, or an existing one. */
private sealed interface EditorTarget {
    data object New : EditorTarget
    data class Existing(val item: NewsItem) : EditorTarget
}

@Composable
fun AdminNewsScreen() {
    val nav = LocalNav.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editor by remember { mutableStateOf<EditorTarget?>(null) }
    var previewing by remember { mutableStateOf<NewsItem?>(null) }
    val status = STATUSES[tab].first
    val vm: AdminNewsViewModel = viewModel(key = "admin-news-$status") { AdminNewsViewModel(status, CulesApp.container.admin) }
    val message = rememberMessage()
    val state by vm.state.collectAsState()
    // Each tab keeps its own ViewModel: reload when coming back to a tab, since an action in
    // another tab (publish, withdraw, import) may have moved articles here.
    LaunchedEffect(status) { vm.refresh(showProgress = false) }

    Screen("Manage news", onBack = nav::popBackStack, actions = {
        IconButton(onClick = { message("Importing…"); vm.importFromSources(message) }) {
            Icon(Icons.Filled.CloudDownload, "Import from news sources", tint = Color.White)
        }
        IconButton(onClick = { editor = EditorTarget.New }) { Icon(Icons.Filled.Add, "New article", tint = Color.White) }
    }) {
        StatusTabsOrSelection(vm, tab, { tab = it }, message)
        StateContent(state, { vm.refresh() }, errorTitle = "Could not load news") { list ->
            if (list.items.isEmpty()) {
                EmptyState(Icons.AutoMirrored.Filled.Article, "Nothing here", "No articles with this status.", "New article") {
                    editor = EditorTarget.New
                }
                return@StateContent
            }
            // The list keeps its scroll position by item key, so a new article added above would
            // stay hidden: jump to the top whenever the first article changes (save, import).
            val listState = rememberLazyListState()
            LaunchedEffect(list.items.first().id) { listState.scrollToItem(0) }
            LazyColumn(state = listState, contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (vm.selected.isEmpty()) item { Text("Tip: press and hold an article to select several.", color = Muted, fontSize = 12.sp) }
                items(list.items, key = { it.id }) { n ->
                    AdminNewsCard(
                        n,
                        vm.cardClicks(n.id) { editor = EditorTarget.Existing(n) },
                        onEdit = { editor = EditorTarget.Existing(n) },
                        onPreview = { previewing = n },
                        onSetStatus = { newStatus -> vm.setStatus(n.id, newStatus, message) },
                    )
                }
                loadMoreItem(list, vm::loadMore)
            }
        }
    }

    previewing?.let { n ->
        PreviewDialog(
            onDismiss = { previewing = null },
            onPublish = ({ vm.setStatus(n.id, "PUBLISHED", message) }).takeIf { n.status != "PUBLISHED" },
        ) { modifier -> NewsArticle(n, modifier) }
    }

    editor?.let { target ->
        val initial = (target as? EditorTarget.Existing)?.item
        val close = { editor = null; vm.clearSaveError() }
        NewsEditorDialog(
            initial = initial,
            saving = vm.saving,
            error = vm.saveError,
            onDismiss = close,
        ) { draft, publish ->
            vm.save(initial?.id, draft, publish) { result -> close(); message(result) }
        }
    }
}

/**
 * One article for the admin: picture, title, source and time, summary, link; then Preview, Edit and
 * Publish/Withdraw. A published article whose time is still to come is marked Scheduled.
 */
@Composable
private fun AdminNewsCard(
    n: NewsItem,
    clicks: CardClicks,
    onEdit: () -> Unit,
    onPreview: () -> Unit,
    onSetStatus: (String) -> Unit,
) {
    CardBox(color = cardColor(clicks), onClick = clicks.onClick, onLongClick = clicks.onLongClick) {
        Row {
            NewsImage(n.thumbnailUrl, Modifier.size(64.dp).clip(RoundedCornerShape(8.dp)), stripes = 2)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                if (isScheduled(n)) Pill("SCHEDULED · ${vietnamTimeText(n.publishedAt)}", Gold, Ink)
                Text(n.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text("${n.publisher ?: "No source"} · ${formatRelative(n.publishedAt)}", color = Muted, fontSize = 12.sp)
            }
            if (clicks.selected) Icon(Icons.Filled.CheckCircle, "Selected", tint = Blue)
        }
        n.summary?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, color = Muted, fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        n.sourceUrl?.let {
            Text(it, color = Blue, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onPreview) { Text("Preview as fans see it") }
        EditAndStatusButtons(n.status, onEdit, onSetStatus)
    }
}
