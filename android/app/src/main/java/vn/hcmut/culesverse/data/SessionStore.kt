package vn.hcmut.culesverse.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import vn.hcmut.culesverse.BuildConfig
import vn.hcmut.culesverse.data.remote.SessionResponse

private val Context.dataStore by preferencesDataStore(name = "session")

/** The signed-in user as the app needs it. role: USER | MODERATOR | ADMIN. */
data class Session(
    val userId: String,
    val displayName: String,
    val role: String,
    val accessToken: String,
    val refreshToken: String,
    val accessExpiresAtMs: Long,
)

/**
 * Keeps the session and the server address on disk (DataStore) and in memory (StateFlow).
 * OkHttp interceptors read [current] synchronously, so the in-memory copy is the source of truth
 * and every change is written through to disk.
 */
class SessionStore(private val context: Context, private val scope: CoroutineScope) {

    private object Keys {
        val baseUrl = stringPreferencesKey("base_url")
        val userId = stringPreferencesKey("user_id")
        val displayName = stringPreferencesKey("display_name")
        val role = stringPreferencesKey("role")
        val access = stringPreferencesKey("access_token")
        val refresh = stringPreferencesKey("refresh_token")
        val expiresAt = longPreferencesKey("access_expires_at")
    }

    private val _session = MutableStateFlow<Session?>(null)
    val session: StateFlow<Session?> = _session.asStateFlow()

    private val _baseUrl = MutableStateFlow(BuildConfig.DEFAULT_BASE_URL)
    val baseUrl: StateFlow<String> = _baseUrl.asStateFlow()

    val current: Session? get() = _session.value

    init {
        // Read once at start-up, before the first request (a few bytes, fast enough to block on).
        runBlocking {
            val p = context.dataStore.data.first()
            p[Keys.baseUrl]?.let { _baseUrl.value = it }
            val access = p[Keys.access]
            val refresh = p[Keys.refresh]
            if (access != null && refresh != null) {
                _session.value = Session(
                    userId = p[Keys.userId].orEmpty(),
                    displayName = p[Keys.displayName].orEmpty(),
                    role = p[Keys.role] ?: "USER",
                    accessToken = access,
                    refreshToken = refresh,
                    accessExpiresAtMs = p[Keys.expiresAt] ?: 0L,
                )
            }
        }
    }

    fun save(response: SessionResponse) {
        val s = Session(
            userId = response.user.id,
            displayName = response.user.displayName,
            role = response.user.role,
            accessToken = response.accessToken,
            refreshToken = response.refreshToken,
            accessExpiresAtMs = System.currentTimeMillis() + response.accessTokenExpiresIn * 1000,
        )
        _session.value = s
        scope.launch {
            context.dataStore.edit {
                it[Keys.userId] = s.userId
                it[Keys.displayName] = s.displayName
                it[Keys.role] = s.role
                it[Keys.access] = s.accessToken
                it[Keys.refresh] = s.refreshToken
                it[Keys.expiresAt] = s.accessExpiresAtMs
            }
        }
    }

    fun clear() {
        _session.value = null
        scope.launch {
            context.dataStore.edit {
                listOf(Keys.userId, Keys.displayName, Keys.role, Keys.access, Keys.refresh).forEach { k -> it.remove(k) }
                it.remove(Keys.expiresAt)
            }
        }
    }

    fun setBaseUrl(url: String) {
        val normalized = url.trim().let { if (it.endsWith("/")) it else "$it/" }
        _baseUrl.value = normalized
        scope.launch { context.dataStore.edit { it[Keys.baseUrl] = normalized } }
    }
}
