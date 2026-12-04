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
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Edit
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
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.NewsDraft
import vn.hcmut.culesverse.domain.model.NewsItem
import vn.hcmut.culesverse.domain.repository.AdminRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.common.BlueButton
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.ChipRow
import vn.hcmut.culesverse.ui.common.EmptyState
import vn.hcmut.culesverse.ui.common.LightButton
import vn.hcmut.culesverse.ui.common.ListPadding
import vn.hcmut.culesverse.ui.common.LoadViewModel
import vn.hcmut.culesverse.ui.common.NewsImage
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.asApiError
import vn.hcmut.culesverse.ui.common.formatRelative
import vn.hcmut.culesverse.ui.common.rememberMessage
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Muted

/** FR-25: write, edit or import news, then publish or withdraw it. */
class AdminNewsViewModel(
    status: String,
    private val repo: AdminRepository,
) : LoadViewModel<List<NewsItem>>({ repo.news(status) }) {

    // State of the editor's last save, read by NewsEditorDialog.
    var saving by mutableStateOf(false)
        private set
    var saveError by mutableStateOf<String?>(null)
        private set

    fun clearSaveError() { saveError = null }

    /**
     * Creates (id = null) or edits an article. With [publish] it is then published: two calls,
     * because the API creates every article as a DRAFT (catalog 5.2.3). [onDone] closes the editor;
     * on an error the editor stays open with the message, so nothing typed is lost.
     */
    fun save(id: String?, draft: NewsDraft, publish: Boolean, onDone: (String) -> Unit) {
        saving = true
        saveError = null
        viewModelScope.launch {
            val saved = if (id == null) repo.createNews(draft) else repo.updateNews(id, draft)
            saved.onFailure {
                saving = false
                saveError = it.asApiError().message
                return@launch
            }
            val item = saved.getOrThrow()
            val message = if (publish && item.status != "PUBLISHED") {
                repo.setNewsStatus(item.id, "PUBLISHED").fold(
                    onSuccess = { "Published" },
                    onFailure = { "Saved as draft, but not published: ${it.asApiError().message}" },
                )
            } else if (id == null) "Draft saved" else "Changes saved"
            saving = false
            onDone(message)
            load(showSpinner = false)
        }
    }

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
                    load(showSpinner = false)
                }
                .onFailure { onResult(it.asApiError().message) }
        }
    }

    fun setStatus(id: String, status: String, onResult: (String) -> Unit) {
        viewModelScope.launch {
            repo.setNewsStatus(id, status)
                .onSuccess { onResult("Status: ${status.lowercase()}"); load(showSpinner = false) }
                .onFailure { onResult(it.asApiError().message) }
        }
    }
}

private val STATUSES = listOf("DRAFT" to "Drafts", "PUBLISHED" to "Published", "WITHDRAWN" to "Withdrawn")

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
    val status = STATUSES[tab].first
    val vm: AdminNewsViewModel = viewModel(key = "admin-news-$status") { AdminNewsViewModel(status, CulesApp.container.admin) }
    val message = rememberMessage()
    val state by vm.state.collectAsState()
    // Each tab keeps its own ViewModel: reload when coming back to a tab, since an action in
    // another tab (publish, withdraw, import) may have moved articles here.
    LaunchedEffect(status) { vm.load(showSpinner = false) }

    Screen("Manage news", onBack = nav::popBackStack, actions = {
        IconButton(onClick = { message("Importing…"); vm.importFromSources(message) }) {
            Icon(Icons.Filled.CloudDownload, "Import from news sources", tint = Color.White)
        }
        IconButton(onClick = { editor = EditorTarget.New }) { Icon(Icons.Filled.Add, "New article", tint = Color.White) }
    }) {
        ChipRow(STATUSES.map { it.second }, tab, { tab = it })
        StateContent(state, { vm.load() }, errorTitle = "Could not load news") { items ->
            if (items.isEmpty()) {
                EmptyState(Icons.AutoMirrored.Filled.Article, "Nothing here", "No articles with this status.", "New article") {
                    editor = EditorTarget.New
                }
                return@StateContent
            }
            // The list keeps its scroll position by item key, so a new article added above would
            // stay hidden: jump to the top whenever the first article changes (save, import).
            val listState = rememberLazyListState()
            LaunchedEffect(items.first().id) { listState.scrollToItem(0) }
            LazyColumn(state = listState, contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(items, key = { it.id }) { n ->
                    AdminNewsCard(
                        n,
                        onEdit = { editor = EditorTarget.Existing(n) },
                        onSetStatus = { newStatus -> vm.setStatus(n.id, newStatus, message) },
                    )
                }
            }
        }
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

/** One article for the admin: picture, title, source and time, summary, link; then Edit and Publish/Withdraw. */
@Composable
private fun AdminNewsCard(n: NewsItem, onEdit: () -> Unit, onSetStatus: (String) -> Unit) {
    CardBox(onClick = onEdit) {
        Row {
            NewsImage(n.thumbnailUrl, Modifier.size(64.dp).clip(RoundedCornerShape(8.dp)), stripes = 2)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(n.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text("${n.publisher ?: "No source"} · ${formatRelative(n.publishedAt)}", color = Muted, fontSize = 12.sp)
            }
        }
        n.summary?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, color = Muted, fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        n.sourceUrl?.let {
            Text(it, color = Blue, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LightButton("Edit", onEdit, Modifier.weight(1f), icon = Icons.Filled.Edit)
            if (n.status == "PUBLISHED") LightButton("Withdraw", { onSetStatus("WITHDRAWN") }, Modifier.weight(1f))
            else BlueButton("Publish", { onSetStatus("PUBLISHED") }, Modifier.weight(1f))
        }
    }
}
