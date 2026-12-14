package vn.hcmut.culesverse.data.remote

import kotlinx.serialization.json.JsonObject
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import vn.hcmut.culesverse.domain.model.*

/** Endpoints of the backend controllers (backend/src, *.controller.ts), relative to the base URL ".../api/v1/". */
interface CulesApi {

    // ----- Identity (FR-15, FR-16) -----
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): SessionResponse

    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): UserProfile

    @POST("auth/logout")
    suspend fun logout(@Body body: RefreshRequest): Response<Unit>

    @GET("me")
    suspend fun me(): UserProfile

    @PATCH("me")
    suspend fun updateMe(@Body body: UpdateProfileRequest): UserProfile

    // Profile tab (design-changes.md A-18, A-19)
    @GET("me/summary")
    suspend fun profileSummary(): ProfileSummary

    @Multipart
    @PUT("me/avatar")
    suspend fun uploadAvatar(@Part photo: MultipartBody.Part): UserProfile

    @DELETE("me/avatar")
    suspend fun removeAvatar(): Response<Unit>

    @GET("me/watch-parties")
    suspend fun myWatchParties(@Query("period") period: String, @Query("cursor") cursor: String? = null): Page<WatchParty>

    @GET("me/reviews")
    suspend fun myReviews(@Query("cursor") cursor: String? = null): Page<MyVenueReview>

    // ----- Content (FR-01..03, FR-22) -----
    @GET("news")
    suspend fun news(@Query("cursor") cursor: String? = null, @Query("limit") limit: Int = 20): Page<NewsItem>

    @GET("news/{id}")
    suspend fun newsItem(@Path("id") id: String): NewsItem

    @GET("club")
    suspend fun club(): ClubProfile

    // Club information (design-changes.md A-11): squad, players, transfers from the daily club sync
    @GET("club/squad")
    suspend fun squad(): Squad

    @GET("club/players/{id}")
    suspend fun player(@Path("id") id: String): PlayerDetail

    @GET("club/transfers")
    suspend fun transfers(
        @Query("direction") direction: String? = null, // IN | OUT | null = both
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int = 20,
    ): Page<Transfer>

    @GET("history")
    suspend fun history(@Query("category") category: String? = null): Page<HistoryEntry>

    @GET("stories/today")
    suspend fun todayStory(): Story

    @GET("stories/{id}")
    suspend fun story(@Path("id") id: String): Story

    @GET("quizzes/today")
    suspend fun todayQuiz(): DailyQuiz

    @POST("quizzes/{quizId}/attempts")
    suspend fun submitQuiz(@Path("quizId") quizId: String, @Body body: QuizAttemptRequest): QuizAttemptResult

    // ----- Match (FR-04..09) -----
    @GET("matches")
    suspend fun matches(
        @Query("status") status: String, // upcoming | live | completed
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int = 20,
    ): Page<MatchSummary>

    @GET("matches/{id}")
    suspend fun match(@Path("id") id: String): MatchSummary

    @GET("matches/{id}/statistics")
    suspend fun statistics(@Path("id") id: String): MatchStatistics

    @GET("matches/{id}/events")
    suspend fun events(@Path("id") id: String): MatchEvents

    @GET("matches/{id}/lineups")
    suspend fun lineups(@Path("id") id: String): MatchLineups

    @GET("matches/{id}/highlights")
    suspend fun highlights(@Path("id") id: String): Page<Highlight>

    @GET("matches/{id}/h2h")
    suspend fun headToHead(@Path("id") id: String): HeadToHead

    @GET("competitions/{id}/standings")
    suspend fun standings(@Path("id") competitionId: String): Standings

    // ----- Venues & watch parties (FR-10..14) -----
    @GET("venues")
    suspend fun venues(
        @Query("city") city: String,
        @Query("matchId") matchId: String? = null,
        @Query("limit") limit: Int = 50,
    ): Page<VenueSummary>

    @GET("venues/{id}")
    suspend fun venue(@Path("id") id: String): VenueDetail

    @GET("venues/{id}/reviews")
    suspend fun reviews(@Path("id") venueId: String, @Query("cursor") cursor: String? = null): Page<Review>

    @POST("venues/{id}/reviews")
    suspend fun createReview(@Path("id") venueId: String, @Body body: ReviewRequest): Review

    @PATCH("reviews/{id}")
    suspend fun updateReview(@Path("id") reviewId: String, @Body body: ReviewRequest): Review

    @GET("watch-parties")
    suspend fun watchParties(
        @Query("matchId") matchId: String? = null,
        @Query("city") city: String? = null,
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int = 50,
    ): Page<WatchParty>

    @GET("watch-parties/{id}")
    suspend fun watchParty(@Path("id") id: String): WatchParty

    @PUT("watch-parties/{id}/attendance")
    suspend fun attend(@Path("id") id: String): AttendanceState

    @DELETE("watch-parties/{id}/attendance")
    suspend fun cancelAttendance(@Path("id") id: String): AttendanceState

    // ----- Community (FR-17..22) -----
    @GET("discussions")
    suspend fun discussions(
        @Query("type") type: String = "TOPIC",
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int = 20,
    ): Page<Discussion>

    @GET("discussions/{id}/comments")
    suspend fun comments(@Path("id") discussionId: String, @Query("cursor") cursor: String? = null): CommentPage

    @POST("discussions/{id}/comments")
    suspend fun postComment(@Path("id") discussionId: String, @Body body: CreateCommentRequest): Comment

    @DELETE("comments/{id}")
    suspend fun deleteComment(@Path("id") commentId: String): Response<Unit>

    @GET("polls")
    suspend fun polls(@Query("status") status: String? = null, @Query("cursor") cursor: String? = null): Page<Poll>

    @POST("polls/{id}/votes")
    suspend fun vote(@Path("id") pollId: String, @Body body: VoteRequest): Poll

    // ----- Moderation (FR-23, FR-24) -----
    @POST("reports")
    suspend fun report(@Body body: CreateReportRequest): ReportCreated

    @GET("moderation/reports")
    suspend fun reportQueue(@Query("status") status: String = "PENDING", @Query("cursor") cursor: String? = null): Page<QueuedReport>

    @DELETE("moderation/users/{id}/avatar")
    suspend fun removeUserAvatar(@Path("id") userId: String): Response<Unit>

    @POST("moderation/reports/{id}/decision")
    suspend fun decide(@Path("id") reportId: String, @Body body: DecisionRequest): DecisionResult

    // ----- Admin (FR-25, FR-26) -----
    @GET("admin/news")
    suspend fun adminNews(@Query("status") status: String? = null, @Query("cursor") cursor: String? = null): Page<NewsItem>

    @POST("admin/news")
    suspend fun createNews(@Body body: NewsRequest): NewsItem

    @PATCH("admin/news/{id}")
    suspend fun setNewsStatus(@Path("id") id: String, @Body body: StatusRequest): NewsItem

    @PATCH("admin/news/{id}")
    suspend fun updateNews(@Path("id") id: String, @Body body: NewsRequest): NewsItem

    @POST("admin/news-import")
    suspend fun importNews(): NewsImportResult

    @GET("admin/history")
    suspend fun adminHistory(@Query("status") status: String? = null, @Query("cursor") cursor: String? = null): Page<HistoryEntry>

    @POST("admin/history")
    suspend fun createHistory(@Body body: HistoryRequest): HistoryEntry

    @PATCH("admin/history/{id}")
    suspend fun updateHistory(@Path("id") id: String, @Body body: HistoryRequest): HistoryEntry

    @PATCH("admin/history/{id}")
    suspend fun setHistoryStatus(@Path("id") id: String, @Body body: StatusRequest): HistoryEntry

    @GET("admin/highlights")
    suspend fun adminHighlights(@Query("status") status: String? = null, @Query("cursor") cursor: String? = null): Page<AdminHighlight>

    @POST("admin/highlights")
    suspend fun createHighlight(@Body body: HighlightRequest): AdminHighlight

    @PATCH("admin/highlights/{id}")
    suspend fun updateHighlight(@Path("id") id: String, @Body body: HighlightRequest): AdminHighlight

    @PATCH("admin/highlights/{id}")
    suspend fun setHighlightStatus(@Path("id") id: String, @Body body: StatusRequest): AdminHighlight

    @POST("admin/sync/club")
    suspend fun syncClub(): ClubSyncResult

    @GET("admin/venues")
    suspend fun adminVenues(@Query("status") status: String? = null, @Query("limit") limit: Int = 50): Page<AdminVenue>

    @POST("admin/venues")
    suspend fun createVenue(@Body body: VenueRequest): AdminVenue

    @PATCH("admin/venues/{id}")
    suspend fun updateVenue(@Path("id") id: String, @Body body: VenueRequest): AdminVenue

    @Multipart
    @PUT("admin/venues/{id}/photo")
    suspend fun uploadVenuePhoto(@Path("id") id: String, @Part photo: MultipartBody.Part): Response<Unit>

    @DELETE("admin/venues/{id}/photo")
    suspend fun removeVenuePhoto(@Path("id") id: String): Response<Unit>

    @PATCH("admin/venues/{id}")
    suspend fun setVenueStatus(@Path("id") id: String, @Body body: StatusRequest): AdminVenue

    @GET("admin/watch-parties")
    suspend fun adminWatchParties(@Query("status") status: String? = null, @Query("limit") limit: Int = 50): Page<AdminWatchParty>

    @POST("admin/watch-parties")
    suspend fun createWatchParty(@Body body: CreateWatchPartyRequest): AdminWatchParty

    @PATCH("admin/watch-parties/{id}")
    suspend fun setWatchPartyStatus(@Path("id") id: String, @Body body: StatusRequest): AdminWatchParty

    // ----- Admin (FR-27): stories, polls, the daily quiz bank (A-13) -----
    @GET("admin/stories")
    suspend fun adminStories(@Query("status") status: String? = null, @Query("cursor") cursor: String? = null): Page<AdminStory>

    @POST("admin/stories")
    suspend fun createStory(@Body body: StoryRequest): AdminStory

    @PATCH("admin/stories/{id}")
    suspend fun updateStory(@Path("id") id: String, @Body body: StoryRequest): AdminStory

    @PATCH("admin/stories/{id}")
    suspend fun setStoryStatus(@Path("id") id: String, @Body body: StatusRequest): AdminStory

    @GET("admin/polls")
    suspend fun adminPolls(@Query("status") status: String? = null, @Query("cursor") cursor: String? = null): Page<AdminPoll>

    @POST("admin/polls")
    suspend fun createPoll(@Body body: PollRequest): AdminPoll

    @PATCH("admin/polls/{id}")
    suspend fun updatePoll(@Path("id") id: String, @Body body: PollRequest): AdminPoll

    @PATCH("admin/polls/{id}")
    suspend fun updatePollText(@Path("id") id: String, @Body body: PollTextRequest): AdminPoll

    @PATCH("admin/polls/{id}")
    suspend fun setPollStatus(@Path("id") id: String, @Body body: StatusRequest): AdminPoll

    @POST("admin/polls/auto")
    suspend fun runAutoPolls(): AutoPollResult

    @GET("admin/quiz-questions")
    suspend fun adminQuizQuestions(
        @Query("difficulty") difficulty: String? = null,
        @Query("active") active: Boolean? = null,
        @Query("cursor") cursor: String? = null,
    ): Page<BankQuestion>

    @POST("admin/quiz-questions")
    suspend fun createQuizQuestion(@Body body: BankQuestionRequest): BankQuestion

    @PATCH("admin/quiz-questions/{id}")
    suspend fun updateQuizQuestion(@Path("id") id: String, @Body body: BankQuestionRequest): BankQuestion

    @PATCH("admin/quiz-questions/{id}")
    suspend fun setQuizQuestionActive(@Path("id") id: String, @Body body: ActiveRequest): BankQuestion

    // ----- Admin: run a sync or an import now (A-02, A-11, A-12, A-16). Each answers its own counts. -----
    @POST("admin/sync/{job}")
    suspend fun runSync(@Path("job") job: String): JsonObject

    @POST("admin/highlight-import")
    suspend fun importHighlights(): JsonObject

    // ----- Administration across modules (A-21) -----
    @GET("admin/dashboard")
    suspend fun adminDashboard(): AdminDashboard

    @GET("admin/users")
    suspend fun adminUsers(
        @Query("q") query: String? = null,
        @Query("role") role: String? = null,
        @Query("status") status: String? = null,
        @Query("cursor") cursor: String? = null,
    ): Page<ManagedUser>

    @PATCH("admin/users/{id}")
    suspend fun setUserRole(@Path("id") id: String, @Body body: RoleRequest): ManagedUser

    @PATCH("admin/users/{id}")
    suspend fun setUserStatus(@Path("id") id: String, @Body body: StatusRequest): ManagedUser

    @GET("admin/audit-log")
    suspend fun adminAuditLog(@Query("cursor") cursor: String? = null): Page<AuditEntry>

    @GET("moderation/audit-log")
    suspend fun moderationAuditLog(@Query("cursor") cursor: String? = null): Page<AuditEntry>
}
