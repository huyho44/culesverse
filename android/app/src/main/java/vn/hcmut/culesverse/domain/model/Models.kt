package vn.hcmut.culesverse.domain.model

import kotlinx.serialization.Serializable

/*
 * The app's data: what the screens show and what the repositories return.
 * Field names match the backend JSON exactly, so Retrofit can decode straight into these classes
 * (that is the only reason for @Serializable here: a pure-Kotlin annotation, no Android or Retrofit type).
 * A value the backend sends as null is "not supplied" (never 0): keep it nullable here.
 * Timestamps stay ISO 8601 strings and are formatted in ui/common/Format.kt.
 */

// ---------- Common ----------

/** Every list endpoint: { items, nextCursor } (cursor pagination, Section 5.2). */
@Serializable
data class Page<T>(val items: List<T> = emptyList(), val nextCursor: String? = null)

/** [avatarUrl]: a path on our server, or null when the user has no picture (A-18). */
@Serializable
data class Author(val id: String, val displayName: String, val avatarUrl: String? = null)

// ---------- Identity ----------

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

/** GET /me/summary (A-19). The last two are null for a role that does not do that work. */
@Serializable
data class ProfileSummary(
    val watchPartyCount: Int = 0,
    val reviewCount: Int = 0,
    val quizCount: Int = 0,
    val pendingReports: Int? = null, // moderators
    val newsDrafts: Int? = null, // administrators
)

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

/** GET /club. Everything after summary comes from the daily club sync and is null until it ran (A-11). */
@Serializable
data class ClubProfile(
    val name: String,
    val foundedYear: Int? = null,
    val stadium: String? = null,
    val summary: String? = null,
    val logoUrl: String? = null,
    val stadiumCity: String? = null,
    val stadiumCapacity: Int? = null,
    val stadiumImageUrl: String? = null,
    val coach: Coach? = null,
    val syncedAt: String? = null,
)

@Serializable
data class Coach(
    val name: String,
    val photoUrl: String? = null,
    val nationality: String? = null,
    val birthDate: String? = null, // YYYY-MM-DD
    val since: String? = null, // YYYY-MM-DD, start of the current spell at the club
)

/** GET /club/squad: the whole squad, players per position and the season leaders, in one response. */
@Serializable
data class Squad(
    val season: Int,
    val syncedAt: String? = null,
    val positions: List<PositionCount> = emptyList(),
    val players: List<SquadPlayer> = emptyList(),
    /** goals, assists, appearances, minutes, rating -> top 5, highest first. */
    val leaders: Map<String, List<Leader>> = emptyMap(),
)

@Serializable
data class PositionCount(val position: String, val count: Int)

/** Season totals over all competitions; null = the provider gave no number (shown as "–", never 0). */
@Serializable
data class SquadPlayer(
    val id: String,
    val name: String,
    val shirtNumber: Int? = null,
    val position: String? = null, // GOALKEEPER, DEFENDER, MIDFIELDER, ATTACKER
    val photoUrl: String? = null,
    val nationality: String? = null,
    val age: Int? = null,
    val injured: Boolean = false,
    val appearances: Int? = null,
    val goals: Int? = null,
    val assists: Int? = null,
    val rating: Double? = null,
)

@Serializable
data class Leader(val playerId: String, val name: String, val photoUrl: String? = null, val value: Double)

@Serializable
data class SeasonNumbers(
    val appearances: Int? = null,
    val starts: Int? = null,
    val minutes: Int? = null,
    val goals: Int? = null,
    val assists: Int? = null,
    val yellowCards: Int? = null,
    val redCards: Int? = null,
    val rating: Double? = null,
)

@Serializable
data class CompetitionNumbers(
    val competitionName: String,
    val competitionLogoUrl: String? = null,
    val appearances: Int? = null,
    val starts: Int? = null,
    val minutes: Int? = null,
    val goals: Int? = null,
    val assists: Int? = null,
    val yellowCards: Int? = null,
    val redCards: Int? = null,
    val rating: Double? = null,
)

/** GET /club/players/{id} */
@Serializable
data class PlayerDetail(
    val id: String,
    val name: String,
    val fullName: String? = null,
    val shirtNumber: Int? = null,
    val position: String? = null,
    val nationality: String? = null,
    val birthDate: String? = null,
    val age: Int? = null,
    val birthPlace: String? = null,
    val heightCm: Int? = null,
    val weightKg: Int? = null,
    val photoUrl: String? = null,
    val injured: Boolean = false,
    val inSquad: Boolean = true,
    val season: Int,
    val totals: SeasonNumbers = SeasonNumbers(),
    val competitions: List<CompetitionNumbers> = emptyList(),
)

/** GET /club/transfers: one move, seen from Barça (IN = arrival, OUT = departure). */
@Serializable
data class Transfer(
    val id: String,
    val playerName: String,
    val playerPhotoUrl: String? = null,
    val date: String, // YYYY-MM-DD
    val type: String? = null, // "Loan", "Free", "€ 20M"... null = unknown
    val direction: String, // IN or OUT
    val otherTeamName: String? = null,
    val otherTeamLogoUrl: String? = null,
)

/** POST /admin/sync/club */
@Serializable
data class ClubSyncResult(
    val coach: String? = null,
    val players: Int,
    val inSquad: Int,
    val statRows: Int,
    val newTransfers: Int,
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
    val status: String? = null, // only in admin lists
)

@Serializable
data class Story(
    val id: String,
    val title: String,
    val body: String,
    val imageUrl: String? = null,
    val publishDate: String,
)

/**
 * FR-22 with change log A-13: today's quiz, drawn from the question bank, the same for everyone.
 * [myAttempt] (with the answers) only once the signed-in user has taken it.
 */
@Serializable
data class DailyQuiz(
    val id: String,
    val quizDate: String,
    val questions: List<QuizQuestion>,
    val myAttempt: MyAttempt? = null,
)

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
data class CompetitionRef(val id: String, val name: String, val season: Int? = null, val logoUrl: String? = null)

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
    // D-05 live clock: HALF_TIME, FULL_TIME, AFTER_PENALTIES... (null before kick-off),
    // the minute while live, and the shoot-out score of a match decided on penalties
    val phase: String? = null,
    val liveMinute: LiveMinute? = null,
    val penalties: Score? = null,
    // match lists and details: published videos (A-16)
    val highlightCount: Int = 0,
    // detail only (GET /matches/{id})
    val stadium: String? = null,
    val goals: MatchGoals? = null,
    val discussionId: String? = null,
    val watchPartyCount: Int = 0,
    // A-13 (match card of a poll or a discussion): the club's stadium photo when the match is
    // played there; null = draw the club-colour stripes
    val backgroundUrl: String? = null,
)

/** "67'" = elapsed 67; "45+2'" = elapsed 45, extra 2 (stoppage time). */
@Serializable
data class LiveMinute(val elapsed: Int, val extra: Int? = null)

/** A scorer in the match header: GOAL, PENALTY_GOAL or OWN_GOAL (listed under the team it counts for). */
@Serializable
data class GoalLine(val playerName: String? = null, val minute: Int, val extraMinute: Int? = null, val type: String)

@Serializable
data class MatchGoals(val home: List<GoalLine> = emptyList(), val away: List<GoalLine> = emptyList())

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
data class LineupPlayer(
    val playerName: String,
    val shirtNumber: Int? = null,
    val position: String? = null,
    val photoUrl: String? = null,
    /** A starter's place on the pitch, "row:column" (row 1 = goalkeeper, column 1 = the team's left); null for substitutes. */
    val grid: String? = null,
)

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

/** H2H tab (change log D-05): earlier meetings of the two clubs. */
@Serializable
data class HeadToHead(
    val matchId: String,
    val available: Boolean,
    val summary: H2hSummary = H2hSummary(),
    val meetings: List<Meeting> = emptyList(),
)

/** Seen from this match's home team: its wins, the draws, the away team's wins. */
@Serializable
data class H2hSummary(val played: Int = 0, val homeWins: Int = 0, val draws: Int = 0, val awayWins: Int = 0)

@Serializable
data class MeetingCompetition(val name: String, val logoUrl: String? = null)

@Serializable
data class Meeting(
    val id: String,
    val kickoffAt: String,
    val competition: MeetingCompetition,
    val season: String? = null,
    val homeTeam: Team,
    val awayTeam: Team,
    val score: Score,
    val penalties: Score? = null,
)

// ---------- Venue ----------

@Serializable
data class NextScreening(val watchPartyId: String, val matchId: String, val startsAt: String)

@Serializable
data class VenueSummary(
    val id: String,
    val name: String,
    val area: String? = null,
    val imageUrl: String? = null, // null = draw the club-colour stripes (A-14)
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

/** One of the user's own reviews on the Profile tab (A-19). status: VISIBLE, or HIDDEN by a moderator. */
@Serializable
data class MyVenueReview(
    val id: String,
    val rating: Int,
    val content: String? = null,
    val status: String,
    val createdAt: String,
    val venue: PartyVenue,
)

/** How many visible reviews gave this many stars (A-14). */
@Serializable
data class RatingCount(val rating: Int, val count: Int)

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
    val ratingCounts: List<RatingCount> = emptyList(), // 5 stars first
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
data class PartyVenue(
    val id: String,
    val name: String,
    val address: String? = null,
    val city: String,
    val area: String? = null,
    val imageUrl: String? = null, // list only (A-14)
    val latitude: Double? = null, // detail only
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
    // A-13: newest visible comment, and the match of a match thread (teams, crests, score...)
    val lastCommentAt: String? = null,
    val latestComment: LatestComment? = null,
    val match: MatchSummary? = null,
)

@Serializable
data class LatestComment(val authorName: String, val excerpt: String, val createdAt: String)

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
data class PollOption(val id: String, val label: String, val voteCount: Int? = null)

@Serializable
data class Poll(
    val id: String,
    val question: String,
    val status: String, // OPEN | CLOSED
    val closesAt: String? = null,
    // A-13: MANUAL (an administrator) | MATCH_PREDICTION | MATCH_MOTM (opened by the server)
    val kind: String = "MANUAL",
    val matchId: String? = null,
    val match: MatchSummary? = null,
    val createdAt: String,
    val myVote: String? = null,
    val resultsVisible: Boolean,
    val totalVotes: Int? = null,
    val options: List<PollOption>,
)

// ---------- Moderation ----------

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
data class DecisionResult(val reportId: String, val status: String, val alsoResolvedReportIds: List<String> = emptyList())

// ---------- Admin ----------

/** The fields of a news article an administrator writes or edits (a new one is saved as a DRAFT first, FR-25). */
data class NewsDraft(
    val title: String,
    val publisher: String,
    val summary: String? = null,
    val body: String? = null,
    val sourceUrl: String? = null,
    val isOfficial: Boolean = false,
    /** https link to the article's picture, shown on the news card. */
    val thumbnailUrl: String? = null,
    /**
     * ISO 8601 time fans see the article from. null for a new article = the moment it is published.
     * A time in the future schedules it: published, but hidden until then.
     */
    val publishedAt: String? = null,
)

/**
 * The history form of an administrator (FR-25). [category]: MILESTONE | TROPHY | LEGEND.
 * [eventDate]: "YYYY-MM-DD"; [periodLabel]: "1973–1978", for entries without one exact day.
 */
data class HistoryDraft(
    val category: String,
    val title: String,
    val description: String,
    val source: String,
    val periodLabel: String? = null,
    val eventDate: String? = null,
    val imageUrl: String? = null,
)

/** A highlight as administrators see it: any status, with its match (FR-25). Answers to POST and PATCH have no [match]. */
@Serializable
data class AdminHighlight(
    val id: String,
    val matchId: String,
    val title: String,
    val description: String? = null,
    val sourceName: String,
    val videoUrl: String,
    val playableInApp: Boolean = false,
    val thumbnailUrl: String? = null,
    val durationSec: Int? = null,
    val status: String, // DRAFT | PUBLISHED | WITHDRAWN
    val publishedAt: String? = null,
    val match: AdminPartyMatch? = null,
)

/** The highlight form of an administrator. [playableInApp]: only a YouTube video can play inside the app. */
data class HighlightDraft(
    val matchId: String,
    val title: String,
    val description: String?,
    val sourceName: String,
    val videoUrl: String,
    val playableInApp: Boolean,
    val thumbnailUrl: String?,
    val durationSec: Int?,
)

/** Answer of POST /admin/news-import: how many new articles each source gave. */
@Serializable
data class NewsImportResult(
    val created: Int,
    val status: String, // DRAFT or PUBLISHED
    val sources: List<NewsImportSource> = emptyList(),
)

@Serializable
data class NewsImportSource(val publisher: String, val found: Int, val created: Int, val error: String? = null)

/** A venue as administrators see it: any status, drafts included (FR-26). */
@Serializable
data class AdminVenue(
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
    val status: String, // DRAFT | PUBLISHED | WITHDRAWN
    val reviewCount: Int = 0,
    val createdAt: String,
)

/** The venue form of an administrator: a new venue (saved as a DRAFT first) or the new values of an existing one. */
data class VenueDraft(
    val name: String,
    val address: String,
    val city: String,
    val area: String?,
    val latitude: Double,
    val longitude: Double,
    val phone: String?,
    val description: String?,
)

/** What the venue form does with the photo, which is sent separately from the other fields (A-15). */
sealed interface PhotoChange {
    data object Keep : PhotoChange
    data object Remove : PhotoChange

    /** [uri]: the picture chosen in the phone's photo picker. */
    data class Upload(val uri: String) : PhotoChange
}

/** A point on the map found for an address. [exact] is false when only the district or city was recognised. */
data class MapPlace(val latitude: Double, val longitude: Double, val label: String, val exact: Boolean)

@Serializable
data class TeamName(val name: String)

@Serializable
data class AdminPartyMatch(val id: String, val kickoffAt: String, val homeTeam: TeamName, val awayTeam: TeamName)

@Serializable
data class AdminPartyVenue(val id: String, val name: String, val city: String, val status: String)

/** A watch party as administrators see it. [venue] and [match] are only sent in the list. */
@Serializable
data class AdminWatchParty(
    val id: String,
    val title: String,
    val startsAt: String,
    val capacity: Int? = null,
    val attendeeCount: Int = 0,
    val status: String, // DRAFT | PUBLISHED | WITHDRAWN (withdrawn = "cancelled" for registered fans)
    val venue: AdminPartyVenue? = null,
    val match: AdminPartyMatch? = null,
)

/** A watch party an administrator is about to create. [startsAt]: ISO 8601 UTC, in the future. */
data class WatchPartyDraft(
    val venueId: String,
    val matchId: String,
    val title: String,
    val startsAt: String,
    val organizerName: String?,
    val capacity: Int?,
)

/** A story as administrators see it: any status, future days included (FR-27). [publishDate]: "YYYY-MM-DD". */
@Serializable
data class AdminStory(
    val id: String,
    val title: String,
    val body: String,
    val imageUrl: String? = null,
    val publishDate: String,
    val status: String, // DRAFT | PUBLISHED | WITHDRAWN
)

/** The story form of an administrator. The story becomes "today's story" on [publishDate] (Vietnam date). */
data class StoryDraft(
    val title: String,
    val body: String,
    val imageUrl: String?,
    val publishDate: String,
)

@Serializable
data class AdminPollOption(val id: String, val label: String, val voteCount: Int = 0)

/** A poll as administrators see it: drafts included, vote counts always shown (FR-27). */
@Serializable
data class AdminPoll(
    val id: String,
    val question: String,
    val status: String, // DRAFT | OPEN | CLOSED (an OPEN poll past closesAt is CLOSED)
    val closesAt: String? = null,
    val kind: String = "MANUAL", // MANUAL | MATCH_PREDICTION | MATCH_MOTM (opened by the server)
    val matchId: String? = null,
    val createdAt: String,
    val options: List<AdminPollOption> = emptyList(),
)

/** The poll form. [closesAt]: ISO 8601 UTC in the future, or null for a poll closed by hand. */
data class PollDraft(
    val question: String,
    val options: List<String>,
    val closesAt: String?,
    val matchId: String? = null,
)

/** Answer of POST /admin/polls/auto (A-13). */
@Serializable
data class AutoPollResult(val predictionsOpened: Int = 0, val predictionsUpdated: Int = 0, val motmOpened: Int = 0)

@Serializable
data class BankOption(val id: String? = null, val label: String, val isCorrect: Boolean)

/** A question of the daily quiz bank, with its correct answer (A-13). [lastUsedOn]: "YYYY-MM-DD" or null. */
@Serializable
data class BankQuestion(
    val id: String,
    val prompt: String,
    val explanation: String? = null,
    val topic: String? = null,
    val difficulty: String, // EASY | MEDIUM | HARD
    val isActive: Boolean = true,
    val lastUsedOn: String? = null,
    val createdAt: String,
    val options: List<BankOption> = emptyList(),
)

/** The quiz question form: 2-6 options, exactly one correct (FR-27). */
data class BankQuestionDraft(
    val prompt: String,
    val explanation: String?,
    val topic: String?,
    val difficulty: String,
    val options: List<BankOption>,
)

// ---------- Administration across modules (A-21) ----------

/** An account as administrators see it (never the password). */
@Serializable
data class ManagedUser(
    val id: String,
    val email: String,
    val displayName: String,
    val avatarUrl: String? = null,
    val role: String, // USER | MODERATOR | ADMIN
    val status: String, // ACTIVE | SUSPENDED
    val createdAt: String,
)

@Serializable
data class AuditActor(val id: String, val displayName: String, val role: String)

/** One line of the audit log: who did what to which item, and when. */
@Serializable
data class AuditEntry(
    val id: String,
    val area: String, // ADMIN | MODERATION
    val action: String, // CREATE, UPDATE, PUBLISHED, WITHDRAWN, HIDE, SUSPENDED, ROLE_ADMIN, SYNC_FIXTURES...
    val targetType: String,
    val targetId: String? = null,
    val summary: String? = null,
    val createdAt: String,
    val actor: AuditActor,
)

@Serializable
data class DashNews(val drafts: Int = 0, val scheduled: Int = 0)

@Serializable
data class DashStories(val drafts: Int = 0, val upcoming: Int = 0, val shownToday: String? = null)

@Serializable
data class DashDrafts(val drafts: Int = 0)

@Serializable
data class DashHighlights(val drafts: Int = 0, val matchesWithoutVideo: Int = 0)

@Serializable
data class DashVenues(val drafts: Int = 0, val upcomingWatchParties: Int = 0)

@Serializable
data class DashPolls(val drafts: Int = 0, val open: Int = 0)

@Serializable
data class DashQuiz(val active: Map<String, Int> = emptyMap(), val inactive: Int = 0)

@Serializable
data class DashUsers(val total: Int = 0, val suspended: Int = 0, val moderators: Int = 0, val admins: Int = 0)

@Serializable
data class DashSync(val matchesSyncedAt: String? = null, val clubSyncedAt: String? = null)

/** GET /admin/dashboard: the work waiting in every part of the administration. */
@Serializable
data class AdminDashboard(
    val news: DashNews = DashNews(),
    val stories: DashStories = DashStories(),
    val history: DashDrafts = DashDrafts(),
    val highlights: DashHighlights = DashHighlights(),
    val venues: DashVenues = DashVenues(),
    val polls: DashPolls = DashPolls(),
    val quiz: DashQuiz = DashQuiz(),
    val users: DashUsers = DashUsers(),
    val pendingReports: Int = 0,
    val sync: DashSync = DashSync(),
    val recentActivity: List<AuditEntry> = emptyList(),
)
