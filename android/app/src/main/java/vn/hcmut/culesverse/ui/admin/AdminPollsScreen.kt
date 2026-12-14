package vn.hcmut.culesverse.ui.admin

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.AdminPoll
import vn.hcmut.culesverse.domain.model.PollDraft
import vn.hcmut.culesverse.domain.repository.AdminRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.common.BlueButton
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.ChipRow
import vn.hcmut.culesverse.ui.common.EmptyState
import vn.hcmut.culesverse.ui.common.FilterPill
import vn.hcmut.culesverse.ui.common.LightButton
import vn.hcmut.culesverse.ui.common.ListPadding
import vn.hcmut.culesverse.ui.common.Pill
import vn.hcmut.culesverse.ui.common.ProgressBar
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.SectionTitle
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.asApiError
import vn.hcmut.culesverse.ui.common.formatDateTime
import vn.hcmut.culesverse.ui.common.loadMoreItem
import vn.hcmut.culesverse.ui.common.rememberMessage
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Muted
import java.time.Duration
import java.time.Instant

/** The status tabs of a poll: DRAFT -> OPEN -> CLOSED, one way only (admin-poll-rules.ts). */
internal val POLL_STATUSES = listOf("DRAFT" to "Drafts", "OPEN" to "Open", "CLOSED" to "Closed")

/**
 * FR-27: polls. One ViewModel per status tab, so every poll of a tab has the tab's status: an edit
 * in the Drafts tab may change the options, an edit in the Open tab may not (votes point at them).
 */
class AdminPollsViewModel(private val status: String, private val repo: AdminRepository) :
    AdminContentViewModel<AdminPoll, PollDraft>({ cursor -> repo.polls(status, cursor) }) {

    override val publishedStatus = "OPEN"

    override suspend fun send(id: String?, draft: PollDraft) =
        (if (id == null) repo.createPoll(draft) else repo.updatePoll(id, draft, isDraft = status == "DRAFT"))
            .map { SavedItem(it.id, it.status) }

    override suspend fun sendStatus(id: String, status: String) = repo.setPollStatus(id, status)

    /** Opens the prediction and player-of-the-match polls the 10-minute job would open (A-13). */
    fun runAuto(onResult: (String) -> Unit) {
        viewModelScope.launch {
            repo.runAutoPolls()
                .onSuccess {
                    onResult("${it.predictionsOpened} prediction(s) opened, ${it.predictionsUpdated} updated, ${it.motmOpened} player-of-the-match")
                    refresh(showProgress = false)
                }
                .onFailure { onResult(it.asApiError().message) }
        }
    }
}

// Same limits as the server (CreatePollDto).
private const val QUESTION_MAX = 300
private const val OPTION_MAX = 150
internal const val POLL_OPTIONS_MIN = 2
internal const val POLL_OPTIONS_MAX = 10

/**
 * The options of a poll as the server accepts them (FR-27: at least two; at most 10, each at most
 * 150 characters, no two the same). Empty boxes are left out. null when they can be saved.
 */
internal fun pollOptionsError(options: List<String>): String? {
    val filled = options.map { it.trim() }.filter { it.isNotEmpty() }
    return when {
        filled.size < POLL_OPTIONS_MIN -> "Write at least two options"
        filled.size > POLL_OPTIONS_MAX -> "At most $POLL_OPTIONS_MAX options"
        filled.any { it.length > OPTION_MAX } -> "An option has more than $OPTION_MAX characters"
        filled.toSet().size != filled.size -> "Two options are the same"
        else -> null
    }
}

/** How long a new poll stays open; null days = until an administrator closes it. */
internal val CLOSE_CHOICES = listOf("No end" to null, "1 day" to 1L, "3 days" to 3L, "1 week" to 7L)

/** "Automatic" for a poll the server opened by itself (A-13), null for one an administrator wrote. */
internal fun pollKindLabel(kind: String): String? = when (kind) {
    "MATCH_PREDICTION" -> "Automatic · prediction"
    "MATCH_MOTM" -> "Automatic · player of the match"
    else -> null
}

/** Opened from Profile > Manage content > Polls. */
@Composable
fun AdminPollsScreen() {
    val nav = LocalNav.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<AdminPoll?>(null) }
    var closing by remember { mutableStateOf<AdminPoll?>(null) }
    val status = POLL_STATUSES[tab].first
    val vm: AdminPollsViewModel = viewModel(key = "admin-polls-$status") { AdminPollsViewModel(status, CulesApp.container.admin) }
    val message = rememberMessage()
    val state by vm.state.collectAsState()
    LaunchedEffect(status) { vm.refresh(showProgress = false) }

    Screen("Manage polls", onBack = nav::popBackStack, actions = {
        IconButton(onClick = { message("Opening match polls…"); vm.runAuto(message) }) {
            Icon(Icons.Filled.AutoMode, "Open match polls now", tint = Color.White)
        }
        IconButton(onClick = { creating = true }) { Icon(Icons.Filled.Add, "New poll", tint = Color.White) }
    }) {
        ChipRow(POLL_STATUSES.map { it.second }, tab, { tab = it })
        StateContent(state, { vm.refresh() }, errorTitle = "Could not load polls") { list ->
            if (list.items.isEmpty()) {
                EmptyState(Icons.Filled.HowToVote, "Nothing here", "No polls with this status.", "New poll") { creating = true }
                return@StateContent
            }
            val listState = rememberLazyListState()
            LaunchedEffect(list.items.first().id) { listState.scrollToItem(0) }
            LazyColumn(state = listState, contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(list.items, key = { it.id }) { p ->
                    AdminPollCard(
                        p,
                        onEdit = { editing = p },
                        onOpen = { vm.setStatus(p.id, "OPEN", message) },
                        onClose = { closing = p },
                    )
                }
                loadMoreItem(list, vm::loadMore)
            }
        }
    }

    closing?.let { p ->
        ConfirmDialog(
            "Close this poll?",
            "Fans can no longer vote. The results stay visible, and a closed poll cannot be opened again.",
            "Close poll",
            onDismiss = { closing = null },
        ) { vm.setStatus(p.id, "CLOSED", message) }
    }

    if (creating || editing != null) {
        val initial = editing
        val close = { creating = false; editing = null; vm.clearSaveError() }
        PollEditorDialog(initial, vm.saving, vm.saveError, onDismiss = close) { draft, publish ->
            vm.save(initial?.id, draft, publish) { result -> close(); message(result) }
        }
    }
}

/** Question, who opened it, when it closes, the votes per option; then the actions its status allows. */
@Composable
private fun AdminPollCard(p: AdminPoll, onEdit: () -> Unit, onOpen: () -> Unit, onClose: () -> Unit) {
    val closed = p.status == "CLOSED"
    CardBox(onClick = if (closed) null else onEdit) {
        pollKindLabel(p.kind)?.let { Pill(it, Blue); Spacer(Modifier.height(6.dp)) }
        Text(p.question, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        val total = p.options.sumOf { it.voteCount }
        val closes = p.closesAt?.let { (if (closed) "Closed " else "Closes ") + formatDateTime(it) }
        Text(listOfNotNull("$total vote(s)", closes).joinToString(" · "), color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        p.options.forEach { o ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(o.label, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text("${o.voteCount}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            ProgressBar(if (total == 0) 0f else o.voteCount.toFloat() / total)
            Spacer(Modifier.height(4.dp))
        }
        if (closed) return@CardBox
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LightButton("Edit", onEdit, Modifier.weight(1f))
            if (p.status == "DRAFT") BlueButton("Open", onOpen, Modifier.weight(1f))
            else LightButton("Close", onClose, Modifier.weight(1f))
        }
    }
}

/**
 * FR-27: the poll form. A draft can change everything; an open poll only its question and closing
 * time. The preview is the list of options fans will vote on.
 */
@Composable
private fun PollEditorDialog(
    initial: AdminPoll?,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (draft: PollDraft, publish: Boolean) -> Unit,
) {
    val optionsLocked = initial != null && initial.status != "DRAFT"
    var question by rememberSaveable { mutableStateOf(initial?.question ?: "") }
    val options = remember {
        mutableStateListOf<String>().apply {
            addAll(initial?.options?.map { it.label } ?: listOf("", ""))
        }
    }
    // -1 = keep the closing time the poll already has
    // "Keep" only for a closing time still to come: a past one would be refused (or close the poll).
    val canKeep = initial?.closesAt?.let { runCatching { Instant.parse(it) }.getOrNull() }?.isAfter(Instant.now()) == true
    var closeChoice by rememberSaveable { mutableIntStateOf(if (canKeep) -1 else 0) }

    val questionError = tooLong(question, QUESTION_MAX)
    val optionsError = if (optionsLocked) null else pollOptionsError(options)
    val closesAt = when (closeChoice) {
        -1 -> initial?.closesAt
        else -> CLOSE_CHOICES[closeChoice].second?.let { Instant.now().plus(Duration.ofDays(it)).toString() }
    }
    val valid = question.isNotBlank() && questionError == null && optionsError == null

    val draft = PollDraft(
        question = question.trim(),
        options = options.map { it.trim() }.filter { it.isNotEmpty() },
        closesAt = closesAt,
        matchId = initial?.matchId,
    )

    EditorDialog(
        if (initial == null) "New poll" else "Edit poll",
        // An open poll is already "published": the form only offers "Save changes".
        if (initial?.status == "OPEN") "PUBLISHED" else initial?.status,
        valid, saving, error, onDismiss, onSave = { publish -> onSave(draft, publish) },
    ) {
        Field("Question *", question, { question = it }, questionError)

        SectionTitle("Options")
        if (optionsLocked) {
            Text("Fans have voted on these options, so they cannot change any more.", color = Muted, fontSize = 13.sp)
            options.forEach { Text("• $it", fontSize = 14.sp) }
        } else {
            options.forEachIndexed { i, value ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f)) { Field("Option ${i + 1}", value, { options[i] = it }, tooLong(value, OPTION_MAX), singleLine = true) }
                    if (options.size > POLL_OPTIONS_MIN) {
                        IconButton(onClick = { options.removeAt(i) }) { Icon(Icons.Filled.Close, "Remove option ${i + 1}", tint = Muted) }
                    }
                }
            }
            if (options.size < POLL_OPTIONS_MAX) TextButton(onClick = { options.add("") }) { Text("+ Add an option") }
            optionsError?.let { Text(it, color = Garnet, fontSize = 12.sp) }
        }

        SectionTitle("Voting ends")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (canKeep) FilterPill("Keep", closeChoice == -1) { closeChoice = -1 }
            CLOSE_CHOICES.forEachIndexed { i, (label, _) -> FilterPill(label, closeChoice == i) { closeChoice = i } }
        }
        Text(
            closesAt?.let { "Closes ${formatDateTime(it)}" } ?: "Open until you close it",
            color = Muted, fontSize = 12.sp,
        )
    }
}
