package vn.hcmut.culesverse.data

import android.content.Context
import android.graphics.Bitmap
import coil3.Uri
import coil3.imageLoader
import coil3.map.Mapper
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.Options
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import coil3.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import vn.hcmut.culesverse.domain.model.ApiError
import java.io.ByteArrayOutputStream

private const val MAX_SIDE_PX = 1280
private const val JPEG_QUALITY = 85

/**
 * Reads a picture chosen in the photo picker and makes it small enough to upload: at most 1280 px
 * wide or high, as JPEG (about 300 KB instead of several MB). Coil turns it the right way up, and
 * re-encoding drops the metadata, including the GPS position a camera stores in the file.
 */
class PhotoReader(private val context: Context) {

    suspend fun readAsJpeg(uri: String): ByteArray {
        val request = ImageRequest.Builder(context)
            .data(uri)
            .size(MAX_SIDE_PX)
            .allowHardware(false) // a hardware bitmap cannot be compressed on every version
            .memoryCachePolicy(CachePolicy.DISABLED) // the small preview on screen must not be reused
            .build()
        val result = context.imageLoader.execute(request) as? SuccessResult
            ?: throw ApiError("PHOTO_UNREADABLE", "This photo cannot be opened. Choose another one.")
        return withContext(Dispatchers.Default) {
            ByteArrayOutputStream().also { result.image.toBitmap().compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }.toByteArray()
        }
    }
}

/** Uploaded photos come as a path ("/api/v1/venues/…/photo?v=…"); null when [value] is already a full address. */
internal fun serverImageUrl(baseUrl: String, value: String): String? =
    if (value.startsWith("/")) baseUrl.toHttpUrlOrNull()?.resolve(value)?.toString() else null

/** Registered once in the app's ImageLoader, so every image in the app accepts a path on our server. */
class ServerImageMapper(private val baseUrl: () -> String) : Mapper<String, Uri> {
    override fun map(data: String, options: Options): Uri? = serverImageUrl(baseUrl(), data)?.toUri()
}
