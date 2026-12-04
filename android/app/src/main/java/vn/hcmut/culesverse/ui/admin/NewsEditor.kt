package vn.hcmut.culesverse.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import vn.hcmut.culesverse.domain.model.NewsDraft
import vn.hcmut.culesverse.domain.model.NewsItem
import vn.hcmut.culesverse.ui.common.BlueButton
import vn.hcmut.culesverse.ui.common.LightButton
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.SectionTitle
import vn.hcmut.culesverse.ui.news.FeaturedNews
import vn.hcmut.culesverse.ui.news.NewsRow
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Muted
import java.net.URI
import java.time.Instant

// Same limits as the server (news_items.title varchar(200), publisher varchar(100)),
// checked here so the admin sees the problem before saving.
private const val TITLE_MAX = 200
private const val PUBLISHER_MAX = 100

/**
 * Same rule as the server (class-validator IsUrl with https only, 400 otherwise): an absolute
 * https link whose host has a dot, with no spaces. Empty = no link.
 */
internal fun isHttpsOrEmpty(value: String): Boolean {
    val v = value.trim()
    if (v.isEmpty()) return true
    val uri = runCatching { URI(v) }.getOrNull() ?: return false // URI() rejects spaces
    return uri.scheme == "https" && uri.host?.contains('.') == true
}

/**
 * FR-25: full-screen form to write a new article or edit [initial], with a live preview of the
 * card fans will see. [onSave] gets the fields and whether to publish right away.
 * [error] is the server's answer to the last save (e.g. 400), shown above the buttons.
 */
@Composable
fun NewsEditorDialog(
    initial: NewsItem?,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (draft: NewsDraft, publish: Boolean) -> Unit,
) {
    // rememberSaveable: the text survives a screen rotation.
    var title by rememberSaveable { mutableStateOf(initial?.title ?: "") }
    var publisher by rememberSaveable { mutableStateOf(initial?.publisher ?: "FC Barcelona") }
    var official by rememberSaveable { mutableStateOf(initial?.isOfficial ?: true) }
    var summary by rememberSaveable { mutableStateOf(initial?.summary ?: "") }
    var imageUrl by rememberSaveable { mutableStateOf(initial?.thumbnailUrl ?: "") }
    var sourceUrl by rememberSaveable { mutableStateOf(initial?.sourceUrl ?: "") }
    var body by rememberSaveable { mutableStateOf(initial?.body ?: "") }

    // An empty required field only disables the buttons (the label has "*"), so a new form
    // does not open full of red; a too-long value is shown as an error at once.
    val titleError = if (title.trim().length > TITLE_MAX) "At most $TITLE_MAX characters" else null
    val publisherError = if (publisher.trim().length > PUBLISHER_MAX) "At most $PUBLISHER_MAX characters" else null
    val imageError = if (isHttpsOrEmpty(imageUrl)) null else "Not a valid https:// link"
    val sourceError = if (isHttpsOrEmpty(sourceUrl)) null else "Not a valid https:// link"
    val valid = title.isNotBlank() && publisher.isNotBlank() &&
        listOf(titleError, publisherError, imageError, sourceError).all { it == null } && !saving

    val draft = NewsDraft(
        title = title.trim(),
        publisher = publisher.trim(),
        summary = summary.trim().ifEmpty { null },
        body = body.trim().ifEmpty { null },
        sourceUrl = sourceUrl.trim().ifEmpty { null },
        isOfficial = official,
        thumbnailUrl = imageUrl.trim().ifEmpty { null },
    )
    // The card exactly as fans will see it; the time is the real one when editing, "now" for a new article.
    val preview = NewsItem(
        id = "preview",
        title = draft.title.ifEmpty { "Your headline" },
        summary = draft.summary,
        publisher = draft.publisher.ifEmpty { null },
        publishedAt = initial?.publishedAt ?: Instant.now().toString(),
        isOfficial = official,
        thumbnailUrl = draft.thumbnailUrl.takeIf { imageError == null },
    )

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Screen(if (initial == null) "New article" else "Edit article", onBack = onDismiss) {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Field("Title *", title, { title = it }, titleError)
                    Field("Source / publisher *", publisher, { publisher = it }, publisherError, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(official, { official = it })
                        Text("Official club news (shows the OFFICIAL label)")
                    }
                    Field("Summary (shown on the card)", summary, { summary = it }, null, minLines = 2)
                    Field("Image link (https://…)", imageUrl, { imageUrl = it }, imageError, singleLine = true)
                    Field("Original article link (https://…)", sourceUrl, { sourceUrl = it }, sourceError, singleLine = true)
                    Field("Full article text (optional)", body, { body = it }, null, minLines = 6)

                    Spacer(Modifier.height(8.dp))
                    SectionTitle("Preview")
                    Text("As the top story", color = Muted, fontSize = 12.sp)
                    FeaturedNews(preview) {}
                    Text("In the list", color = Muted, fontSize = 12.sp)
                    NewsRow(preview) {}

                    error?.let { Text(it, color = Garnet, fontWeight = FontWeight.Medium) }
                    EditorButtons(initial?.status, valid) { publish -> onSave(draft, publish) }
                    if (saving) Text("Saving…", color = Muted)
                }
            }
        }
    }
}

/**
 * New article: "Save draft" + "Publish now". Draft or withdrawn article: "Save" + "Save & publish".
 * Published article: "Save changes" (it stays published).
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
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    error: String?,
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
