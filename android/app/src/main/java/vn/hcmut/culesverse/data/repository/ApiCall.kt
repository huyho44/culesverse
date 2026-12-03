package vn.hcmut.culesverse.data.repository

import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import retrofit2.Response
import vn.hcmut.culesverse.data.toApiError

/**
 * Runs one Retrofit call and returns its value, or a failure that is always an ApiError
 * (backend error code, NETWORK or UNKNOWN). Every repository method goes through here,
 * so the layers above never see Retrofit or OkHttp exceptions.
 */
internal suspend fun <T> apiCall(block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e // the screen was closed: let the coroutine stop instead of reporting an error
    } catch (e: Throwable) {
        Result.failure(e.toApiError())
    }

/**
 * Endpoints without a body (204) return Response<Unit>, and Retrofit does not throw for those on
 * an HTTP error. This turns a 4xx/5xx into the same HttpException the other calls get.
 */
internal fun Response<*>.orThrow() {
    if (!isSuccessful) throw HttpException(this)
}
