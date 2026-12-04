package vn.hcmut.culesverse.ui.community

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.Discussion
import vn.hcmut.culesverse.domain.model.Poll
import vn.hcmut.culesverse.domain.model.Story
import vn.hcmut.culesverse.domain.repository.CommunityRepository
import vn.hcmut.culesverse.domain.repository.ContentRepository
import vn.hcmut.culesverse.ui.common.combineResults
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.Routes
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.LoadViewModel
import vn.hcmut.culesverse.ui.common.Pill
import vn.hcmut.culesverse.ui.common.ProgressBar
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.SectionTitle
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.formatDay
import vn.hcmut.culesverse.ui.common.rememberMessage
import vn.hcmut.culesverse.ui.rememberRequireLogin
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Gold
import vn.hcmut.culesverse.ui.theme.Ink
import vn.hcmut.culesverse.ui.theme.Line
import vn.hcmut.culesverse.ui.theme.Muted

data class CommunityData(
    val polls: List<Poll>,
    val story: Story?, // null when no story is published today
    val discussions: List<Discussion>,
)

/** FR-20..22: polls, the daily story and discussions on one page. */
class CommunityViewModel(
    private val communityRepo: CommunityRepository,
    contentRepo: ContentRepository,
) : LoadViewModel<CommunityData>({
    combineResults {
        val polls = async { communityRepo.polls(status = "OPEN") }
        val story = async { contentRepo.todayStory().getOrNull() } // no story today is not an error
        val matchTalks = async { communityRepo.discussions(type = "MATCH") }
        val topics = async { communityRepo.discussions(type = "TOPIC") }
        CommunityData(
            polls.await().getOrThrow(),
            story.await(),
            matchTalks.await().getOrThrow() + topics.await().getOrThrow(),
        )
    }
}) {
    private var shownBefore = false

    /**
     * Called each time the screen comes back (from a discussion, or from another tab). The
     * ViewModel outlives those trips, so without this the comment counts stayed as first loaded.
     * The first call is skipped: init already loads.
     */
    fun onScreenResumed() {
        if (shownBefore) load(showSpinner = false) else shownBefore = true
    }

    /** FR-21: one vote per poll; the response already contains the results. */
    fun vote(pollId: String, optionId: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            communityRepo.vote(pollId, optionId)
                .onSuccess { updated -> update { d -> d.copy(polls = d.polls.map { if (it.id == pollId) updated else it }) } }
                .onFailure { onError(it.message ?: "Could not vote") }
        }
    }
}

/** Figma 08: Community. */
@Composable
fun CommunityScreen(
    vm: CommunityViewModel = viewModel { CommunityViewModel(CulesApp.container.community, CulesApp.container.content) },
) {
    val nav = LocalNav.current
    val message = rememberMessage()
    val requireLogin = rememberRequireLogin()
    val state by vm.state.collectAsState()
    // The nav entry is resumed again when the user returns to it: refresh comment counts and polls.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.onScreenResumed() }

    Screen("Community") {
        StateContent(state, { vm.load() }, errorTitle = "Could not load the community") { data ->
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                data.polls.forEach { poll ->
                    PollCard(poll) { optionId -> requireLogin { vm.vote(poll.id, optionId, message) } }
                    Spacer(Modifier.height(12.dp))
                }
                data.story?.let { story -> StoryCard(story) { nav.navigate(Routes.story(story.id)) } }

                SectionTitle("Match discussions")
                if (data.discussions.isEmpty()) Text("No discussions yet.", color = Muted)
                data.discussions.forEach { d ->
                    DiscussionRow(d) { nav.navigate(Routes.discussion(d.id)) }
                }
            }
        }
    }
}

/**
 * Before voting the options are buttons; after voting (or once closed) they become result bars.
 * The backend hides counts until then (resultsVisible), so the vote is not influenced (FR-21).
 */
@Composable
private fun PollCard(poll: Poll, onVote: (String) -> Unit) {
    CardBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill("FAN POLL", Garnet)
            Spacer(Modifier.weight(1f))
            val closes = if (poll.status == "CLOSED") "Closed" else poll.closesAt?.let { "Closes ${formatDay(it)}" }
            closes?.let { Text(it, color = Muted, fontSize = 12.sp) }
        }
        Spacer(Modifier.height(10.dp))
        Text(poll.question, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))

        val total = poll.totalVotes ?: 0
        poll.options.forEach { o ->
            if (poll.resultsVisible) {
                val percent = if (total > 0) (o.voteCount ?: 0) * 100 / total else 0
                val mine = o.id == poll.myVote
                Row(Modifier.padding(top = 8.dp)) {
                    Text(o.label, fontWeight = if (mine) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f))
                    Text("$percent%", fontWeight = FontWeight.Bold)
                }
                ProgressBar(percent / 100f, color = if (mine) Blue else Muted, modifier = Modifier.padding(top = 4.dp))
            } else {
                Text(
                    o.label,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 8.dp).fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .border(BorderStroke(1.dp, Line), RoundedCornerShape(12.dp))
                        .clickable { onVote(o.id) }
                        .padding(12.dp),
                )
            }
        }
        if (poll.resultsVisible) Text("$total votes", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun StoryCard(story: Story, onClick: () -> Unit) {
    CardBox(color = Blue, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row { Pill("DAILY STORY", Gold, Ink) }
                Spacer(Modifier.height(8.dp))
                Text(story.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                val sub = story.myAttempt?.let { "Quiz done: ${it.score}/${it.total}" } ?: "Read, then take the quiz"
                Text(sub, color = Color.White, fontSize = 13.sp)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Color.White)
        }
    }
}

@Composable
private fun DiscussionRow(d: Discussion, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.AutoMirrored.Filled.Chat, null, tint = Blue)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(d.title, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text("${d.commentCount} comments" + if (d.isOpen) "" else " · closed", color = Muted, fontSize = 12.sp)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Muted)
    }
}
