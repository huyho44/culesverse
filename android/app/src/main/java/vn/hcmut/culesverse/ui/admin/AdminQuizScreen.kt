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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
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
import vn.hcmut.culesverse.domain.model.BankOption
import vn.hcmut.culesverse.domain.model.BankQuestion
import vn.hcmut.culesverse.domain.model.BankQuestionDraft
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
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.SectionTitle
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.asApiError
import vn.hcmut.culesverse.ui.common.formatDate
import vn.hcmut.culesverse.ui.common.humanize
import vn.hcmut.culesverse.ui.common.loadMoreItem
import vn.hcmut.culesverse.ui.common.rememberMessage
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Green
import vn.hcmut.culesverse.ui.theme.Muted

/** Tabs of the bank: questions in the daily pick, and the ones taken out of it. */
private val QUIZ_TABS = listOf(true to "In the daily pick", false to "Turned off")

internal val DIFFICULTIES = listOf("EASY", "MEDIUM", "HARD")

/**
 * FR-27 with change log A-13: the question bank of the daily quiz (5 questions a day: 2 easy,
 * 2 medium, 1 hard, the least recently used first). A question is in the pick as soon as it is
 * saved; turning it off takes it out, nothing is deleted.
 */
class AdminQuizViewModel(active: Boolean, private val repo: AdminRepository) :
    AdminContentViewModel<BankQuestion, BankQuestionDraft>({ cursor -> repo.quizQuestions(active, cursor) }) {

    override suspend fun send(id: String?, draft: BankQuestionDraft) =
        (if (id == null) repo.createQuizQuestion(draft) else repo.updateQuizQuestion(id, draft))
            // No draft step: a saved question counts as published, so save() makes no second call.
            .map { SavedItem(it.id, publishedStatus) }

    /** [status]: PUBLISHED turns the question on, WITHDRAWN turns it off. */
    override suspend fun sendStatus(id: String, status: String) = repo.setQuizQuestionActive(id, status == "PUBLISHED")

    /** Takes a question out of the daily pick, or puts it back. */
    fun toggle(q: BankQuestion, onResult: (String) -> Unit) {
        viewModelScope.launch {
            repo.setQuizQuestionActive(q.id, !q.isActive)
                .onSuccess { onResult(if (q.isActive) "Turned off" else "Back in the daily pick"); refresh(showProgress = false) }
                .onFailure { onResult(it.asApiError().message) }
        }
    }
}

// Same limits as the server (CreateQuizQuestionDto).
private const val PROMPT_MAX = 300
private const val EXPLANATION_MAX = 500
private const val TOPIC_MAX = 50
private const val ANSWER_MAX = 200
internal const val QUIZ_OPTIONS_MIN = 2
internal const val QUIZ_OPTIONS_MAX = 6

/**
 * The answers of a question as the server accepts them (FR-27: "a quiz question without a correct
 * answer is rejected"; 2-6 answers, each at most 200 characters). Empty boxes are left out.
 * [correct] is the index of the right answer among all boxes. null when they can be saved.
 */
internal fun quizOptionsError(labels: List<String>, correct: Int): String? {
    val filled = labels.count { it.isNotBlank() }
    return when {
        filled < QUIZ_OPTIONS_MIN -> "Write at least two answers"
        filled > QUIZ_OPTIONS_MAX -> "At most $QUIZ_OPTIONS_MAX answers"
        labels.any { it.trim().length > ANSWER_MAX } -> "An answer has more than $ANSWER_MAX characters"
        labels.getOrNull(correct).isNullOrBlank() -> "Choose the correct answer"
        else -> null
    }
}

/** The answers to send: empty boxes left out, exactly one marked correct. */
internal fun quizOptions(labels: List<String>, correct: Int): List<BankOption> =
    labels.mapIndexedNotNull { i, label -> label.trim().takeIf { it.isNotEmpty() }?.let { BankOption(label = it, isCorrect = i == correct) } }

/** Opened from Profile > Manage content > Quiz questions. */
@Composable
fun AdminQuizScreen() {
    val nav = LocalNav.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<BankQuestion?>(null) }
    val active = QUIZ_TABS[tab].first
    val vm: AdminQuizViewModel = viewModel(key = "admin-quiz-$active") { AdminQuizViewModel(active, CulesApp.container.admin) }
    val message = rememberMessage()
    val state by vm.state.collectAsState()
    LaunchedEffect(active) { vm.refresh(showProgress = false) }

    Screen("Quiz questions", onBack = nav::popBackStack, actions = {
        IconButton(onClick = { creating = true }) { Icon(Icons.Filled.Add, "New question", tint = Color.White) }
    }) {
        ChipRow(QUIZ_TABS.map { it.second }, tab, { tab = it })
        StateContent(state, { vm.refresh() }, errorTitle = "Could not load questions") { list ->
            if (list.items.isEmpty()) {
                EmptyState(Icons.Filled.Quiz, "Nothing here", "No questions in this list.", "New question") { creating = true }
                return@StateContent
            }
            val listState = rememberLazyListState()
            LaunchedEffect(list.items.first().id) { listState.scrollToItem(0) }
            LazyColumn(state = listState, contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(list.items, key = { it.id }) { q ->
                    QuestionCard(q, onEdit = { editing = q }) { vm.toggle(q, message) }
                }
                loadMoreItem(list, vm::loadMore)
            }
        }
    }

    if (creating || editing != null) {
        val initial = editing
        val close = { creating = false; editing = null; vm.clearSaveError() }
        QuestionEditorDialog(initial, vm.saving, vm.saveError, onDismiss = close) { draft ->
            vm.save(initial?.id, draft, publish = false) { _ -> close(); message(if (initial == null) "Question added" else "Changes saved") }
        }
    }
}

@Composable
private fun QuestionCard(q: BankQuestion, onEdit: () -> Unit, onToggle: () -> Unit) {
    CardBox(onClick = onEdit) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Pill(humanize(q.difficulty), if (q.difficulty == "HARD") Garnet else Blue)
            q.topic?.let { Text(it, color = Muted, fontSize = 12.sp) }
        }
        Spacer(Modifier.height(6.dp))
        Text(q.prompt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        q.options.forEach { o ->
            Text(
                (if (o.isCorrect) "✓ " else "• ") + o.label,
                color = if (o.isCorrect) Green else Muted,
                fontWeight = if (o.isCorrect) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 13.sp,
            )
        }
        q.explanation?.let { Text(it, color = Muted, fontSize = 12.sp) }
        Text(q.lastUsedOn?.let { "Last used ${formatDate(it)}" } ?: "Not used yet", color = Muted, fontSize = 11.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LightButton("Edit", onEdit, Modifier.weight(1f))
            if (q.isActive) LightButton("Turn off", onToggle, Modifier.weight(1f))
            else BlueButton("Turn on", onToggle, Modifier.weight(1f))
        }
    }
}

/**
 * FR-27: the form of a quiz question, the right answer chosen with the round button. An edit only
 * changes quizzes made later: a quiz already taken keeps its own copy (A-13).
 */
@Composable
private fun QuestionEditorDialog(
    initial: BankQuestion?,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (draft: BankQuestionDraft) -> Unit,
) {
    var prompt by rememberSaveable { mutableStateOf(initial?.prompt ?: "") }
    var difficulty by rememberSaveable { mutableStateOf(initial?.difficulty ?: "MEDIUM") }
    var topic by rememberSaveable { mutableStateOf(initial?.topic ?: "") }
    var explanation by rememberSaveable { mutableStateOf(initial?.explanation ?: "") }
    val labels = remember {
        mutableStateListOf<String>().apply { addAll(initial?.options?.map { it.label } ?: listOf("", "", "", "")) }
    }
    var correct by rememberSaveable { mutableIntStateOf(initial?.options?.indexOfFirst { it.isCorrect }?.coerceAtLeast(0) ?: 0) }

    val promptError = tooLong(prompt, PROMPT_MAX)
    val topicError = tooLong(topic, TOPIC_MAX)
    val explanationError = tooLong(explanation, EXPLANATION_MAX)
    val optionsError = quizOptionsError(labels, correct)
    val valid = prompt.isNotBlank() && listOf(promptError, topicError, explanationError, optionsError).all { it == null }

    val draft = BankQuestionDraft(
        prompt = prompt.trim(),
        explanation = explanation.trim().ifEmpty { null },
        topic = topic.trim().ifEmpty { null },
        difficulty = difficulty,
        options = quizOptions(labels, correct),
    )

    EditorDialog(
        if (initial == null) "New quiz question" else "Edit quiz question",
        initial?.let { "PUBLISHED" }, valid, saving, error, onDismiss,
        onSave = { onSave(draft) },
        saveLabel = if (initial == null) "Add to the bank" else "Save changes",
    ) {
        Field("Question *", prompt, { prompt = it }, promptError, minLines = 2)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DIFFICULTIES.forEach { d -> FilterPill(humanize(d), d == difficulty) { difficulty = d } }
        }
        Field("Topic (optional, e.g. legends)", topic, { topic = it }, topicError, singleLine = true)

        SectionTitle("Answers: tap the circle of the right one")
        labels.forEachIndexed { i, value ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = i == correct, onClick = { correct = i })
                Row(Modifier.weight(1f)) { Field("Answer ${i + 1}", value, { labels[i] = it }, singleLine = true) }
                if (labels.size > QUIZ_OPTIONS_MIN) {
                    IconButton(onClick = {
                        correct = when {
                            correct == i -> 0
                            correct > i -> correct - 1
                            else -> correct
                        }
                        labels.removeAt(i)
                    }) { Icon(Icons.Filled.Close, "Remove answer ${i + 1}", tint = Muted) }
                }
            }
        }
        if (labels.size < QUIZ_OPTIONS_MAX) TextButton(onClick = { labels.add("") }) { Text("+ Add an answer") }
        optionsError?.let { Text(it, color = Garnet, fontSize = 12.sp) }

        Field("Explanation shown after the quiz (optional)", explanation, { explanation = it }, explanationError, minLines = 2)
        if (initial != null) {
            Text("Quizzes already taken keep the old version of this question.", color = Muted, fontSize = 12.sp)
        }
    }
}
