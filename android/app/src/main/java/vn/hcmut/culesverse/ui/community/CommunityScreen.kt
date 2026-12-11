package vn.hcmut.culesverse.ui.community

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.DailyQuiz
import vn.hcmut.culesverse.domain.model.Discussion
import vn.hcmut.culesverse.domain.model.Poll
import vn.hcmut.culesverse.domain.model.Story
import vn.hcmut.culesverse.domain.repository.CommunityRepository
import vn.hcmut.culesverse.domain.repository.ContentRepository
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.Routes
import vn.hcmut.culesverse.ui.common.LightButton
import vn.hcmut.culesverse.ui.common.LoadViewModel
import vn.hcmut.culesverse.ui.common.PagedList
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.SectionTitle
import vn.hcmut.culesverse.ui.common.StateContent
import vn.hcmut.culesverse.ui.common.TextTabs
import vn.hcmut.culesverse.ui.common.UiState
import vn.hcmut.culesverse.ui.common.combineResults
import vn.hcmut.culesverse.ui.common.rememberMessage
import vn.hcmut.culesverse.ui.currentSession
import vn.hcmut.culesverse.ui.rememberRequireLogin
import vn.hcmut.culesverse.ui.theme.Muted

data class CommunityData(
    val polls: List<Poll>,
    val quiz: DailyQuiz?, // null while the question bank is empty
    val story: Story?, // null when no story is published
    val matchThreads: PagedList<Discussion>,
    val topics: PagedList<Discussion>,
)

/** FR-17..22 on one page (change log M-08): today's match, your day, quiz, story, polls, discussions. */
class CommunityViewModel(
    private val communityRepo: CommunityRepository,
    contentRepo: ContentRepository,
) : LoadViewModel<CommunityData>({
    combineResults {
        val polls = async { communityRepo.polls(status = "OPEN") }
        val quiz = async { communityRepo.todayQuiz().getOrNull() } // no quiz is not an error
        val story = async { contentRepo.todayStory().getOrNull() } // no story today is not an error
        val matchThreads = async { communityRepo.discussions(type = "MATCH") }
        val topics = async { communityRepo.discussions(type = "TOPIC") }
        CommunityData(
            polls.await().getOrThrow(),
            quiz.await(),
            story.await(),
            matchThreads.await().getOrThrow().let { PagedList(it.items, it.nextCursor) },
            topics.await().getOrThrow().let { PagedList(it.items, it.nextCursor) },
        )
    }
}) {
    private var shownBefore = false

    /**
     * Called each time the screen comes back (from a discussion, the quiz, or another tab). The
     * ViewModel outlives those trips, so without this the counts and the quiz score stayed as
     * first loaded. The first call is skipped: init already loads.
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

    /** Next page of match threads or topics (the server orders them, A-13). */
    fun loadMore(type: String, onError: (String) -> Unit) {
        val data = (state.value as? UiState.Success)?.data ?: return
        val list = if (type == "MATCH") data.matchThreads else data.topics
        val cursor = list.nextCursor ?: return
        if (list.loadingMore) return
        setList(type) { it.copy(loadingMore = true) }
        viewModelScope.launch {
            communityRepo.discussions(type, cursor)
                .onSuccess { page -> setList(type) { PagedList(it.items + page.items, page.nextCursor) } }
                .onFailure {
                    setList(type) { l -> l.copy(loadingMore = false) }
                    onError(it.message ?: "Could not load more")
                }
        }
    }

    private fun setList(type: String, transform: (PagedList<Discussion>) -> PagedList<Discussion>) = update { d ->
        if (type == "MATCH") d.copy(matchThreads = transform(d.matchThreads)) else d.copy(topics = transform(d.topics))
    }
}

/** Figma 08: Community, reorganised (change log M-08). */
@Composable
fun CommunityScreen(
    vm: CommunityViewModel = viewModel { CommunityViewModel(CulesApp.container.community, CulesApp.container.content) },
) {
    val nav = LocalNav.current
    val message = rememberMessage()
    val requireLogin = rememberRequireLogin()
    val signedIn = currentSession() != null
    val state by vm.state.collectAsState()
    // The nav entry is resumed again when the user returns to it: refresh counts, polls and the quiz.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.onScreenResumed() }
    var tab by rememberSaveable { mutableIntStateOf(0) } // 0 = matches, 1 = topics

    Screen("Community") {
        StateContent(state, { vm.load() }, errorTitle = "Could not load the community") { data ->
            Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 16.dp)) {
                val side = Modifier.padding(horizontal = 16.dp)

                // 1. Today's match: the thread fans are most likely looking for.
                heroThread(data.matchThreads.items)?.let { hero ->
                    Column(side) {
                        MatchHeroCard(hero) { nav.navigate(Routes.discussion(hero.id)) }
                        Spacer(Modifier.height(12.dp))
                    }
                }

                // 2. What there is to do today, and how much of it is done.
                Column(side) {
                    YourDayCard(dayProgress(data.quiz, data.polls), signedIn) { nav.navigate(Routes.SIGN_IN) }
                }

                // 3. Daily quiz and daily story side by side.
                if (data.quiz != null || data.story != null) {
                    // IntrinsicSize.Min + fillMaxHeight: both tiles take the height of the taller one.
                    Row(
                        side.padding(top = 12.dp).height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val tile = Modifier.weight(1f).fillMaxHeight()
                        data.quiz?.let { DailyQuizTile(it, tile) { nav.navigate(Routes.DAILY_QUIZ) } }
                        data.story?.let { s -> StoryTile(s, tile) { nav.navigate(Routes.story(s.id)) } }
                    }
                }

                // 4. Polls: one card per page, the next one peeks in from the right.
                if (data.polls.isNotEmpty()) {
                    val pager = rememberPagerState { data.polls.size }
                    Row(side, verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle("Fan polls", Modifier.weight(1f))
                        if (data.polls.size > 1) Text("${pager.currentPage + 1} / ${data.polls.size}", color = Muted, fontSize = 12.sp)
                    }
                    HorizontalPager(
                        state = pager,
                        contentPadding = PaddingValues(start = 16.dp, end = if (data.polls.size > 1) 40.dp else 16.dp),
                        pageSpacing = 12.dp,
                        verticalAlignment = Alignment.Top,
                    ) { page ->
                        val poll = data.polls[page]
                        PollCard(poll) { optionId -> requireLogin { vm.vote(poll.id, optionId, message) } }
                    }
                }

                // 5. Discussions, in two tabs with their own order (A-13).
                Spacer(Modifier.height(8.dp))
                Column(side) {
                    TextTabs(listOf("Match threads", "Topics"), tab) { tab = it }
                    val type = if (tab == 0) "MATCH" else "TOPIC"
                    val list = if (tab == 0) data.matchThreads else data.topics
                    if (list.items.isEmpty()) {
                        Text(
                            if (tab == 0) "No match threads this week yet." else "No topics yet: they appear here when the club opens one.",
                            color = Muted,
                            modifier = Modifier.padding(vertical = 16.dp),
                        )
                    }
                    list.items.forEach { d ->
                        if (tab == 0) MatchThreadRow(d) { nav.navigate(Routes.discussion(d.id)) }
                        else TopicRow(d) { nav.navigate(Routes.discussion(d.id)) }
                    }
                    if (list.nextCursor != null) {
                        LightButton(
                            if (list.loadingMore) "Loading…" else "Show more",
                            onClick = { vm.loadMore(type, message) },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                    }
                }
            }
        }
    }
}
