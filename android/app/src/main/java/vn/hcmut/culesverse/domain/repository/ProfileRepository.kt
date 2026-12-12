package vn.hcmut.culesverse.domain.repository

import vn.hcmut.culesverse.domain.model.MyVenueReview
import vn.hcmut.culesverse.domain.model.Page
import vn.hcmut.culesverse.domain.model.ProfileSummary
import vn.hcmut.culesverse.domain.model.UserProfile
import vn.hcmut.culesverse.domain.model.WatchParty

/** FR-16: the signed-in user's own profile, picture and activity. Every call needs a session. */
interface ProfileRepository {
    suspend fun profile(): Result<UserProfile>

    /** The numbers on the Profile tab, and the work waiting for a moderator or an administrator. */
    suspend fun summary(): Result<ProfileSummary>

    /** An empty [city] removes it. */
    suspend fun update(displayName: String, city: String): Result<UserProfile>

    /** [photoUri]: the picture chosen in the photo picker. It is cut to a small square before it is sent. */
    suspend fun uploadAvatar(photoUri: String): Result<UserProfile>

    suspend fun removeAvatar(): Result<Unit>

    /** The parties the user registered for. [upcoming]: soonest first; otherwise the past ones, latest first. */
    suspend fun watchParties(upcoming: Boolean, cursor: String? = null): Result<Page<WatchParty>>

    /** The user's venue reviews, newest first, including those hidden by a moderator. */
    suspend fun reviews(cursor: String? = null): Result<Page<MyVenueReview>>
}
