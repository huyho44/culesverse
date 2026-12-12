package vn.hcmut.culesverse.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.lifecycle.viewmodel.compose.viewModel
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.AdminHighlight
import vn.hcmut.culesverse.domain.model.Highlight
import vn.hcmut.culesverse.domain.model.HighlightDraft
import vn.hcmut.culesverse.domain.model.MatchSummary
import vn.hcmut.culesverse.domain.repository.MatchRepository
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.EmptyState
import vn.hcmut.culesverse.ui.common.ListPadding
import vn.hcmut.culesverse.ui.common.NavRow
import vn.hcmut.culesverse.ui.common.PagedViewModel
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.SectionTitle
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.formatDate
import vn.hcmut.culesverse.ui.common.loadMoreItem
import vn.hcmut.culesverse.ui.matches.HighlightVideos
import vn.hcmut.culesverse.ui.matches.youTubeVideoId
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Muted

// Same limits as the server (CreateHighlightDto).
private const val TITLE_MAX = 200
private const val DESCRIPTION_MAX = 500
private const val SOURCE_MAX = 100

/** The picture YouTube makes for a video (same link as the server's import); null for any other link. */
internal fun youTubeThumbnail(videoUrl: String): String? =
    youTubeVideoId(videoUrl)?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }

/** "Barcelona 2–1 Manchester City", or "Barcelona vs Manchester City" without a score. */
internal fun matchLabel(m: MatchSummary): String {
    val middle = m.score?.let { "${it.home}–${it.away}" } ?: "vs"
    return "${m.homeTeam.name} $middle ${m.awayTeam.name}"
}

/**
 * FR-25: the form of a highlight. The match is chosen from the finished matches, so the video always
 * references an existing one. The preview is the player of the match page: the administrator can
 * watch the video before fans see it. The picture comes from YouTube by itself.
 */
@Composable
fun HighlightEditorDialog(
    initial: AdminHighlight?,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (draft: HighlightDraft, publish: Boolean) -> Unit,
) {
    var matchId by rememberSaveable { mutableStateOf(initial?.matchId) }
    var matchName by rememberSaveable {
        mutableStateOf(initial?.match?.let { "${it.homeTeam.name} vs ${it.awayTeam.name}" } ?: "")
    }
    var title by rememberSaveable { mutableStateOf(initial?.title ?: "") }
    var videoUrl by rememberSaveable { mutableStateOf(initial?.videoUrl ?: "") }
    var source by rememberSaveable { mutableStateOf(initial?.sourceName ?: "FC Barcelona on YouTube") }
    var description by rememberSaveable { mutableStateOf(initial?.description ?: "") }
    var inApp by rememberSaveable { mutableStateOf(initial?.playableInApp ?: true) }
    var choosingMatch by rememberSaveable { mutableStateOf(false) }

    val link = videoUrl.trim()
    val isYouTube = youTubeVideoId(link) != null
    val sameVideo = link == initial?.videoUrl
    val titleError = tooLong(title, TITLE_MAX)
    val linkError = if (isHttpsOrEmpty(link)) null else "Not a valid https:// link"
    val sourceError = tooLong(source, SOURCE_MAX)
    val descriptionError = tooLong(description, DESCRIPTION_MAX)
    val valid = matchId != null && title.isNotBlank() && link.isNotEmpty() && source.isNotBlank() &&
        listOf(titleError, linkError, sourceError, descriptionError).all { it == null }

    val draft = HighlightDraft(
        matchId = matchId.orEmpty(), // the buttons stay disabled until a match is chosen
        title = title.trim(),
        description = description.trim().ifEmpty { null },
        sourceName = source.trim(),
        videoUrl = link,
        playableInApp = inApp && isYouTube,
        // The stored picture and length belong to the stored video: not kept for another link.
        thumbnailUrl = youTubeThumbnail(link) ?: initial?.thumbnailUrl.takeIf { sameVideo },
        durationSec = initial?.durationSec.takeIf { sameVideo },
    )

    EditorDialog(
        if (initial == null) "New highlight" else "Edit highlight",
        initial?.status, valid, saving, error, onDismiss, onSave = { publish -> onSave(draft, publish) },
    ) {
        NavRow(Icons.Filled.SportsSoccer, matchName.ifEmpty { "Choose the match *" }, if (matchId == null) null else "Tap to change the match") {
            choosingMatch = true
        }
        Field("Video link * (https://…)", videoUrl, { videoUrl = it }, linkError, singleLine = true)
        if (initial != null && !sameVideo) {
            Text(
                "To replace an imported video, withdraw it and add a new one. Otherwise the import may add the old video again.",
                color = Garnet, fontSize = 12.sp,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(inApp && isYouTube, { inApp = it }, enabled = isYouTube)
            Text(if (isYouTube || link.isEmpty()) "Play inside the app" else "Not a YouTube video: it opens at its source")
        }
        Field("Title *", title, { title = it }, titleError)
        Field("Source *", source, { source = it }, sourceError, singleLine = true)
        Field("Description (optional)", description, { description = it }, descriptionError, minLines = 2)

        if (link.isNotEmpty() && linkError == null) {
            Spacer(Modifier.height(8.dp))
            SectionTitle("Preview")
            HighlightVideos(
                listOf(
                    Highlight(
                        id = "preview",
                        title = draft.title.ifEmpty { "Your title" },
                        sourceName = draft.sourceName,
                        videoUrl = link,
                        playableInApp = draft.playableInApp,
                        thumbnailUrl = draft.thumbnailUrl,
                        durationSec = draft.durationSec,
                    ),
                ),
            )
        }
    }

    if (choosingMatch) {
        MatchPicker(onDismiss = { choosingMatch = false }) { m ->
            matchId = m.id
            matchName = matchLabel(m)
            if (title.isBlank()) title = "Highlights: ${matchLabel(m)}"
            choosingMatch = false
        }
    }
}

/** Finished matches, the latest first. */
class FinishedMatchesViewModel(repo: MatchRepository) :
    PagedViewModel<MatchSummary>({ cursor -> repo.matches("completed", cursor, limit = 50) })

/** Full-screen list to choose a match; says which matches still have no video. */
@Composable
private fun MatchPicker(onDismiss: () -> Unit, onPick: (MatchSummary) -> Unit) {
    val vm: FinishedMatchesViewModel = viewModel { FinishedMatchesViewModel(CulesApp.container.matches) }
    val state by vm.state.collectAsState()
    // The number of videos per match changes when one is added: ask again at each opening.
    LaunchedEffect(Unit) { vm.refresh(showProgress = false) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Screen("Choose the match", onBack = onDismiss) {
                StateContent(state, { vm.refresh() }, errorTitle = "Could not load matches") { list ->
                    // The Completed list also holds cancelled matches, which have nothing to show.
                    val finished = list.items.filter { it.status == "FINISHED" }
                    if (finished.isEmpty()) {
                        EmptyState(Icons.Filled.SportsSoccer, "No finished match", "A video is added after a match.")
                        return@StateContent
                    }
                    LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(finished, key = { it.id }) { m -> MatchChoice(m) { onPick(m) } }
                        loadMoreItem(list, vm::loadMore)
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchChoice(m: MatchSummary, onClick: () -> Unit) {
    CardBox(onClick = onClick) {
        Text(matchLabel(m), fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text("${m.competition.name} · ${formatDate(m.kickoffAt)}", color = Muted, fontSize = 12.sp)
        if (m.highlightCount == 0) Text("No video yet", color = Garnet, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        else Text("${m.highlightCount} published video(s)", color = Blue, fontSize = 12.sp)
    }
}
