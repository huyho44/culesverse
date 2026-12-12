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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.domain.model.Page
import vn.hcmut.culesverse.ui.common.BlueButton
import vn.hcmut.culesverse.ui.common.LightButton
import vn.hcmut.culesverse.ui.common.PagedViewModel
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.asApiError
import vn.hcmut.culesverse.ui.theme.Garnet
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
            val message = if (publish && item.status != "PUBLISHED") {
                sendStatus(item.id, "PUBLISHED").fold(
                    onSuccess = { "Published" },
                    onFailure = { "Saved, but not published: ${it.asApiError().message}" },
                )
            } else if (id == null) "Draft saved" else "Changes saved"
            saving = false
            onDone(message)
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
                    EditorButtons(status, valid && !saving, onSave)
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
