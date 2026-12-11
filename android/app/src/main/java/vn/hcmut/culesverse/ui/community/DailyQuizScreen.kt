package vn.hcmut.culesverse.ui.community

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.DailyQuiz
import vn.hcmut.culesverse.domain.model.MyAttempt
import vn.hcmut.culesverse.domain.model.QuizQuestion
import vn.hcmut.culesverse.domain.model.QuizReview
import vn.hcmut.culesverse.domain.repository.CommunityRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.common.BlueButton
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.LoadViewModel
import vn.hcmut.culesverse.ui.common.Pill
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.Stripes
import vn.hcmut.culesverse.ui.common.UiState
import vn.hcmut.culesverse.ui.common.formatDate
import vn.hcmut.culesverse.ui.common.rememberMessage
import vn.hcmut.culesverse.ui.rememberRequireLogin
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Gold
import vn.hcmut.culesverse.ui.theme.Green
import vn.hcmut.culesverse.ui.theme.Ink
import vn.hcmut.culesverse.ui.theme.Line
import vn.hcmut.culesverse.ui.theme.Muted

/**
 * FR-22 with change log A-13 / M-08: today's quiz, five questions from the question bank.
 * The server grades the answers; correct options and explanations arrive only after submitting
 * (or in myAttempt.review when the quiz was taken earlier today).
 */
class DailyQuizViewModel(private val repo: CommunityRepository) : LoadViewModel<DailyQuiz>({ repo.todayQuiz() }) {
    val answers = mutableStateMapOf<String, String>() // questionId -> optionId
    var submitting by mutableStateOf(false)
        private set

    fun submit(onError: (String) -> Unit) {
        val quiz = (state.value as? UiState.Success)?.data ?: return
        submitting = true
        viewModelScope.launch {
            repo.submitQuiz(quiz.id, answers.toMap())
                .onSuccess { r ->
                    val review = r.results.map { QuizReview(it.questionId, it.correctOptionId, it.explanation) }
                    update { it.copy(myAttempt = MyAttempt(r.score, r.total, r.submittedAt, review)) }
                }
                .onFailure { onError(it.message ?: "Could not submit") }
            submitting = false
        }
    }
}

@Composable
fun DailyQuizScreen() {
    val vm: DailyQuizViewModel = viewModel { DailyQuizViewModel(CulesApp.container.community) }
    val nav = LocalNav.current
    val state by vm.state.collectAsState()
    val message = rememberMessage()
    val requireLogin = rememberRequireLogin()

    Screen("Daily quiz", onBack = nav::popBackStack) {
        StateContent(state, { vm.load() }, errorTitle = "Could not load today's quiz") { quiz ->
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Stripes(Modifier.fillMaxWidth().height(96.dp))
                Column(Modifier.padding(16.dp)) {
                    Pill("DAILY QUIZ", Gold, Ink)
                    Spacer(Modifier.height(8.dp))
                    Text("${quiz.questions.size} questions about the club", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "${formatDate(quiz.quizDate)} · the same quiz for every culé · one try",
                        color = Muted,
                        fontSize = 12.sp,
                    )

                    val attempt = quiz.myAttempt
                    if (attempt != null) {
                        Spacer(Modifier.height(12.dp))
                        CardBox(color = Blue) {
                            Text(
                                "Your score: ${attempt.score} / ${attempt.total}",
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text("Come back tomorrow for five new questions.", color = Color.White, fontSize = 13.sp)
                        }
                    }
                    quiz.questions.forEachIndexed { i, q ->
                        QuizQuestionItem(i + 1, q, vm.answers[q.id], attempt?.review?.find { it.questionId == q.id }) { optionId ->
                            if (attempt == null) vm.answers[q.id] = optionId
                        }
                    }
                    if (attempt == null) {
                        Spacer(Modifier.height(16.dp))
                        BlueButton(
                            "Submit answers (${vm.answers.size}/${quiz.questions.size})",
                            onClick = { requireLogin { vm.submit(message) } },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !vm.submitting && vm.answers.size == quiz.questions.size,
                        )
                    }
                }
            }
        }
    }
}

/**
 * One question. After grading, the correct option turns green, a wrong choice of this session turns
 * garnet with a cross, and the explanation appears.
 */
@Composable
private fun QuizQuestionItem(number: Int, q: QuizQuestion, selected: String?, review: QuizReview?, onSelect: (String) -> Unit) {
    Spacer(Modifier.height(16.dp))
    Text("$number. ${q.prompt}", fontSize = 15.sp, fontWeight = FontWeight.Medium)
    q.options.forEach { o ->
        val correct = review?.correctOptionId == o.id
        val wrong = review != null && o.id == selected && !correct
        val borderColor = when {
            correct -> Green
            wrong -> Garnet
            o.id == selected -> Blue
            else -> Line
        }
        Text(
            (if (correct) "✓  " else if (wrong) "✗  " else "") + o.label,
            color = if (correct) Green else if (wrong) Garnet else Ink,
            fontWeight = if (correct || o.id == selected) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier
                .padding(top = 6.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .border(BorderStroke(if (borderColor == Line) 1.dp else 2.dp, borderColor), RoundedCornerShape(12.dp))
                .clickable { onSelect(o.id) }
                .padding(12.dp),
        )
    }
    review?.explanation?.let {
        Text(it, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
    }
}
