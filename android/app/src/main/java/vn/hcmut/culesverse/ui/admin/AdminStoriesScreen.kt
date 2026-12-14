package vn.hcmut.culesverse.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.AdminStory
import vn.hcmut.culesverse.domain.model.Story
import vn.hcmut.culesverse.domain.model.StoryDraft
import vn.hcmut.culesverse.domain.repository.AdminRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.EmptyState
import vn.hcmut.culesverse.ui.common.FilterPill
import vn.hcmut.culesverse.ui.common.ListPadding
import vn.hcmut.culesverse.ui.common.NewsImage
import vn.hcmut.culesverse.ui.common.Pill
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.SectionTitle
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.formatDate
import vn.hcmut.culesverse.ui.common.loadMoreItem
import vn.hcmut.culesverse.ui.common.rememberMessage
import vn.hcmut.culesverse.ui.news.StoryArticle
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Gold
import vn.hcmut.culesverse.ui.theme.Ink
import vn.hcmut.culesverse.ui.theme.Muted
import java.time.LocalDate
import java.time.ZoneId

/** FR-27: write a story for a day, then publish or withdraw it. One ViewModel per status tab. */
class AdminStoriesViewModel(status: String, private val repo: AdminRepository) :
    AdminContentViewModel<AdminStory, StoryDraft>({ cursor -> repo.stories(status, cursor) }) {

    override suspend fun send(id: String?, draft: StoryDraft) =
        (if (id == null) repo.createStory(draft) else repo.updateStory(id, draft)).map { SavedItem(it.id, it.status) }

    override suspend fun sendStatus(id: String, status: String) = repo.setStoryStatus(id, status)
}

/** "Today's story" follows the Vietnam date on the server (design-changes.md, Content). */
internal fun vietnamToday(): LocalDate = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))

/**
 * Where a story stands for fans: a published story is shown from its day on, until a newer one
 * replaces it. [today] is the Vietnam date.
 */
internal fun storyDayLabel(publishDate: String, status: String?, today: LocalDate = vietnamToday()): String? {
    val day = runCatching { LocalDate.parse(publishDate) }.getOrNull() ?: return null
    return when {
        day.isAfter(today) -> if (status == "PUBLISHED") "Scheduled" else "Future day"
        day == today -> "Today"
        else -> null
    }
}

/** Opened from Profile > Manage content > Daily stories. Same pattern as [AdminHistoryScreen] (SCR-17). */
@Composable
fun AdminStoriesScreen() {
    val nav = LocalNav.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<AdminStory?>(null) }
    var previewing by remember { mutableStateOf<AdminStory?>(null) }
    val status = STATUSES[tab].first
    val vm: AdminStoriesViewModel = viewModel(key = "admin-stories-$status") { AdminStoriesViewModel(status, CulesApp.container.admin) }
    val message = rememberMessage()
    val state by vm.state.collectAsState()
    LaunchedEffect(status) { vm.refresh(showProgress = false) }

    Screen("Manage stories", onBack = nav::popBackStack, actions = {
        IconButton(onClick = { creating = true }) { Icon(Icons.Filled.Add, "New story", tint = Color.White) }
    }) {
        StatusTabsOrSelection(vm, tab, { tab = it }, message)
        StateContent(state, { vm.refresh() }, errorTitle = "Could not load stories") { list ->
            if (list.items.isEmpty()) {
                EmptyState(Icons.AutoMirrored.Filled.MenuBook, "Nothing here", "No stories with this status.", "New story") { creating = true }
                return@StateContent
            }
            val listState = rememberLazyListState()
            LaunchedEffect(list.items.first().id) { listState.scrollToItem(0) }
            LazyColumn(state = listState, contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(list.items, key = { it.id }) { s ->
                    AdminStoryCard(s, vm.cardClicks(s.id) { editing = s }, onEdit = { editing = s }, onPreview = { previewing = s }) { newStatus ->
                        vm.setStatus(s.id, newStatus, message)
                    }
                }
                loadMoreItem(list, vm::loadMore)
            }
        }
    }

    previewing?.let { s ->
        PreviewDialog(
            onDismiss = { previewing = null },
            onPublish = ({ vm.setStatus(s.id, "PUBLISHED", message) }).takeIf { s.status != "PUBLISHED" },
        ) { modifier -> StoryArticle(Story(s.id, s.title, s.body, s.imageUrl, s.publishDate), modifier) {} }
    }

    if (creating || editing != null) {
        val initial = editing
        val close = { creating = false; editing = null; vm.clearSaveError() }
        StoryEditorDialog(initial, vm.saving, vm.saveError, onDismiss = close) { draft, publish ->
            vm.save(initial?.id, draft, publish) { result -> close(); message(result) }
        }
    }
}

@Composable
private fun AdminStoryCard(s: AdminStory, clicks: CardClicks, onEdit: () -> Unit, onPreview: () -> Unit, onSetStatus: (String) -> Unit) {
    CardBox(color = cardColor(clicks), onClick = clicks.onClick, onLongClick = clicks.onLongClick) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(formatDate(s.publishDate), color = Blue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            storyDayLabel(s.publishDate, s.status)?.let { Pill(it, Gold, Ink) }
        }
        Text(s.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(s.body, color = Muted, fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onPreview) { Text("Preview as fans see it") }
        EditAndStatusButtons(s.status, onEdit, onSetStatus)
    }
}

// Same limits as the server (CreateStoryDto).
private const val TITLE_MAX = 200

/** The server needs a real calendar day "2026-12-02" for a story. */
internal fun isDay(value: String): Boolean = value.isNotBlank() && isDayOrEmpty(value)

/**
 * FR-27: the story form, with the page fans will open. The day is required: the story becomes
 * "today's story" on that Vietnam date and stays until a newer one replaces it.
 */
@Composable
private fun StoryEditorDialog(
    initial: AdminStory?,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (draft: StoryDraft, publish: Boolean) -> Unit,
) {
    val today = remember { vietnamToday() }
    var title by rememberSaveable { mutableStateOf(initial?.title ?: "") }
    var body by rememberSaveable { mutableStateOf(initial?.body ?: "") }
    var imageUrl by rememberSaveable { mutableStateOf(initial?.imageUrl ?: "") }
    var day by rememberSaveable { mutableStateOf(initial?.publishDate ?: today.plusDays(1).toString()) }

    val titleError = tooLong(title, TITLE_MAX)
    val dayError = if (isDay(day)) null else "Write the day as 2026-12-02"
    val imageError = if (isHttpsOrEmpty(imageUrl.trim())) null else "Not a valid https:// link"
    val valid = title.isNotBlank() && body.isNotBlank() && listOf(titleError, dayError, imageError).all { it == null }

    val draft = StoryDraft(
        title = title.trim(),
        body = body.trim(),
        imageUrl = imageUrl.trim().ifEmpty { null },
        publishDate = day.trim(),
    )

    EditorDialog(
        if (initial == null) "New story" else "Edit story",
        initial?.status, valid, saving, error, onDismiss, onSave = { publish -> onSave(draft, publish) },
    ) {
        Text("Day it becomes today's story *", color = Muted, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Today" to today, "Tomorrow" to today.plusDays(1), "In a week" to today.plusDays(7)).forEach { (label, d) ->
                FilterPill(label, day.trim() == d.toString()) { day = d.toString() }
            }
        }
        Field("Day (2026-12-02)", day, { day = it }, dayError, singleLine = true)
        Field("Title *", title, { title = it }, titleError)
        Field("Story *", body, { body = it }, minLines = 6)
        Field("Picture link (optional, https://…)", imageUrl, { imageUrl = it }, imageError, singleLine = true)

        Spacer(Modifier.height(8.dp))
        SectionTitle("Preview")
        CardBox {
            NewsImage(draft.imageUrl.takeIf { imageError == null }, Modifier.fillMaxWidth().height(140.dp))
            Spacer(Modifier.height(8.dp))
            Column {
                Text(draft.title.ifEmpty { "Your title" }, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                if (dayError == null) Text(formatDate(draft.publishDate), color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Text(draft.body.ifEmpty { "Your story" }, fontSize = 15.sp, lineHeight = 22.sp)
            }
        }
    }
}
