package vn.hcmut.culesverse.data.repository

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import vn.hcmut.culesverse.data.ApiClient
import vn.hcmut.culesverse.data.PhotoReader
import vn.hcmut.culesverse.data.remote.UpdateProfileRequest
import vn.hcmut.culesverse.domain.model.MyVenueReview
import vn.hcmut.culesverse.domain.model.Page
import vn.hcmut.culesverse.domain.model.ProfileSummary
import vn.hcmut.culesverse.domain.model.UserProfile
import vn.hcmut.culesverse.domain.model.WatchParty
import vn.hcmut.culesverse.domain.repository.ProfileRepository

class ProfileRepositoryImpl(private val client: ApiClient, private val photos: PhotoReader) : ProfileRepository {

    override suspend fun profile(): Result<UserProfile> = apiCall { client.api.me() }

    override suspend fun summary(): Result<ProfileSummary> = apiCall { client.api.profileSummary() }

    override suspend fun update(displayName: String, city: String): Result<UserProfile> =
        apiCall { client.api.updateMe(UpdateProfileRequest(displayName, city)) }

    override suspend fun uploadAvatar(photoUri: String): Result<UserProfile> = apiCall {
        val jpeg = photos.readAsSquareJpeg(photoUri).toRequestBody("image/jpeg".toMediaType())
        client.api.uploadAvatar(MultipartBody.Part.createFormData("photo", "avatar.jpg", jpeg))
    }

    override suspend fun removeAvatar(): Result<Unit> = apiCall { client.api.removeAvatar().orThrow() }

    override suspend fun watchParties(upcoming: Boolean, cursor: String?): Result<Page<WatchParty>> =
        apiCall { client.api.myWatchParties(if (upcoming) "UPCOMING" else "PAST", cursor) }

    override suspend fun reviews(cursor: String?): Result<Page<MyVenueReview>> = apiCall { client.api.myReviews(cursor) }
}
