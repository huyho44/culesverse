package vn.hcmut.culesverse.ui.news

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.Story
import vn.hcmut.culesverse.domain.repository.ContentRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.Routes
import vn.hcmut.culesverse.ui.common.LightButton
import vn.hcmut.culesverse.ui.common.LoadViewModel
import vn.hcmut.culesverse.ui.common.NewsImage
import vn.hcmut.culesverse.ui.common.Pill
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.formatDate
import vn.hcmut.culesverse.ui.theme.Gold
import vn.hcmut.culesverse.ui.theme.Ink
import vn.hcmut.culesverse.ui.theme.Muted

/**
 * FR-22: the daily story, for reading. Since change log A-13 / M-08 the quiz is separate: the
 * daily quiz from the question bank, linked at the end of the story.
 */
class StoryViewModel(id: String, repo: ContentRepository) : LoadViewModel<Story>({ repo.story(id) })

@Composable
fun StoryScreen(id: String) {
    val vm: StoryViewModel = viewModel(key = "story-$id") { StoryViewModel(id, CulesApp.container.content) }
    val nav = LocalNav.current
    val state by vm.state.collectAsState()

    Screen("Daily story", onBack = nav::popBackStack) {
        StateContent(state, { vm.load() }, errorTitle = "Could not load the story") { story ->
            StoryArticle(story) { nav.navigate(Routes.DAILY_QUIZ) }
        }
    }
}

/** The page of a story (FR-22). Also the administrator's preview before publishing (SCR-17). */
@Composable
fun StoryArticle(story: Story, modifier: Modifier = Modifier, onQuiz: () -> Unit) {
    Column(modifier.verticalScroll(rememberScrollState())) {
        NewsImage(story.imageUrl, Modifier.fillMaxWidth().height(160.dp))
        Column(Modifier.padding(16.dp)) {
            Pill("DAILY STORY", Gold, Ink)
            Spacer(Modifier.height(8.dp))
            Text(story.title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(formatDate(story.publishDate), color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
            Text(story.body, fontSize = 15.sp, lineHeight = 22.sp)
            Spacer(Modifier.height(24.dp))
            LightButton(
                "Take today's quiz",
                onClick = onQuiz,
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Filled.Quiz,
            )
        }
    }
}
