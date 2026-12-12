package vn.hcmut.culesverse.data.repository

import android.content.Context
import android.location.Geocoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull
import vn.hcmut.culesverse.data.REQUEST_TIMEOUT_S
import vn.hcmut.culesverse.domain.model.ApiError
import vn.hcmut.culesverse.domain.model.MapPlace
import vn.hcmut.culesverse.domain.repository.PlaceRepository
import java.io.IOException
import java.util.Locale

/**
 * Android's own Geocoder: free and without an API key. It needs internet and Google Play services;
 * without them the admin can still set the point by hand.
 */
class PlaceRepositoryImpl(private val context: Context) : PlaceRepository {

    override suspend fun find(address: String): Result<MapPlace?> {
        if (!Geocoder.isPresent()) return unavailable()
        return try {
            // Wrapped in Result so a time-out (null) differs from "address not known" (Success(null)).
            withTimeoutOrNull(REQUEST_TIMEOUT_S * 1000) {
                // The call blocks its thread, so it runs on IO and is interrupted when the address changes.
                Result.success(runInterruptible(Dispatchers.IO) { lookUp(address) })
            } ?: unavailable()
        } catch (_: IOException) {
            unavailable()
        }
    }

    @Suppress("DEPRECATION") // the replacement with a listener needs API 33; this one works on every version
    private fun lookUp(address: String): MapPlace? =
        Geocoder(context, Locale.forLanguageTag("vi-VN")).getFromLocationName(address, 1)?.firstOrNull()?.let {
            MapPlace(
                latitude = it.latitude,
                longitude = it.longitude,
                label = it.getAddressLine(0) ?: address,
                exact = it.thoroughfare != null, // the street was recognised, not only the district or city
            )
        }

    private fun unavailable(): Result<MapPlace?> =
        Result.failure(ApiError("GEOCODER_UNAVAILABLE", "Could not search for the address. Check the connection."))
}
