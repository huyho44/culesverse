package vn.hcmut.culesverse.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import vn.hcmut.culesverse.BuildConfig
import vn.hcmut.culesverse.data.remote.SessionResponse
import vn.hcmut.culesverse.domain.model.Session

private val Context.dataStore by preferencesDataStore(name = "session")

/**
 * The server to use when the app starts. Only debug builds can change it (Profile → Server settings).
 * A release build always talks to the deployed server, also when an older version saved another
 * address: a fake server would otherwise receive the email, password and tokens (NFR-05).
 */
internal fun startBaseUrl(saved: String?, default: String, debug: Boolean): String =
    if (debug && saved != null) saved else default

/** What is encrypted and written to disk: the whole session as one JSON text (report 5.1.4). */
@Serializable
private data class StoredSession(
    val userId: String,
    val displayName: String,
    val role: String,
    val accessToken: String,
    val refreshToken: String,
    val accessExpiresAtMs: Long,
)

private fun Session.toStored() = StoredSession(userId, displayName, role, accessToken, refreshToken, accessExpiresAtMs)
private fun StoredSession.toSession() = Session(userId, displayName, role, accessToken, refreshToken, accessExpiresAtMs)

/**
 * Keeps the session and the server address on disk (DataStore) and in memory (StateFlow).
 * OkHttp interceptors read [current] synchronously, so the in-memory copy is the source of truth
 * and every change is written through to disk.
 *
 * NFR-05: the session (tokens, user id, role) is stored only encrypted with a key kept in the Android
 * Keystore ([KeystoreCipher]); the file on disk holds Base64 ciphertext. The server address is not
 * secret and stays plain. Nothing here is logged.
 */
class SessionStore(
    private val context: Context,
    private val scope: CoroutineScope,
    private val cipher: KeystoreCipher = KeystoreCipher(),
) {

    private object Keys {
        val baseUrl = stringPreferencesKey("base_url")
        val session = stringPreferencesKey("session_encrypted")

        /** Plain-text keys written by versions before NFR-05: read once, then deleted. */
        val legacy = listOf("user_id", "display_name", "role", "access_token", "refresh_token").map { stringPreferencesKey(it) }
        val legacyExpiresAt = longPreferencesKey("access_expires_at")
    }

    private val _session = MutableStateFlow<Session?>(null)
    val session: StateFlow<Session?> = _session.asStateFlow()

    private val _baseUrl = MutableStateFlow(BuildConfig.DEFAULT_BASE_URL)
    val baseUrl: StateFlow<String> = _baseUrl.asStateFlow()

    val current: Session? get() = _session.value

    /** Writes run one at a time, so a sign-out right after a sign-in cannot be overtaken by the older write. */
    private val writeLock = Mutex()

    init {
        // Read once at start-up, before the first request (a few bytes, fast enough to block on).
        runBlocking {
            val p = context.dataStore.data.first()
            _baseUrl.value = startBaseUrl(saved = p[Keys.baseUrl], default = BuildConfig.DEFAULT_BASE_URL, debug = BuildConfig.DEBUG)
            _session.value = p[Keys.session]?.let(::decode) ?: legacySession(p)
        }
        // Re-write: encrypts a session found in the old plain format and deletes those keys;
        // also removes an encrypted value that can no longer be decrypted (the user is a guest again).
        persist()
    }

    fun save(response: SessionResponse) {
        _session.value = Session(
            userId = response.user.id,
            displayName = response.user.displayName,
            role = response.user.role,
            accessToken = response.accessToken,
            refreshToken = response.refreshToken,
            accessExpiresAtMs = System.currentTimeMillis() + response.accessTokenExpiresIn * 1000,
        )
        persist()
    }

    /** Sign-out (or a refresh token the server no longer accepts): forget the session in memory and on disk. */
    fun clear() {
        _session.value = null
        persist()
    }

    fun setBaseUrl(url: String) {
        val normalized = url.trim().let { if (it.endsWith("/")) it else "$it/" }
        _baseUrl.value = normalized
        scope.launch { writeLock.withLock { context.dataStore.edit { it[Keys.baseUrl] = normalized } } }
    }

    /** Writes the *current* session (read inside the lock), so the last change always wins. */
    private fun persist() {
        scope.launch {
            writeLock.withLock {
                val s = _session.value
                context.dataStore.edit { p ->
                    if (s == null) p.remove(Keys.session) else p[Keys.session] = encode(s)
                    p.removeLegacy()
                }
            }
        }
    }

    private fun encode(s: Session): String = cipher.encrypt(AppJson.encodeToString(StoredSession.serializer(), s.toStored()))

    private fun decode(stored: String): Session? = cipher.decrypt(stored)
        ?.let { runCatching { AppJson.decodeFromString(StoredSession.serializer(), it) }.getOrNull() }
        ?.toSession()

    private fun legacySession(p: Preferences): Session? {
        val (userId, displayName, role, access, refresh) = Keys.legacy.map { p[it] }
        if (access == null || refresh == null) return null
        return Session(userId.orEmpty(), displayName.orEmpty(), role ?: "USER", access, refresh, p[Keys.legacyExpiresAt] ?: 0L)
    }

    private fun MutablePreferences.removeLegacy() {
        Keys.legacy.forEach { remove(it) }
        remove(Keys.legacyExpiresAt)
    }
}
