package vn.hcmut.culesverse.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.domain.model.Page
import vn.hcmut.culesverse.ui.common.BlueButton
import vn.hcmut.culesverse.ui.common.ChipRow
import vn.hcmut.culesverse.ui.common.LightButton
import vn.hcmut.culesverse.ui.common.PagedViewModel
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.asApiError
import vn.hcmut.culesverse.ui.theme.Card
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Line
import vn.hcmut.culesverse.ui.theme.Muted

// Parts shared by the administrator's screens (FR-25, FR-26): the status tabs, the buttons of a
// card, the full-screen form, and the ViewModel of a list whose items are written in that form.

internal val STATUSES = listOf("DRAFT" to "Drafts", "PUBLISHED" to "Published", "WITHDRAWN" to "Withdrawn")

/** The outcome of a save: the new or changed item's id and its status on the server. */
data class SavedItem(val id: String, val status: String?)

/**
 * One status tab of "Manage history" or "Manage highlights", with "Load more" (there are more
 * entries than one page holds). Both screens save in the same way, so it is written once here.
 */
abstract class AdminContentViewModel<T, D>(
    loader: suspend (cursor: String?) -> Result<Page<T>>,
) : PagedViewModel<T>(loader) {

    /** Creates the item ([id] null) or changes it. */
    protected abstract suspend fun send(id: String?, draft: D): Result<SavedItem>
    protected abstract suspend fun sendStatus(id: String, status: String): Result<*>

    /** The status "Publish now" moves a saved item to: PUBLISHED, or OPEN for a poll. */
    protected open val publishedStatus: String = "PUBLISHED"

    // State of the form's last save, read by EditorDialog.
    var saving by mutableStateOf(false)
        private set
    var saveError by mutableStateOf<String?>(null)
        private set

    fun clearSaveError() { saveError = null }

    /**
     * Saves the form. With [publish] the item is then published: two calls, because the API creates
     * everything as a DRAFT. [onDone] closes the form; on an error the form stays open with the
     * message, so nothing typed is lost.
     */
    fun save(id: String?, draft: D, publish: Boolean, onDone: (String) -> Unit) {
        if (saving) return
        saving = true
        saveError = null
        viewModelScope.launch {
            val item = send(id, draft).getOrElse {
                saving = false
                saveError = it.asApiError().message
                return@launch
            }
            val message = if (publish && item.status != publishedStatus) {
                sendStatus(item.id, publishedStatus).fold(
                    onSuccess = { "Published" },
                    onFailure = { "Saved, but not published: ${it.asApiError().message}" },
                )
            } else if (id == null) "Draft saved" else "Changes saved"
            saving = false
            onDone(message)
            refresh(showProgress = false)
        }
    }

    // ----- Bulk actions: long-press a card to select it, then publish or withdraw them all -----

    /** Ids of the selected items of this tab; empty = not selecting. */
    var selected by mutableStateOf<Set<String>>(emptySet())
        private set
    var bulkRunning by mutableStateOf(false)
        private set

    fun toggleSelected(id: String) {
        selected = if (id in selected) selected - id else selected + id
    }

    fun clearSelection() { selected = emptySet() }

    /**
     * Moves every selected item to [status], one request each (the same PATCH as one item, so the
     * server checks each one). Items that fail stay selected, so the action can be tried again.
     */
    fun setStatusOfSelected(status: String, onResult: (String) -> Unit) {
        val ids = selected.toList()
        if (ids.isEmpty() || bulkRunning) return
        bulkRunning = true
        viewModelScope.launch {
            val failed = ids.filter { id -> sendStatus(id, status).isFailure }.toSet()
            bulkRunning = false
            selected = failed
            onResult(bulkMessage(ids.size - failed.size, failed.size, status))
            refresh(showProgress = false)
        }
    }

    fun setStatus(id: String, status: String, onResult: (String) -> Unit) {
        viewModelScope.launch {
            sendStatus(id, status)
                .onSuccess { onResult("Status: ${status.lowercase()}"); refresh(showProgress = false) }
                .onFailure { onResult(it.asApiError().message) }
        }
    }
}

/** The bottom row of an item's card: Edit, then Withdraw for a published item or Publish for the others. */
@Composable
internal fun EditAndStatusButtons(status: String?, onEdit: () -> Unit, onSetStatus: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LightButton("Edit", onEdit, Modifier.weight(1f), icon = Icons.Filled.Edit)
        if (status == "PUBLISHED") LightButton("Withdraw", { onSetStatus("WITHDRAWN") }, Modifier.weight(1f))
        else BlueButton("Publish", { onSetStatus("PUBLISHED") }, Modifier.weight(1f))
    }
}

/**
 * The full-screen form to write or edit an item. [status] is null for a new one. [valid] enables
 * the buttons; [error] is the server's answer to the last save (e.g. 400), shown above them.
 * With [saveLabel] there is one button only, for items that have no draft (quiz questions).
 */
@Composable
internal fun EditorDialog(
    title: String,
    status: String?,
    valid: Boolean,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (publish: Boolean) -> Unit,
    saveLabel: String? = null,
    fields: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Screen(title, onBack = onDismiss) {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    fields()
                    error?.let { Text(it, color = Garnet, fontWeight = FontWeight.Medium) }
                    if (saveLabel != null) BlueButton(saveLabel, { onSave(false) }, Modifier.fillMaxWidth(), enabled = valid && !saving)
                    else EditorButtons(status, valid && !saving, onSave)
                    if (saving) Text("Saving…", color = Muted)
                }
            }
        }
    }
}

/**
 * New item: "Save draft" + "Publish now". Draft or withdrawn item: "Save" + "Save & publish".
 * Published item: "Save changes" (it stays published).
 */
@Composable
private fun EditorButtons(status: String?, enabled: Boolean, onSave: (publish: Boolean) -> Unit) {
    if (status == "PUBLISHED") {
        BlueButton("Save changes", { onSave(false) }, Modifier.fillMaxWidth(), enabled = enabled)
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LightButton(if (status == null) "Save draft" else "Save", { if (enabled) onSave(false) }, Modifier.weight(1f))
        BlueButton(if (status == null) "Publish now" else "Save & publish", { onSave(true) }, Modifier.weight(1f), enabled = enabled)
    }
}

@Composable
internal fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    error: String? = null,
    singleLine: Boolean = false,
    minLines: Int = 1,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = singleLine,
        minLines = minLines,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** "At most 200 characters" when [value] is too long for the server's column. */
internal fun tooLong(value: String, max: Int): String? =
    if (value.trim().length > max) "At most $max characters" else null

/** "Are you sure?" before an action that cannot be undone (closing a poll, suspending an account). */
@Composable
internal fun ConfirmDialog(title: String, text: String, confirmLabel: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = { onDismiss(); onConfirm() }) { Text(confirmLabel, color = Garnet) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** "3 published", "2 withdrawn, 1 failed" after a bulk action. */
internal fun bulkMessage(done: Int, failed: Int, status: String): String {
    val verb = when (status) {
        "PUBLISHED" -> "published"
        "WITHDRAWN" -> "withdrawn"
        "OPEN" -> "opened"
        "CLOSED" -> "closed"
        else -> status.lowercase()
    }
    return "$done $verb" + if (failed > 0) ", $failed failed (still selected)" else ""
}

/** The bulk action of a status tab: publish drafts and withdrawn items, withdraw published ones. */
internal fun bulkTarget(tabStatus: String): Pair<String, String> =
    if (tabStatus == "PUBLISHED") "WITHDRAWN" to "Withdraw" else "PUBLISHED" to "Publish"

/** Shown instead of the status chips while items are selected. */
@Composable
internal fun SelectionBar(count: Int, actionLabel: String, running: Boolean, onAction: () -> Unit, onCancel: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("$count selected", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        TextButton(onClick = onCancel) { Text("Cancel") }
        BlueButton(if (running) "Working…" else "$actionLabel $count", onAction, enabled = !running)
    }
}

/** Long-press starts selecting; while selecting, a tap selects or unselects instead of opening the form. */
internal class CardClicks(val onClick: () -> Unit, val onLongClick: () -> Unit, val selected: Boolean)

internal fun <T> AdminContentViewModel<T, *>.cardClicks(id: String, onEdit: () -> Unit): CardClicks {
    val selecting = selected.isNotEmpty()
    return CardClicks(
        onClick = { if (selecting) toggleSelected(id) else onEdit() },
        onLongClick = { toggleSelected(id) },
        selected = id in selected,
    )
}

/**
 * The page as fans will see it, before it is published (SCR-17). [onPublish] null = no button
 * (the item is already published).
 */
@Composable
internal fun PreviewDialog(onDismiss: () -> Unit, onPublish: (() -> Unit)?, page: @Composable (Modifier) -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Screen("Preview: what fans see", onBack = onDismiss) {
                page(Modifier.weight(1f))
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LightButton("Close", onDismiss, Modifier.weight(1f))
                    if (onPublish != null) BlueButton("Publish", { onDismiss(); onPublish() }, Modifier.weight(1f))
                }
            }
        }
    }
}

/** The status chips, or the bulk action bar while items of the tab are selected. */
@Composable
internal fun StatusTabsOrSelection(vm: AdminContentViewModel<*, *>, tab: Int, onTab: (Int) -> Unit, message: (String) -> Unit) {
    if (vm.selected.isEmpty()) {
        ChipRow(STATUSES.map { it.second }, tab, onTab)
    } else {
        val (target, label) = bulkTarget(STATUSES[tab].first)
        SelectionBar(vm.selected.size, label, vm.bulkRunning, { vm.setStatusOfSelected(target, message) }, vm::clearSelection)
    }
}

/** Card background: darker while selected. */
internal fun cardColor(clicks: CardClicks) = if (clicks.selected) Line else Card
