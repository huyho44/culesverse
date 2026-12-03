package vn.hcmut.culesverse.data.repository

import kotlinx.coroutines.flow.StateFlow
import vn.hcmut.culesverse.data.ApiClient
import vn.hcmut.culesverse.data.SessionStore
import vn.hcmut.culesverse.data.remote.LoginRequest
import vn.hcmut.culesverse.data.remote.RefreshRequest
import vn.hcmut.culesverse.data.remote.RegisterRequest
import vn.hcmut.culesverse.data.remote.UpdateProfileRequest
import vn.hcmut.culesverse.domain.model.Session
import vn.hcmut.culesverse.domain.model.UserProfile
import vn.hcmut.culesverse.domain.repository.AuthRepository

class AuthRepositoryImpl(private val client: ApiClient, private val store: SessionStore) : AuthRepository {

    override val session: StateFlow<Session?> = store.session

    override suspend fun signIn(email: String, password: String): Result<Unit> =
        apiCall { client.api.login(LoginRequest(email.trim(), password)) }
            .map { store.save(it) }

    override suspend fun register(displayName: String, email: String, password: String): Result<Unit> {
        val created = apiCall { client.api.register(RegisterRequest(email.trim(), password, displayName.trim())) }
        created.exceptionOrNull()?.let { return Result.failure(it) } // e.g. 409 EMAIL_TAKEN: stop here
        return signIn(email, password)
    }

    override suspend fun signOut() {
        val current = store.current ?: return
        apiCall { client.api.logout(RefreshRequest(current.refreshToken)).orThrow() } // result ignored on purpose
        store.clear()
    }

    override suspend fun updateProfile(displayName: String?, city: String?): Result<UserProfile> =
        apiCall { client.api.updateMe(UpdateProfileRequest(displayName, city)) }
}
