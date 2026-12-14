package vn.hcmut.culesverse.ui.admin

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.hcmut.culesverse.domain.model.NewsDraft
import vn.hcmut.culesverse.domain.model.NewsItem
import vn.hcmut.culesverse.ui.common.FilterPill
import vn.hcmut.culesverse.ui.common.SectionTitle
import vn.hcmut.culesverse.ui.news.FeaturedNews
import vn.hcmut.culesverse.ui.news.NewsRow
import vn.hcmut.culesverse.ui.theme.Muted
import java.net.URI
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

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

/** Times are written and read in Vietnam time, like "today's story" (design-changes.md, Content). */
internal val VIETNAM: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")
private val SCHEDULE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

/** "2026-12-15 08:00" (Vietnam time) -> the instant, or null when it is not a valid time. */
internal fun parseVietnamTime(text: String): Instant? =
    runCatching { LocalDateTime.parse(text.trim(), SCHEDULE_FORMAT).atZone(VIETNAM).toInstant() }.getOrNull()

/** An ISO 8601 time -> "2026-12-15 08:00" in Vietnam time, "" when there is none. */
internal fun vietnamTimeText(iso: String?): String =
    iso?.let { runCatching { Instant.parse(it).atZone(VIETNAM).format(SCHEDULE_FORMAT) }.getOrNull() } ?: ""

/** True for an article that is published but still hidden from fans until its time (scheduled). */
internal fun isScheduled(item: NewsItem, now: Instant = Instant.now()): Boolean =
    item.status == "PUBLISHED" && item.publishedAt?.let { runCatching { Instant.parse(it) }.getOrNull() }?.isAfter(now) == true

/**
 * The publishedAt to send from the "When fans see it" box. Empty keeps what the article has (a new
 * one gets the moment it is published); an unchanged box sends the stored time exactly, so an
 * imported article keeps its source's time to the second.
 */
internal fun scheduledPublishedAt(text: String, stored: String?): String? = when {
    text.isBlank() -> stored
    text.trim() == vietnamTimeText(stored) -> stored
    else -> parseVietnamTime(text)?.toString()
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
    var whenText by rememberSaveable { mutableStateOf(vietnamTimeText(initial?.publishedAt)) }

    // An empty required field only disables the buttons (the label has "*"), so a new form
    // does not open full of red; a too-long value is shown as an error at once.
    val titleError = tooLong(title, TITLE_MAX)
    val publisherError = tooLong(publisher, PUBLISHER_MAX)
    val imageError = if (isHttpsOrEmpty(imageUrl)) null else "Not a valid https:// link"
    val sourceError = if (isHttpsOrEmpty(sourceUrl)) null else "Not a valid https:// link"
    val whenError = if (whenText.isBlank() || parseVietnamTime(whenText) != null) null else "Write the time as 2026-12-15 08:00"
    val valid = title.isNotBlank() && publisher.isNotBlank() &&
        listOf(titleError, publisherError, imageError, sourceError, whenError).all { it == null }
    val publishedAt = scheduledPublishedAt(whenText, initial?.publishedAt)
    val later = publishedAt?.let { runCatching { Instant.parse(it) }.getOrNull() }?.isAfter(Instant.now()) == true

    val draft = NewsDraft(
        title = title.trim(),
        publisher = publisher.trim(),
        summary = summary.trim().ifEmpty { null },
        body = body.trim().ifEmpty { null },
        sourceUrl = sourceUrl.trim().ifEmpty { null },
        isOfficial = official,
        thumbnailUrl = imageUrl.trim().ifEmpty { null },
        publishedAt = publishedAt,
    )
    // The card exactly as fans will see it; the time is the real one when editing, "now" for a new article.
    val preview = NewsItem(
        id = "preview",
        title = draft.title.ifEmpty { "Your headline" },
        summary = draft.summary,
        publisher = draft.publisher.ifEmpty { null },
        publishedAt = publishedAt ?: Instant.now().toString(),
        isOfficial = official,
        thumbnailUrl = draft.thumbnailUrl.takeIf { imageError == null },
    )

    EditorDialog(
        if (initial == null) "New article" else "Edit article",
        initial?.status, valid, saving, error, onDismiss, onSave = { publish -> onSave(draft, publish) },
    ) {
        Field("Title *", title, { title = it }, titleError)
        Field("Source / publisher *", publisher, { publisher = it }, publisherError, singleLine = true)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(official, { official = it })
            Text("Official club news (shows the OFFICIAL label)")
        }
        Field("Summary (shown on the card)", summary, { summary = it }, minLines = 2)
        Field("Image link (https://…)", imageUrl, { imageUrl = it }, imageError, singleLine = true)
        Field("Original article link (https://…)", sourceUrl, { sourceUrl = it }, sourceError, singleLine = true)
        Field("Full article text (optional)", body, { body = it }, minLines = 6)

        SectionTitle("When fans see it")
        val now = LocalDateTime.now(VIETNAM)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterPill(if (initial?.publishedAt == null) "When published" else "Keep", whenText == vietnamTimeText(initial?.publishedAt)) {
                whenText = vietnamTimeText(initial?.publishedAt)
            }
            listOf(
                "In 1 hour" to now.plusHours(1).withSecond(0).withNano(0),
                "Tomorrow 08:00" to now.toLocalDate().plusDays(1).atTime(8, 0),
                "Tomorrow 18:00" to now.toLocalDate().plusDays(1).atTime(18, 0),
            ).forEach { (label, time) ->
                val text = time.format(SCHEDULE_FORMAT)
                FilterPill(label, whenText == text) { whenText = text }
            }
        }
        Field("Time, Vietnam (2026-12-15 08:00)", whenText, { whenText = it }, whenError, singleLine = true)
        Text(
            if (later) "Scheduled: once published, fans see it from ${whenText.trim()}. Until then it stays hidden."
            else "Fans see it as soon as it is published.",
            color = Muted, fontSize = 12.sp,
        )

        Spacer(Modifier.height(8.dp))
        SectionTitle("Preview")
        Text("As the top story", color = Muted, fontSize = 12.sp)
        FeaturedNews(preview) {}
        Text("In the list", color = Muted, fontSize = 12.sp)
        NewsRow(preview) {}
    }
}
