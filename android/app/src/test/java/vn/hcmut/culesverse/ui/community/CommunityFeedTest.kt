package vn.hcmut.culesverse.ui.community

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import vn.hcmut.culesverse.domain.model.CompetitionRef
import vn.hcmut.culesverse.domain.model.DailyQuiz
import vn.hcmut.culesverse.domain.model.Discussion
import vn.hcmut.culesverse.domain.model.MatchSummary
import vn.hcmut.culesverse.domain.model.MyAttempt
import vn.hcmut.culesverse.domain.model.Poll
import vn.hcmut.culesverse.domain.model.Team

/** Change log M-08: which match is "today's", the poll badges and the "Your day" counts. */
class CommunityFeedTest {
    private val now = Instant.parse("2026-12-11T12:00:00Z")
    private fun hoursFromNow(h: Long) = now.plusSeconds(h * 3600).toString()

    private fun thread(status: String, kickoff: String) = Discussion(
        id = "d-$status-$kickoff",
        type = "MATCH",
        title = "Barça vs Girona",
        isOpen = true,
        match = MatchSummary(
            id = "m1",
            competition = CompetitionRef("c1", "LaLiga"),
            homeTeam = Team("t1", "FC Barcelona"),
            awayTeam = Team("t2", "Girona FC"),
            kickoffAt = kickoff,
            status = status,
        ),
    )

    @Test
    fun liveMatchIsAlwaysTheHero() {
        val live = thread("LIVE", hoursFromNow(-1))
        assertSame(live, heroThread(listOf(live, thread("SCHEDULED", hoursFromNow(5))), now))
    }

    @Test
    fun upcomingMatchIsTheHeroWithin48Hours() {
        assertEquals("NEXT MATCH", heroLabel("SCHEDULED"))
        val soon = thread("SCHEDULED", hoursFromNow(30))
        assertSame(soon, heroThread(listOf(soon), now))
        assertNull(heroThread(listOf(thread("SCHEDULED", hoursFromNow(72))), now))
    }

    @Test
    fun finishedMatchStaysTheHeroFor36Hours() {
        val recent = thread("FINISHED", hoursFromNow(-20))
        assertSame(recent, heroThread(listOf(recent), now))
        assertNull(heroThread(listOf(thread("FINISHED", hoursFromNow(-40))), now))
    }

    @Test
    fun noHeroWithoutThreadsOrMatch() {
        assertNull(heroThread(emptyList(), now))
        assertNull(heroThread(listOf(thread("POSTPONED", hoursFromNow(10))), now))
        assertNull(heroThread(listOf(Discussion("t", "TOPIC", "Topic", true)), now))
    }

    @Test
    fun pollBadgeSaysWhoMadeIt() {
        assertEquals("PREDICTION", pollBadge("MATCH_PREDICTION"))
        assertEquals("PLAYER OF THE MATCH", pollBadge("MATCH_MOTM"))
        assertEquals("FAN POLL", pollBadge("MANUAL"))
    }

    private fun poll(id: String, myVote: String?) =
        Poll(id = id, question = "?", status = "OPEN", createdAt = now.toString(), myVote = myVote, resultsVisible = myVote != null, options = emptyList())

    @Test
    fun yourDayCountsTheQuizAndVotingInEveryOpenPoll() {
        val quizDone = DailyQuiz("q", "2026-12-11", emptyList(), MyAttempt(4, 5, now.toString()))
        val all = dayProgress(quizDone, listOf(poll("a", "o1"), poll("b", "o2")))
        assertEquals(2 to 2, all.done to all.total)

        val half = dayProgress(quizDone.copy(myAttempt = null), listOf(poll("a", "o1"), poll("b", null)))
        assertEquals(0 to 2, half.done to half.total)
        assertEquals(1, half.pollsVoted)

        val nothingToDo = dayProgress(null, emptyList())
        assertEquals(0 to 0, nothingToDo.done to nothingToDo.total)
    }

    @Test
    fun progressBarCountsPartOfThePollStep() {
        val oneOfFour = dayProgress(null, listOf(poll("a", "o1"), poll("b", null), poll("c", null), poll("d", null)))
        assertEquals(0.25f, oneOfFour.fraction, 0.001f)
        val quizAndHalf = dayProgress(
            DailyQuiz("q", "2026-12-11", emptyList(), MyAttempt(5, 5, now.toString())),
            listOf(poll("a", "o1"), poll("b", null)),
        )
        assertEquals(0.75f, quizAndHalf.fraction, 0.001f)
        assertEquals(0f, dayProgress(null, emptyList()).fraction, 0f)
    }

    @Test
    fun commentCountIsSingularForOne() {
        assertEquals("0 comments", commentsLabel(0))
        assertEquals("1 comment", commentsLabel(1))
        assertEquals("5 comments", commentsLabel(5))
    }
}
