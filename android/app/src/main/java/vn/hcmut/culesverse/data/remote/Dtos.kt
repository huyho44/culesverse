package vn.hcmut.culesverse.data.remote

import kotlinx.serialization.Serializable

/*
 * Transport objects: request bodies and envelopes that only the data layer needs.
 * The repositories build them from plain parameters, so the UI never sees them.
 * What the API returns lives in domain/model/Models.kt.
 */

// ---------- Common ----------

@Serializable
data class ErrorBody(val error: ErrorInfo? = null, val requestId: String? = null)

@Serializable
data class ErrorInfo(val code: String, val message: String, val details: List<ErrorDetail>? = null)

@Serializable
data class ErrorDetail(val field: String, val issue: String)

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
data class UpdateProfileRequest(val displayName: String, val city: String)

// ---------- Content ----------

@Serializable
data class QuizAnswer(val questionId: String, val optionId: String)

@Serializable
data class QuizAttemptRequest(val answers: List<QuizAnswer>)

// ---------- Venue ----------

@Serializable
data class ReviewRequest(val rating: Int, val content: String?)

// ---------- Community ----------

@Serializable
data class CreateCommentRequest(val clientRequestId: String, val content: String, val parentId: String? = null)

@Serializable
data class VoteRequest(val optionId: String)

// ---------- Moderation ----------

@Serializable
data class CreateReportRequest(val targetType: String, val targetId: String, val reason: String, val note: String? = null)

@Serializable
data class DecisionRequest(val action: String, val note: String? = null)

// ---------- Admin ----------

/**
 * Body of POST /admin/news (create) and PATCH /admin/news/{id} (edit). On PATCH every field is
 * sent, nulls included, so clearing a box in the form clears the field. That is why no field has
 * a default value here: kotlinx.serialization leaves out a field that equals its default.
 */
@Serializable
data class NewsRequest(
    val title: String,
    val publisher: String,
    val summary: String?,
    val body: String?,
    val sourceUrl: String?,
    val isOfficial: Boolean,
    val thumbnailUrl: String?,
    val publishedAt: String?,
)

/** Body of POST /admin/history and PATCH /admin/history/{id}; like [NewsRequest], PATCH sends every field, nulls included. */
@Serializable
data class HistoryRequest(
    val category: String,
    val title: String,
    val description: String,
    val source: String,
    val periodLabel: String?,
    val eventDate: String?,
    val imageUrl: String?,
)

/** Body of POST /admin/highlights and PATCH /admin/highlights/{id}; like [NewsRequest], PATCH sends every field, nulls included. */
@Serializable
data class HighlightRequest(
    val matchId: String,
    val title: String,
    val description: String?,
    val sourceName: String,
    val videoUrl: String,
    val playableInApp: Boolean,
    val thumbnailUrl: String?,
    val durationSec: Int?,
)

@Serializable
data class StatusRequest(val status: String)

/**
 * Body of POST /admin/venues and PATCH /admin/venues/{id}; like [NewsRequest], PATCH sends every field, nulls included.
 * The photo is not here: it has its own endpoints (A-15).
 */
@Serializable
data class VenueRequest(
    val name: String,
    val address: String,
    val city: String,
    val area: String?,
    val latitude: Double,
    val longitude: Double,
    val phone: String?,
    val description: String?,
)

@Serializable
data class CreateWatchPartyRequest(
    val venueId: String,
    val matchId: String,
    val title: String,
    val startsAt: String,
    val organizerName: String? = null,
    val capacity: Int? = null,
)

/** Body of POST /admin/stories and PATCH /admin/stories/{id}; like [NewsRequest], PATCH sends every field, nulls included. */
@Serializable
data class StoryRequest(
    val title: String,
    val body: String,
    val imageUrl: String?,
    val publishDate: String,
)

/** Body of POST /admin/polls, and of PATCH for a draft (options can only change while it is a draft). */
@Serializable
data class PollRequest(
    val question: String,
    val options: List<String>,
    val closesAt: String?,
    val matchId: String?,
)

/** PATCH /admin/polls/{id} of an open poll: its options carry votes, so they are not sent. */
@Serializable
data class PollTextRequest(val question: String, val closesAt: String?)

@Serializable
data class BankOptionRequest(val label: String, val isCorrect: Boolean)

/** Body of POST /admin/quiz-questions and PATCH /admin/quiz-questions/{id} (options replace the whole set). */
@Serializable
data class BankQuestionRequest(
    val prompt: String,
    val explanation: String?,
    val topic: String?,
    val difficulty: String,
    val options: List<BankOptionRequest>,
)

/** PATCH /admin/quiz-questions/{id} {"isActive": false} takes a question out of the daily pick. */
@Serializable
data class ActiveRequest(val isActive: Boolean)

/** PATCH /admin/users/{id} {"role"}; the status is sent alone with [StatusRequest] (null is refused). */
@Serializable
data class RoleRequest(val role: String)
