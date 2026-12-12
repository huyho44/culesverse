package vn.hcmut.culesverse.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey
import vn.hcmut.culesverse.domain.model.CompetitionRef
import vn.hcmut.culesverse.domain.model.NewsItem
import vn.hcmut.culesverse.domain.model.MatchSummary
import vn.hcmut.culesverse.domain.model.NextScreening
import vn.hcmut.culesverse.domain.model.Score
import vn.hcmut.culesverse.domain.model.Team
import vn.hcmut.culesverse.domain.model.VenueSummary

// Room tables of the offline cache (report Table 5.1.3). Public content only: nothing personal
// (no tokens, votes or attendance) is stored here. Every list is replaced as a whole after a
// successful refresh; `position` keeps the order the server returned.

/** First page of news (20 rows). */
@Entity(tableName = "cached_news")
data class CachedNewsEntity(
    @PrimaryKey val id: String,
    val position: Int,
    val title: String,
    val summary: String?,
    val publisher: String?,
    @ColumnInfo(name = "published_at") val publishedAt: String?,
    @ColumnInfo(name = "is_official") val isOfficial: Boolean,
    @ColumnInfo(name = "thumbnail_url") val thumbnailUrl: String?,
)

/**
 * First page of each Matches tab. [listKey] is the tab (upcoming | live | completed); the key is
 * (list_key, id) because a match can still sit in an old copy of another tab.
 * @Embedded stores the fields of a small class as columns with a prefix (home_name, score_home...).
 * A null score is stored as NULL columns, never as 0 - 0.
 */
@Entity(tableName = "cached_matches", primaryKeys = ["list_key", "id"])
data class CachedMatchEntity(
    @ColumnInfo(name = "list_key") val listKey: String,
    val position: Int,
    val id: String,
    @Embedded(prefix = "competition_") val competition: CompetitionRef,
    @Embedded(prefix = "home_") val homeTeam: Team,
    @Embedded(prefix = "away_") val awayTeam: Team,
    @ColumnInfo(name = "kickoff_at") val kickoffAt: String, // ISO 8601 UTC, converted only when shown
    val status: String,
    @Embedded(prefix = "score_") val score: Score?,
)

/** Venues of the last city loaded without a match filter, with their next screening. */
@Entity(tableName = "cached_venues")
data class CachedVenueEntity(
    @PrimaryKey val id: String,
    val city: String,
    val position: Int,
    val name: String,
    val area: String?,
    @ColumnInfo(name = "image_url") val imageUrl: String?,
    val latitude: Double,
    val longitude: Double,
    @ColumnInfo(name = "avg_rating") val avgRating: Double?,
    @ColumnInfo(name = "review_count") val reviewCount: Int,
    @Embedded(prefix = "next_") val nextScreening: NextScreening?,
)

/**
 * One row per cached list ("news", "matches:upcoming", "venues"...).
 * A failed refresh changes only [lastAttemptAt], so [lastSuccessAt] stays the time of the data shown.
 */
@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey @ColumnInfo(name = "resource_key") val resourceKey: String,
    @ColumnInfo(name = "last_success_at") val lastSuccessAt: Long?,
    @ColumnInfo(name = "last_attempt_at") val lastAttemptAt: Long,
)

// ---------- mapping between the domain models and the rows ----------

fun NewsItem.toEntity(position: Int) =
    CachedNewsEntity(id, position, title, summary, publisher, publishedAt, isOfficial, thumbnailUrl)

fun CachedNewsEntity.toModel() = NewsItem(
    id = id, title = title, summary = summary, publisher = publisher,
    publishedAt = publishedAt, isOfficial = isOfficial, thumbnailUrl = thumbnailUrl,
)

fun MatchSummary.toEntity(listKey: String, position: Int) =
    CachedMatchEntity(listKey, position, id, competition, homeTeam, awayTeam, kickoffAt, status, score)

fun CachedMatchEntity.toModel() = MatchSummary(
    id = id, competition = competition, homeTeam = homeTeam, awayTeam = awayTeam,
    kickoffAt = kickoffAt, status = status, score = score,
)

fun VenueSummary.toEntity(city: String, position: Int) =
    CachedVenueEntity(id, city, position, name, area, imageUrl, latitude, longitude, avgRating, reviewCount, nextScreening)

fun CachedVenueEntity.toModel() = VenueSummary(
    id = id, name = name, area = area, imageUrl = imageUrl, latitude = latitude, longitude = longitude,
    avgRating = avgRating, reviewCount = reviewCount, nextScreening = nextScreening,
)
