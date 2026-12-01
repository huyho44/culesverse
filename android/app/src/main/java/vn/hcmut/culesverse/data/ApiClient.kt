package vn.hcmut.culesverse.data

import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import vn.hcmut.culesverse.BuildConfig
import vn.hcmut.culesverse.data.remote.CulesApi
import vn.hcmut.culesverse.data.remote.ErrorBody
import vn.hcmut.culesverse.data.remote.RefreshRequest
import vn.hcmut.culesverse.data.remote.SessionResponse
import java.io.IOException
import java.util.concurrent.TimeUnit

val AppJson = Json {
    ignoreUnknownKeys = true // the backend may add fields (design-changes.md A-xx) without breaking the app
    coerceInputValues = true
    explicitNulls = true
}

/**
 * An API failure the UI can show. [code] is the backend error code (VALIDATION_FAILED, ALREADY_VOTED...),
 * or NETWORK when the server could not be reached. Screens switch on the code, never on the message.
 */
class ApiError(val code: String, override val message: String, val httpStatus: Int? = null) : Exception(message)

/** Turns any exception from a Retrofit call into an [ApiError] with a readable message. */
fun Throwable.toApiError(): ApiError = when (this) {
    is ApiError -> this
    is HttpException -> {
        val raw = response()?.errorBody()?.string()
        val body = raw?.let { runCatching { AppJson.decodeFromString<ErrorBody>(it) }.getOrNull() }
        val info = body?.error
        val detail = info?.details?.joinToString { "${it.field}: ${it.issue}" }
        ApiError(
            code = info?.code ?: "HTTP_${code()}",
            message = listOfNotNull(info?.message ?: "Server error (${code()})", detail).joinToString("\n"),
            httpStatus = code(),
        )
    }
    is IOException -> ApiError("NETWORK", "Cannot reach the server. Check the server address in Profile → Server settings.")
    else -> ApiError("UNKNOWN", message ?: toString())
}

/**
 * Builds Retrofit for the current base URL and keeps the access token fresh.
 *
 * Token strategy: the backend treats an expired token on a *public* route as a guest (no 401),
 * so waiting for 401 is not enough — personal fields like myVote would silently become null.
 * The interceptor therefore refreshes shortly *before* expiry, and also once after a 401 TOKEN_EXPIRED.
 */
class ApiClient(private val store: SessionStore) {

    private val jsonType = "application/json".toMediaType()
    private val refreshLock = Any()

    /** Plain client used only for /auth/refresh (no auth interceptor, avoids recursion). */
    private val bareClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .addInterceptor(AuthInterceptor())
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
            }
        }
        .build()

    @Volatile private var cached: Pair<String, CulesApi>? = null

    /** The API for the current server address; rebuilt when the address changes in Settings. */
    val api: CulesApi
        get() {
            val url = store.baseUrl.value
            cached?.let { (u, api) -> if (u == url) return api }
            val api = Retrofit.Builder()
                .baseUrl(url)
                .client(client)
                .addConverterFactory(AppJson.asConverterFactory(jsonType))
                .build()
                .create(CulesApi::class.java)
            cached = url to api
            return api
        }

    private inner class AuthInterceptor : Interceptor {
        override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
            val original = chain.request()
            if (original.url.encodedPath.contains("/auth/")) {
                // login / register / refresh need no token; logout does
                if (!original.url.encodedPath.endsWith("/auth/logout")) return chain.proceed(original)
            }

            var session = store.current
            if (session != null && session.accessExpiresAtMs - System.currentTimeMillis() < 30_000) {
                refresh(session.accessToken)
                session = store.current
            }
            val response = chain.proceed(original.withToken(session?.accessToken))

            if (response.code == 401 && session != null && response.peekBody(2048).string().contains("TOKEN_EXPIRED")) {
                response.close()
                refresh(session.accessToken)
                return chain.proceed(original.withToken(store.current?.accessToken))
            }
            return response
        }
    }

    private fun Request.withToken(token: String?): Request =
        if (token == null) this else newBuilder().header("Authorization", "Bearer $token").build()

    /**
     * POST /auth/refresh with the stored refresh token. Synchronized: when several requests find
     * the token expired at once, only the first refreshes (refresh tokens rotate and a reused one
     * revokes every session, so refreshing twice with the same token would sign the user out).
     */
    private fun refresh(staleAccessToken: String) = synchronized(refreshLock) {
        val session = store.current ?: return@synchronized
        if (session.accessToken != staleAccessToken) return@synchronized // someone else already refreshed
        val body = AppJson.encodeToString(RefreshRequest.serializer(), RefreshRequest(session.refreshToken))
        val request = Request.Builder()
            .url(store.baseUrl.value + "auth/refresh")
            .post(body.toRequestBody(jsonType))
            .build()
        try {
            bareClient.newCall(request).execute().use { res ->
                if (res.isSuccessful) {
                    store.save(AppJson.decodeFromString(SessionResponse.serializer(), res.body.string()))
                } else if (res.code == 401) {
                    store.clear() // refresh token expired or revoked: back to guest
                }
            }
        } catch (_: IOException) {
            // offline: keep the session, the request will fail with a network error
        }
    }
}
