package vn.hcmut.culesverse.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert

/**
 * All reads and writes of the offline cache. Room generates the code of the abstract methods
 * from their SQL at build time (KSP), and checks that SQL against the tables.
 * The `replace...` methods are @Transaction: delete the old copy, insert the new one and stamp
 * sync_state together, so the app never sees half a list.
 */
@Dao
abstract class CacheDao {

    // ---------- news ----------

    @Query("SELECT * FROM cached_news ORDER BY position")
    abstract suspend fun news(): List<CachedNewsEntity>

    @Query("DELETE FROM cached_news")
    protected abstract suspend fun deleteNews()

    @Insert
    protected abstract suspend fun insertNews(rows: List<CachedNewsEntity>)

    @Transaction
    open suspend fun replaceNews(rows: List<CachedNewsEntity>, now: Long) {
        deleteNews()
        insertNews(rows)
        upsertSyncState(SyncStateEntity(KEY_NEWS, lastSuccessAt = now, lastAttemptAt = now))
    }

    // ---------- matches (one list per fixtures tab) ----------

    @Query("SELECT * FROM cached_matches WHERE list_key = :listKey ORDER BY position")
    abstract suspend fun matches(listKey: String): List<CachedMatchEntity>

    @Query("DELETE FROM cached_matches WHERE list_key = :listKey")
    protected abstract suspend fun deleteMatches(listKey: String)

    @Insert
    protected abstract suspend fun insertMatches(rows: List<CachedMatchEntity>)

    @Transaction
    open suspend fun replaceMatches(listKey: String, rows: List<CachedMatchEntity>, now: Long) {
        deleteMatches(listKey)
        insertMatches(rows)
        upsertSyncState(SyncStateEntity(matchesKey(listKey), lastSuccessAt = now, lastAttemptAt = now))
    }

    // ---------- venues (one city at a time) ----------

    @Query("SELECT * FROM cached_venues ORDER BY position")
    abstract suspend fun venues(): List<CachedVenueEntity>

    @Query("DELETE FROM cached_venues")
    protected abstract suspend fun deleteVenues()

    @Insert
    protected abstract suspend fun insertVenues(rows: List<CachedVenueEntity>)

    @Transaction
    open suspend fun replaceVenues(rows: List<CachedVenueEntity>, now: Long) {
        deleteVenues()
        insertVenues(rows)
        upsertSyncState(SyncStateEntity(KEY_VENUES, lastSuccessAt = now, lastAttemptAt = now))
    }

    // ---------- sync_state ----------

    @Query("SELECT * FROM sync_state WHERE resource_key = :key")
    abstract suspend fun syncState(key: String): SyncStateEntity?

    /** Insert, or update the row with the same resource_key. */
    @Upsert
    protected abstract suspend fun upsertSyncState(row: SyncStateEntity)

    @Query("UPDATE sync_state SET last_attempt_at = :now WHERE resource_key = :key")
    protected abstract suspend fun updateAttempt(key: String, now: Long): Int

    /** A failed refresh: record the attempt but keep last_success_at (NFR-03). */
    @Transaction
    open suspend fun markAttempt(key: String, now: Long) {
        if (updateAttempt(key, now) == 0) upsertSyncState(SyncStateEntity(key, lastSuccessAt = null, lastAttemptAt = now))
    }

    companion object {
        const val KEY_NEWS = "news"
        const val KEY_VENUES = "venues"
        fun matchesKey(listKey: String) = "matches:$listKey"
    }
}
