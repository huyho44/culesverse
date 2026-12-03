package vn.hcmut.culesverse.data.repository

import android.database.SQLException
import android.util.Log
import vn.hcmut.culesverse.data.local.CacheDao
import vn.hcmut.culesverse.domain.model.Cached

/**
 * After refreshing a cached list (NFR-02/03): on success [save] replaces the saved copy and stamps
 * last_success_at; on failure only last_attempt_at changes, so the saved copy and its time stay.
 * The cache is a helper: a disk error is logged and never turns a good server answer into a failure.
 */
internal suspend fun <T> CacheDao.record(key: String, result: Result<T>, save: suspend (T, Long) -> Unit) {
    val now = System.currentTimeMillis()
    try {
        result
            .onSuccess { save(it, now) }
            .onFailure { markAttempt(key, now) }
    } catch (e: SQLException) {
        Log.w("CacheDao", "Could not update the offline cache ($key)", e)
    }
}

/** The saved copy of [key] with its refresh time, or null when no refresh ever succeeded. */
internal suspend fun <T> CacheDao.saved(key: String, read: suspend () -> T): Cached<T>? =
    try {
        syncState(key)?.lastSuccessAt?.let { Cached(read(), it) }
    } catch (e: SQLException) {
        Log.w("CacheDao", "Could not read the offline cache ($key)", e)
        null
    }
