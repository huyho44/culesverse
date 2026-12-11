package vn.hcmut.culesverse.ui.community

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.hcmut.culesverse.domain.model.DailyQuiz
import vn.hcmut.culesverse.domain.model.Discussion
import vn.hcmut.culesverse.domain.model.MatchSummary
import vn.hcmut.culesverse.domain.model.Poll
import vn.hcmut.culesverse.domain.model.Story
import vn.hcmut.culesverse.domain.model.Team
import vn.hcmut.culesverse.ui.club.RemoteLogo
import vn.hcmut.culesverse.ui.common.CardBox
import vn.hcmut.culesverse.ui.common.NewsImage
import vn.hcmut.culesverse.ui.common.Pill
import vn.hcmut.culesverse.ui.common.ProgressBar
import vn.hcmut.culesverse.ui.common.formatDay
import vn.hcmut.culesverse.ui.common.formatRelative
import vn.hcmut.culesverse.ui.common.formatTime
import vn.hcmut.culesverse.ui.matches.FlashingScore
import vn.hcmut.culesverse.ui.matches.LiveRed
import vn.hcmut.culesverse.ui.matches.LiveStatus
import vn.hcmut.culesverse.ui.matches.TeamLogo
import vn.hcmut.culesverse.ui.matches.cardStatus
import vn.hcmut.culesverse.ui.matches.isClockRunning
import vn.hcmut.culesverse.ui.matches.scoreLabel
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Card
import vn.hcmut.culesverse.ui.theme.Garnet
import vn.hcmut.culesverse.ui.theme.Gold
import vn.hcmut.culesverse.ui.theme.Green
import vn.hcmut.culesverse.ui.theme.Ink
import vn.hcmut.culesverse.ui.theme.Line
import vn.hcmut.culesverse.ui.theme.Muted

/*
 * Cards of the Community tab (change log M-08): competition logos, club crests and a background
 * behind every match (the stadium photo when the server sends one, otherwise the club stripes).
 */

// =====================================================================
// Shared pieces
// =====================================================================

/** Stadium photo or club stripes, darkened so white text is always readable on top. */
@Composable
private fun MatchBackdrop(match: MatchSummary?, modifier: Modifier) {
    Box(modifier) {
        NewsImage(match?.backgroundUrl, Modifier.matchParentSize())
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(listOf(Ink.copy(alpha = 0.35f), Ink.copy(alpha = 0.88f))),
            ),
        )
    }
}

/** A logo on a white disc, so dark logos stay visible on the dark backdrop. */
@Composable
private fun LogoDisc(size: Dp, content: @Composable () -> Unit) {
    Box(Modifier.size(size).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { content() }
}

/** Two crests overlapping, home on the left and in front, read in the same order as "home vs away". */
@Composable
private fun CrestPair(home: Team, away: Team, size: Dp) {
    Box(Modifier.width(size * 1.6f).height(size)) {
        Box(Modifier.offset(x = size * 0.6f)) {
            LogoDisc(size) { TeamLogo(away, size * 0.8f) }
        }
        Box(Modifier.border(2.dp, Color.White, CircleShape)) {
            LogoDisc(size) { TeamLogo(home, size * 0.8f) }
        }
    }
}

/** "Barça 2 – 1 Girona" once there is a score, otherwise "Barça vs Girona". */
private fun matchTitle(m: MatchSummary): String =
    scoreLabel(m.score)?.let { "${m.homeTeam.name} $it ${m.awayTeam.name}" } ?: "${m.homeTeam.name} vs ${m.awayTeam.name}"

/** "Live 67′", "FT", or the kick-off day and time. */
private fun matchState(m: MatchSummary): String = when (m.status) {
    "LIVE" -> "Live ${cardStatus(m) ?: ""}".trim()
    "FINISHED" -> "FT"
    "POSTPONED" -> "Postponed"
    "CANCELLED" -> "Cancelled"
    else -> "${formatDay(m.kickoffAt)} ${formatTime(m.kickoffAt)}"
}

// =====================================================================
// Today's match (hero)
// =====================================================================

/** The big card at the top: today's match thread, with its score or kick-off time. */
@Composable
fun MatchHeroCard(thread: Discussion, onClick: () -> Unit) {
    val m = thread.match ?: return
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)) {
        MatchBackdrop(m, Modifier.matchParentSize())
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                m.competition.logoUrl?.let {
                    LogoDisc(24.dp) { RemoteLogo(it, 18.dp) }
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    m.competition.name,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                when (m.status) {
                    "LIVE" -> Pill(heroLabel(m.status), LiveRed)
                    "FINISHED" -> Pill(heroLabel(m.status), Color.White.copy(alpha = 0.2f))
                    else -> Pill(heroLabel(m.status), Gold, Ink)
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                HeroTeam(m.homeTeam, Modifier.weight(1f))
                HeroCentre(m, Modifier.width(120.dp))
                HeroTeam(m.awayTeam, Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            thread.latestComment?.let { c ->
                Text(
                    "“${c.excerpt}” — ${c.authorName}",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.Chat, null, tint = Gold, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Join the match thread", color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(commentsLabel(thread.commentCount), color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun HeroTeam(team: Team, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        LogoDisc(52.dp) { TeamLogo(team, 40.dp) }
        Spacer(Modifier.height(6.dp))
        Text(team.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HeroCentre(m: MatchSummary, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        val score = scoreLabel(m.score)
        if (score != null) {
            FlashingScore(score, Color.White, 30.sp)
            val status = cardStatus(m)
            if (m.status == "LIVE" && status != null) LiveStatus(status, running = isClockRunning(m), color = Color.White)
            else status?.let { Text(it, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        } else {
            Text(formatTime(m.kickoffAt), color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text(formatDay(m.kickoffAt), color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
        }
    }
}

// =====================================================================
// Your day + daily quiz / story
// =====================================================================

/** What the signed-in user has done today; guests get an invitation to sign in instead. */
@Composable
fun YourDayCard(progress: DayProgress, signedIn: Boolean, onSignIn: () -> Unit) {
    CardBox {
        if (!signedIn) {
            Text("Join the community", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text("Sign in to vote, take the daily quiz and comment on matches.", color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Text("Sign in", color = Blue, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onSignIn))
            return@CardBox
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Your day", fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
            if (progress.total > 0) Text("${progress.done}/${progress.total}", color = Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        if (progress.total > 0) {
            val fraction by animateFloatAsState(progress.fraction, tween(600), label = "day")
            ProgressBar(fraction, color = Green, modifier = Modifier.padding(vertical = 8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (progress.hasQuiz) Step("Daily quiz", progress.quizDone)
            if (progress.pollsOpen > 0) Step("Polls ${progress.pollsVoted}/${progress.pollsOpen}", progress.pollsVoted == progress.pollsOpen)
        }
    }
}

@Composable
private fun Step(label: String, done: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (done) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
            null,
            tint = if (done) Green else Muted,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 13.sp, color = if (done) Green else Ink, fontWeight = FontWeight.Medium)
    }
}

/** Half-width card for today's quiz. */
@Composable
fun DailyQuizTile(quiz: DailyQuiz, modifier: Modifier, onClick: () -> Unit) {
    val attempt = quiz.myAttempt
    Tile(
        icon = Icons.Filled.Quiz,
        label = "DAILY QUIZ",
        title = attempt?.let { "Score ${it.score}/${it.total}" } ?: "${quiz.questions.size} questions",
        subtitle = if (attempt != null) "New questions tomorrow" else "One try · about a minute",
        background = Blue,
        modifier = modifier,
        onClick = onClick,
    )
}

/** Half-width card for today's story. */
@Composable
fun StoryTile(story: Story, modifier: Modifier, onClick: () -> Unit) {
    Tile(
        icon = Icons.Filled.AutoStories,
        label = "DAILY STORY",
        title = story.title,
        subtitle = "Read the story",
        background = Garnet,
        modifier = modifier,
        onClick = onClick,
    )
}

@Composable
private fun Tile(
    icon: ImageVector,
    label: String,
    title: String,
    subtitle: String,
    background: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(background).clickable(onClick = onClick).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Gold, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(subtitle, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, maxLines = 1)
    }
}

// =====================================================================
// Polls
// =====================================================================

/**
 * One poll. A poll about a match has a header strip with the background, both crests and the
 * competition; every poll has a badge saying who made it (A-13).
 * Before voting the options are buttons; after voting (or once closed) they become result bars:
 * the backend hides counts until then (resultsVisible), so the vote is not influenced (FR-21).
 */
@Composable
fun PollCard(poll: Poll, modifier: Modifier = Modifier, onVote: (String) -> Unit) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(Card)) {
        val m = poll.match
        if (m != null) {
            Box(Modifier.fillMaxWidth().height(64.dp)) {
                MatchBackdrop(m, Modifier.matchParentSize())
                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    CrestPair(m.homeTeam, m.awayTeam, 34.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            matchTitle(m),
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            m.competition.logoUrl?.let {
                                LogoDisc(14.dp) { RemoteLogo(it, 10.dp) }
                                Spacer(Modifier.width(4.dp))
                            }
                            Text(
                                "${m.competition.name} · ${matchState(m)}",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (poll.kind == "MATCH_PREDICTION") Pill(pollBadge(poll.kind), Gold, Ink) else Pill(pollBadge(poll.kind), Garnet)
                Spacer(Modifier.weight(1f))
                val closes = if (poll.status == "CLOSED") "Closed" else poll.closesAt?.let { "Closes ${formatRelativeFuture(it)}" }
                closes?.let { Text(it, color = Muted, fontSize = 12.sp) }
            }
            Spacer(Modifier.height(10.dp))
            Text(poll.question, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            PollOptions(poll, onVote)
        }
    }
}

/** "in 3 h", "in 2 d", or the date: closing times are in the future. */
private fun formatRelativeFuture(iso: String): String {
    val t = runCatching { java.time.Instant.parse(iso) }.getOrNull() ?: return formatDay(iso)
    val minutes = java.time.Duration.between(java.time.Instant.now(), t).toMinutes()
    return when {
        minutes < 60 -> "in ${minutes.coerceAtLeast(1)} min"
        minutes < 24 * 60 -> "in ${minutes / 60} h"
        minutes < 7 * 24 * 60 -> "in ${minutes / (24 * 60)} d"
        else -> formatDay(iso)
    }
}

@Composable
private fun PollOptions(poll: Poll, onVote: (String) -> Unit) {
    val total = poll.totalVotes ?: 0
    poll.options.forEach { o ->
        if (poll.resultsVisible) {
            val percent = if (total > 0) (o.voteCount ?: 0) * 100 / total else 0
            val mine = o.id == poll.myVote
            // The bars grow when the results appear (after voting).
            val fraction by animateFloatAsState(percent / 100f, tween(700), label = "poll")
            Row(Modifier.padding(top = 8.dp)) {
                Text(
                    (if (mine) "✓ " else "") + o.label,
                    fontWeight = if (mine) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.weight(1f),
                )
                Text("$percent%", fontWeight = FontWeight.Bold)
            }
            ProgressBar(fraction, color = if (mine) Blue else Muted, modifier = Modifier.padding(top = 4.dp))
        } else {
            Text(
                o.label,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 8.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .border(BorderStroke(1.dp, Line), RoundedCornerShape(12.dp))
                    .clickable { onVote(o.id) }
                    .padding(12.dp),
            )
        }
    }
    if (poll.resultsVisible) Text("$total votes", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
}

// =====================================================================
// Discussions
// =====================================================================

/** A match thread: crests, score or kick-off, competition logo, newest comment. */
@Composable
fun MatchThreadRow(d: Discussion, onClick: () -> Unit) {
    val m = d.match
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (m != null) CrestPair(m.homeTeam, m.awayTeam, 30.dp)
        else Icon(Icons.AutoMirrored.Filled.Chat, null, tint = Blue)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(m?.let(::matchTitle) ?: d.title, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            ThreadMeta(listOfNotNull(m?.let(::matchState), commentsLabel(d.commentCount), closedLabel(d)), live = m?.status == "LIVE")
            LatestLine(d)
        }
        m?.competition?.logoUrl?.let {
            Spacer(Modifier.width(8.dp))
            RemoteLogo(it, 20.dp)
        }
    }
}

/** A topic: its title, activity and newest comment. */
@Composable
fun TopicRow(d: Discussion, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(Card), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Filled.Chat, null, tint = Blue, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(d.title, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val activity = d.lastCommentAt ?: d.createdAt
            ThreadMeta(listOfNotNull(commentsLabel(d.commentCount), activity?.let(::formatRelative), closedLabel(d)), live = false)
            LatestLine(d)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Muted)
    }
}

private fun closedLabel(d: Discussion) = if (d.isOpen) null else "closed"

@Composable
private fun ThreadMeta(parts: List<String>, live: Boolean) {
    Text(
        parts.joinToString(" · "),
        color = if (live) LiveRed else Muted,
        fontSize = 12.sp,
        fontWeight = if (live) FontWeight.Bold else FontWeight.Normal,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun LatestLine(d: Discussion) {
    d.latestComment?.let { c ->
        Text(
            "${c.authorName}: ${c.excerpt}",
            color = Ink.copy(alpha = 0.75f),
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
