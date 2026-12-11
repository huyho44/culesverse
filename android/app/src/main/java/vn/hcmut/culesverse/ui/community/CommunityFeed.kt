package vn.hcmut.culesverse.ui.community

import java.time.Duration
import java.time.Instant
import vn.hcmut.culesverse.domain.model.DailyQuiz
import vn.hcmut.culesverse.domain.model.Discussion
import vn.hcmut.culesverse.domain.model.Poll

/**
 * Pure rules of the Community tab (change log M-08), unit tested in CommunityFeedTest.
 * No Android or Compose types, so they run as plain JVM tests.
 */

/** How long before kick-off / after kick-off a match is "today's match" at the top of the tab. */
private val HERO_BEFORE: Duration = Duration.ofHours(48)
private val HERO_AFTER: Duration = Duration.ofHours(36)

/**
 * The match thread shown big at the top: the server already lists live matches first, then the
 * soonest upcoming ones, then the latest results (A-13). The first thread is used when its match is
 * live, kicks off within 48 h, or kicked off less than 36 h ago; otherwise there is no hero.
 */
fun heroThread(matchThreads: List<Discussion>, now: Instant = Instant.now()): Discussion? {
    val first = matchThreads.firstOrNull() ?: return null
    val m = first.match ?: return null
    if (m.status == "LIVE") return first
    val kickoff = runCatching { Instant.parse(m.kickoffAt) }.getOrNull() ?: return null
    val ok = when (m.status) {
        "SCHEDULED" -> kickoff.isAfter(now) && Duration.between(now, kickoff) <= HERO_BEFORE
        "FINISHED" -> !kickoff.isAfter(now) && Duration.between(kickoff, now) <= HERO_AFTER
        else -> false
    }
    return if (ok) first else null
}

/** The label of the hero card: what state today's match is in. */
fun heroLabel(status: String): String = when (status) {
    "LIVE" -> "LIVE NOW"
    "FINISHED" -> "FULL TIME"
    else -> "NEXT MATCH"
}

/** The badge of a poll, by who made it (A-13). */
fun pollBadge(kind: String): String = when (kind) {
    "MATCH_PREDICTION" -> "PREDICTION"
    "MATCH_MOTM" -> "PLAYER OF THE MATCH"
    else -> "FAN POLL"
}

/** "Your day" card: what the signed-in user has done today. */
data class DayProgress(val quizDone: Boolean, val hasQuiz: Boolean, val pollsVoted: Int, val pollsOpen: Int) {
    /** Steps done out of the steps there are (the quiz, and voting in every open poll). */
    val done: Int get() = (if (quizDone) 1 else 0) + (if (pollsOpen > 0 && pollsVoted == pollsOpen) 1 else 0)
    val total: Int get() = (if (hasQuiz) 1 else 0) + (if (pollsOpen > 0) 1 else 0)

    /** Fill of the progress bar: voting in some of the polls already counts for part of that step. */
    val fraction: Float get() {
        if (total == 0) return 0f
        val polls = if (pollsOpen > 0) pollsVoted.toFloat() / pollsOpen else 0f
        return ((if (quizDone) 1f else 0f) + polls) / total
    }
}

/** "1 comment", "5 comments". */
fun commentsLabel(count: Int): String = if (count == 1) "1 comment" else "$count comments"

fun dayProgress(quiz: DailyQuiz?, openPolls: List<Poll>): DayProgress = DayProgress(
    quizDone = quiz?.myAttempt != null,
    hasQuiz = quiz != null,
    pollsVoted = openPolls.count { it.myVote != null },
    pollsOpen = openPolls.size,
)
