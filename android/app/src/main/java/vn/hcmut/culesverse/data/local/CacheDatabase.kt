package vn.hcmut.culesverse.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * The on-device SQLite database of the offline cache (NFR-02), file "culesverse-cache.db".
 * It only holds copies of public server data, so when its tables change we simply drop and
 * rebuild it (fallbackToDestructiveMigration) instead of writing migrations: the next refresh refills it.
 */
@Database(
    entities = [CachedNewsEntity::class, CachedMatchEntity::class, CachedVenueEntity::class, SyncStateEntity::class],
    // 2: competition logo in cached_matches (change log M-07)
    // 3: photo link in cached_venues (change log M-09)
    version = 3,
    exportSchema = false,
)
abstract class CacheDatabase : RoomDatabase() {
    abstract fun cacheDao(): CacheDao

    companion object {
        fun create(context: Context): CacheDatabase =
            Room.databaseBuilder(context, CacheDatabase::class.java, "culesverse-cache.db")
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
