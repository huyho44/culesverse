package vn.hcmut.culesverse.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EmojiEvents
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.ApiError
import vn.hcmut.culesverse.domain.model.HistoryDraft
import vn.hcmut.culesverse.domain.model.HistoryEntry
import vn.hcmut.culesverse.domain.repository.AdminRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.club.CATEGORIES
import vn.hcmut.culesverse.ui.club.HistoryRow
import vn.hcmut.culesverse.ui.club.historyWhen
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.EmptyState
import vn.hcmut.culesverse.ui.common.FilterPill
import vn.hcmut.culesverse.ui.common.ListPadding
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.SectionTitle
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.UiState
import vn.hcmut.culesverse.ui.common.humanize
import vn.hcmut.culesverse.ui.common.loadMoreItem
import vn.hcmut.culesverse.ui.common.rememberMessage
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Muted
import java.time.LocalDate

/** FR-25: write or edit a history entry, then publish or withdraw it. One ViewModel per status tab. */
class AdminHistoryViewModel(status: String, private val repo: AdminRepository) :
    AdminContentViewModel<HistoryEntry, HistoryDraft>({ cursor -> repo.history(status, cursor) }) {

    override suspend fun send(id: String?, draft: HistoryDraft) =
        (if (id == null) repo.createHistory(draft) else repo.updateHistory(id, draft)).map { SavedItem(it.id, it.status) }

    override suspend fun sendStatus(id: String, status: String): Result<HistoryEntry> {
        // FR-25: nothing is published without a source, also in a bulk action.
        val entry = (state.value as? UiState.Success)?.data?.items?.firstOrNull { it.id == id }
        if (status == "PUBLISHED" && entry != null && entry.source.isNullOrBlank()) {
            return Result.failure(ApiError("VALIDATION_FAILED", "Add a source before publishing"))
        }
        return repo.setHistoryStatus(id, status)
    }
}

/** Opened from Profile > Manage content > Club history. Same pattern as [AdminNewsScreen] (SCR-17). */
@Composable
fun AdminHistoryScreen() {
    val nav = LocalNav.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<HistoryEntry?>(null) }
    val status = STATUSES[tab].first
    val vm: AdminHistoryViewModel = viewModel(key = "admin-history-$status") { AdminHistoryViewModel(status, CulesApp.container.admin) }
    val message = rememberMessage()
    val state by vm.state.collectAsState()
    // An action in another tab may have moved entries here.
    LaunchedEffect(status) { vm.refresh(showProgress = false) }

    Screen("Manage history", onBack = nav::popBackStack, actions = {
        IconButton(onClick = { creating = true }) { Icon(Icons.Filled.Add, "New entry", tint = Color.White) }
    }) {
        StatusTabsOrSelection(vm, tab, { tab = it }, message)
        StateContent(state, { vm.refresh() }, errorTitle = "Could not load history") { list ->
            if (list.items.isEmpty()) {
                EmptyState(Icons.Filled.EmojiEvents, "Nothing here", "No entries with this status.", "New entry") { creating = true }
                return@StateContent
            }
            // A new entry is added above the others: show it (the list otherwise keeps its position).
            val listState = rememberLazyListState()
            LaunchedEffect(list.items.first().id) { listState.scrollToItem(0) }
            LazyColumn(state = listState, contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(list.items, key = { it.id }) { e ->
                    AdminHistoryCard(e, vm.cardClicks(e.id) { editing = e }, onEdit = { editing = e }) { newStatus ->
                        // FR-25: nothing is published without a source.
                        if (newStatus == "PUBLISHED" && e.source.isNullOrBlank()) message("Add a source before publishing")
                        else vm.setStatus(e.id, newStatus, message)
                    }
                }
                loadMoreItem(list, vm::loadMore)
            }
        }
    }

    if (creating || editing != null) {
        val initial = editing
        val close = { creating = false; editing = null; vm.clearSaveError() }
        HistoryEditorDialog(initial, vm.saving, vm.saveError, onDismiss = close) { draft, publish ->
            vm.save(initial?.id, draft, publish) { result -> close(); message(result) }
        }
    }
}

@Composable
private fun AdminHistoryCard(e: HistoryEntry, clicks: CardClicks, onEdit: () -> Unit, onSetStatus: (String) -> Unit) {
    CardBox(color = cardColor(clicks), onClick = clicks.onClick, onLongClick = clicks.onLongClick) {
        Text(e.title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(listOfNotNull(humanize(e.category), historyWhen(e.eventDate, e.periodLabel)).joinToString(" · "), color = Blue, fontSize = 12.sp)
        e.description?.let { Text(it, color = Muted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        Text("Source: ${e.source ?: "none"}", color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(8.dp))
        EditAndStatusButtons(e.status, onEdit, onSetStatus)
    }
}

// Same limits as the server (CreateHistoryDto).
private const val TITLE_MAX = 200
private const val PERIOD_MAX = 50
private const val SOURCE_MAX = 200

/** The server accepts a real calendar day written "1992-05-20"; empty = no exact day. */
internal fun isDayOrEmpty(value: String): Boolean {
    val v = value.trim()
    return v.isEmpty() || (v.length == 10 && runCatching { LocalDate.parse(v) }.isSuccess)
}

/**
 * FR-25: the form of a history entry, with the card fans will see. The source is required here,
 * because fans see it on every entry (FR-02).
 */
@Composable
private fun HistoryEditorDialog(
    initial: HistoryEntry?,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (draft: HistoryDraft, publish: Boolean) -> Unit,
) {
    var category by rememberSaveable { mutableStateOf(initial?.category ?: CATEGORIES.first().first) }
    var title by rememberSaveable { mutableStateOf(initial?.title ?: "") }
    var day by rememberSaveable { mutableStateOf(initial?.eventDate ?: "") }
    var period by rememberSaveable { mutableStateOf(initial?.periodLabel ?: "") }
    var description by rememberSaveable { mutableStateOf(initial?.description ?: "") }
    var source by rememberSaveable { mutableStateOf(initial?.source ?: "") }

    val titleError = tooLong(title, TITLE_MAX)
    val dayError = if (isDayOrEmpty(day)) null else "Write the day as 1992-05-20"
    val periodError = tooLong(period, PERIOD_MAX)
    val sourceError = tooLong(source, SOURCE_MAX)
    val valid = title.isNotBlank() && description.isNotBlank() && source.isNotBlank() &&
        listOf(titleError, dayError, periodError, sourceError).all { it == null }

    val draft = HistoryDraft(
        category = category,
        title = title.trim(),
        description = description.trim(),
        source = source.trim(),
        periodLabel = period.trim().ifEmpty { null },
        eventDate = day.trim().ifEmpty { null },
        imageUrl = initial?.imageUrl, // the app's timeline shows no picture: keep what is stored
    )

    EditorDialog(
        if (initial == null) "New history entry" else "Edit history entry",
        initial?.status, valid, saving, error, onDismiss, onSave = { publish -> onSave(draft, publish) },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CATEGORIES.forEach { (code, _) -> FilterPill(humanize(code), code == category) { category = code } }
        }
        Field("Title *", title, { title = it }, titleError)
        Field("Day, if known (1992-05-20)", day, { day = it }, dayError, singleLine = true)
        Field("Or a period (1973–1978)", period, { period = it }, periodError, singleLine = true)
        Field("Description *", description, { description = it }, minLines = 4)
        Field("Source *", source, { source = it }, sourceError)

        Spacer(Modifier.height(8.dp))
        SectionTitle("Preview")
        HistoryRow(
            HistoryEntry(
                id = "preview",
                category = category,
                title = draft.title.ifEmpty { "Your title" },
                periodLabel = draft.periodLabel,
                eventDate = draft.eventDate.takeIf { dayError == null },
                description = draft.description.ifEmpty { null },
                source = draft.source.ifEmpty { null },
            ),
            Blue,
        )
    }
}
