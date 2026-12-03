package vn.hcmut.culesverse.domain.model

/** The signed-in user as the app needs it. role: USER | MODERATOR | ADMIN. */
data class Session(
    val userId: String,
    val displayName: String,
    val role: String,
    val accessToken: String,
    val refreshToken: String,
    val accessExpiresAtMs: Long,
)
