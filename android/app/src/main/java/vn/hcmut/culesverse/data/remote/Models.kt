package vn.hcmut.culesverse.data.remote

import kotlinx.serialization.Serializable

/*
 * JSON shapes of the CulesVerse API (backend/src, mappers and services). Field names match the backend exactly.
 * Timestamps stay ISO 8601 strings and are formatted in ui/common/Format.kt.
 * A value the backend sends as null is "not supplied" (never 0): keep it nullable here.
 */

// ---------- Common ----------

/** Every list endpoint: { items, nextCursor } (cursor pagination, Section 5.2). */
@Serializable
data class Page<T>(val items: List<T> = emptyList(), val nextCursor: String? = null)

@Serializable
data class ErrorBody(val error: ErrorInfo? = null, val requestId: String? = null)

@Serializable
data class ErrorInfo(val code: String, val message: String, val details: List<ErrorDetail>? = null)

@Serializable
data class ErrorDetail(val field: String, val issue: String)

@Serializable
data class Author(val id: String, val displayName: String)

// ---------- Identity ----------

@Serializable
data class LoginRequest(val email: String, val password: String)

@Serializable
data class RegisterRequest(val email: String, val password: String, val displayName: String)

@Serializable
data class RefreshRequest(val refreshToken: String)

@Serializable
data class SessionUser(val id: String, val displayName: String, val role: String)

@Serializable
data class SessionResponse(
    val accessToken: String,
    val accessTokenExpiresIn: Long,
    val refreshToken: String,
    val user: SessionUser,
)

@Serializable
data class UserProfile(
    val id: String,
    val email: String,
    val displayName: String,
    val avatarUrl: String? = null,
    val city: String? = null,
    val role: String,
    val createdAt: String,
)

@Serializable
data class UpdateProfileRequest(val displayName: String? = null, val city: String? = null)

// ---------- Content ----------

@Serializable
data class NewsItem(
    val id: String,
    val title: String,
    val summary: String? = null,
    val body: String? = null,
    val publisher: String? = null,
    val sourceUrl: String? = null,
    val publishedAt: String? = null,
    val isOfficial: Boolean = false,
    val thumbnailUrl: String? = null,
    val status: String? = null, // only in admin lists
)

@Serializable
data class ClubProfile(
    val name: String,
    val foundedYear: Int? = null,
    val stadium: String? = null,
    val summary: String? = null,
)

@Serializable
data class HistoryEntry(
    val id: String,
    val category: String,
    val title: String,
    val periodLabel: String? = null,
    val eventDate: String? = null,
    val description: String? = null,
    val imageUrl: String? = null,
    val source: String? = null,
)

@Serializable
data class Story(
    val id: String,
    val title: String,
    val body: String,
    val imageUrl: String? = null,
    val publishDate: String,
    val quiz: Quiz? = null,
    val myAttempt: MyAttempt? = null,
)

@Serializable
data class Quiz(val id: String, val questions: List<QuizQuestion>)

@Serializable
data class QuizQuestion(val id: String, val prompt: String, val options: List<QuizOption>)

@Serializable
data class QuizOption(val id: String, val label: String)

@Serializable
data class MyAttempt(
    val score: Int,
    val total: Int,
    val submittedAt: String,
    val review: List<QuizReview> = emptyList(),
)

@Serializable
data class QuizReview(val questionId: String, val correctOptionId: String? = null, val explanation: String? = null)

@Serializable
data class QuizAnswer(val questionId: String, val optionId: String)

@Serializable
data class QuizAttemptRequest(val answers: List<QuizAnswer>)

@Serializable
data class QuizAttemptResult(
    val quizId: String,
    val score: Int,
    val total: Int,
    val submittedAt: String,
    val results: List<QuizQuestionResult>,
)

@Serializable
data class QuizQuestionResult(
    val questionId: String,
    val selectedOptionId: String,
    val correctOptionId: String? = null,
    val isCorrect: Boolean,
    val explanation: String? = null,
)

// ---------- Match ----------

@Serializable
data class Team(val id: String, val name: String, val crestUrl: String? = null, val shortName: String? = null)

@Serializable
data class CompetitionRef(val id: String, val name: String, val season: Int? = null)

@Serializable
data class Score(val home: Int, val away: Int)

@Serializable
data class MatchSummary(
    val id: String,
    val competition: CompetitionRef,
    val homeTeam: Team,
    val awayTeam: Team,
    val kickoffAt: String,
    val status: String, // SCHEDULED | LIVE | FINISHED | POSTPONED | CANCELLED
    val score: Score? = null,
    val lastSyncedAt: String? = null,
    // detail only (GET /matches/{id})
    val stadium: String? = null,
    val discussionId: String? = null,
    val highlightCount: Int = 0,
    val watchPartyCount: Int = 0,
)

@Serializable
data class StatLine(val type: String, val home: Double? = null, val away: Double? = null)

@Serializable
data class MatchStatistics(val matchId: String, val available: Boolean, val statistics: List<StatLine> = emptyList())

@Serializable
data class MatchEvent(
    val id: String,
    val minute: Int,
    val extraMinute: Int? = null,
    val type: String,
    val side: String, // HOME | AWAY
    val teamId: String,
    val playerName: String? = null,
    val detail: String? = null,
)

@Serializable
data class MatchEvents(val matchId: String, val available: Boolean, val events: List<MatchEvent> = emptyList())

@Serializable
data class LineupPlayer(val playerName: String, val shirtNumber: Int? = null, val position: String? = null)

@Serializable
data class Lineup(
    val side: String,
    val team: Team,
    val formation: String? = null,
    val starters: List<LineupPlayer> = emptyList(),
    val substitutes: List<LineupPlayer> = emptyList(),
)

@Serializable
data class MatchLineups(val matchId: String, val available: Boolean, val lineups: List<Lineup> = emptyList())

@Serializable
data class Highlight(
    val id: String,
    val title: String,
    val description: String? = null,
    val sourceName: String? = null,
    val videoUrl: String,
    val playableInApp: Boolean = false,
    val thumbnailUrl: String? = null,
    val durationSec: Int? = null,
    val publishedAt: String? = null,
)

@Serializable
data class StandingRow(
    val position: Int,
    val team: Team,
    val played: Int,
    val won: Int,
    val drawn: Int,
    val lost: Int,
    val goalsFor: Int,
    val goalsAgainst: Int,
    val goalDifference: Int,
    val points: Int,
)

@Serializable
data class Standings(
    val competition: CompetitionRef,
    val available: Boolean,
    val updatedAt: String? = null,
    val rows: List<StandingRow> = emptyList(),
)

// ---------- Venue ----------

@Serializable
data class NextScreening(val watchPartyId: String, val matchId: String, val startsAt: String)

@Serializable
data class VenueSummary(
    val id: String,
    val name: String,
    val area: String? = null,
    val latitude: Double,
    val longitude: Double,
    val avgRating: Double? = null,
    val reviewCount: Int = 0,
    val screensSelectedMatch: Boolean = false,
    val nextScreening: NextScreening? = null,
)

@Serializable
data class Screening(
    val watchPartyId: String,
    val title: String,
    val startsAt: String,
    val capacity: Int? = null,
    val attendeeCount: Int = 0,
    val match: MatchSummary,
)

@Serializable
data class MyReview(
    val id: String,
    val rating: Int,
    val content: String? = null,
    val status: String,
    val createdAt: String,
)

@Serializable
data class VenueDetail(
    val id: String,
    val name: String,
    val address: String? = null,
    val city: String,
    val area: String? = null,
    val latitude: Double,
    val longitude: Double,
    val phone: String? = null,
    val description: String? = null,
    val imageUrl: String? = null,
    val avgRating: Double? = null,
    val reviewCount: Int = 0,
    val screenings: List<Screening> = emptyList(),
    val myReview: MyReview? = null,
)

@Serializable
data class Review(
    val id: String,
    val venueId: String,
    val rating: Int,
    val content: String? = null,
    val createdAt: String,
    val author: Author,
)

@Serializable
data class ReviewRequest(val rating: Int, val content: String?)

@Serializable
data class PartyVenue(
    val id: String,
    val name: String,
    val address: String? = null,
    val city: String,
    val area: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
)

@Serializable
data class WatchParty(
    val id: String,
    val title: String,
    val description: String? = null,
    val organizerName: String? = null,
    val startsAt: String,
    val capacity: Int? = null,
    val attendeeCount: Int = 0,
    val cancelled: Boolean = false,
    val hasStarted: Boolean = false,
    val attending: Boolean? = null, // null for guests
    val venue: PartyVenue,
    val match: MatchSummary,
)

@Serializable
data class AttendanceState(val watchPartyId: String, val attending: Boolean, val attendeeCount: Int)

// ---------- Community ----------

@Serializable
data class Discussion(
    val id: String,
    val type: String,
    val title: String,
    val isOpen: Boolean,
    val matchId: String? = null,
    val createdAt: String? = null,
    val commentCount: Int = 0,
)

@Serializable
data class Comment(
    val id: String,
    val discussionId: String,
    val parentId: String? = null,
    val status: String, // VISIBLE | HIDDEN | DELETED
    val author: Author? = null,
    val content: String? = null,
    val createdAt: String,
    val editedAt: String? = null,
    val replies: List<Comment> = emptyList(),
)

@Serializable
data class CommentPage(
    val discussion: Discussion,
    val items: List<Comment> = emptyList(),
    val nextCursor: String? = null,
)

@Serializable
data class CreateCommentRequest(val clientRequestId: String, val content: String, val parentId: String? = null)

@Serializable
data class PollOption(val id: String, val label: String, val voteCount: Int? = null)

@Serializable
data class Poll(
    val id: String,
    val question: String,
    val status: String, // OPEN | CLOSED
    val closesAt: String? = null,
    val matchId: String? = null,
    val createdAt: String,
    val myVote: String? = null,
    val resultsVisible: Boolean,
    val totalVotes: Int? = null,
    val options: List<PollOption>,
)

@Serializable
data class VoteRequest(val optionId: String)

// ---------- Moderation ----------

@Serializable
data class CreateReportRequest(val targetType: String, val targetId: String, val reason: String, val note: String? = null)

@Serializable
data class ReportCreated(val id: String, val status: String, val createdAt: String)

@Serializable
data class ReportTarget(
    val type: String, // COMMENT | REVIEW
    val id: String,
    val status: String,
    val content: String? = null,
    val rating: Int? = null,
    val author: Author? = null,
    val discussionId: String? = null,
    val venueId: String? = null,
)

@Serializable
data class Decision(val action: String, val note: String? = null, val moderatorId: String? = null, val decidedAt: String? = null)

@Serializable
data class QueuedReport(
    val id: String,
    val reason: String,
    val note: String? = null,
    val status: String,
    val createdAt: String,
    val reporter: Author,
    val target: ReportTarget,
    val decision: Decision? = null,
)

@Serializable
data class DecisionRequest(val action: String, val note: String? = null)

@Serializable
data class DecisionResult(val reportId: String, val status: String, val alsoResolvedReportIds: List<String> = emptyList())

// ---------- Admin ----------

@Serializable
data class CreateNewsRequest(
    val title: String,
    val publisher: String,
    val summary: String? = null,
    val body: String? = null,
    val sourceUrl: String? = null,
    val isOfficial: Boolean = false,
)

@Serializable
data class StatusRequest(val status: String)
