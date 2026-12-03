package vn.hcmut.culesverse.domain.repository

import kotlinx.coroutines.flow.StateFlow
import vn.hcmut.culesverse.domain.model.Session
import vn.hcmut.culesverse.domain.model.UserProfile

/** FR-15/16: who is signed in, and the actions that change it. */
interface AuthRepository {
    /** The signed-in user, or null for a guest. Screens collect it to recompose on sign in / sign out. */
    val session: StateFlow<Session?>

    /** On success the new session is stored and published through [session]. */
    suspend fun signIn(email: String, password: String): Result<Unit>

    /** Creates the account, then signs in with the same credentials. */
    suspend fun register(displayName: String, email: String, password: String): Result<Unit>

    /** Revokes the refresh token on the server when possible; always signs out locally (works offline). */
    suspend fun signOut()

    /** PATCH /me: only non-null fields are changed. */
    suspend fun updateProfile(displayName: String?, city: String?): Result<UserProfile>
}
