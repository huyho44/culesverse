package vn.hcmut.culesverse.data

import android.content.Context
import android.graphics.Bitmap
import androidx.core.graphics.scale
import coil3.Uri
import coil3.imageLoader
import coil3.map.Mapper
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.Options
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Scale
import coil3.toBitmap
import coil3.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import vn.hcmut.culesverse.domain.model.ApiError
import java.io.ByteArrayOutputStream

private const val MAX_SIDE_PX = 1280
private const val AVATAR_SIDE_PX = 256
private const val JPEG_QUALITY = 85

/**
 * Reads a picture chosen in the photo picker and makes it small enough to upload: at most 1280 px
 * wide or high, as JPEG (about 300 KB instead of several MB). Coil turns it the right way up, and
 * re-encoding drops the metadata, including the GPS position a camera stores in the file.
 */
class PhotoReader(private val context: Context) {

    suspend fun readAsJpeg(uri: String): ByteArray = toJpeg(read(uri, MAX_SIDE_PX, Scale.FIT)) { it }

    /** For a profile picture: the middle of the photo as a 256 x 256 square (about 20 KB, A-18). */
    suspend fun readAsSquareJpeg(uri: String): ByteArray =
        toJpeg(read(uri, AVATAR_SIDE_PX, Scale.FILL)) { photo ->
            val side = minOf(photo.width, photo.height)
            Bitmap.createBitmap(photo, (photo.width - side) / 2, (photo.height - side) / 2, side, side)
                .scale(AVATAR_SIDE_PX, AVATAR_SIDE_PX)
        }

    private suspend fun read(uri: String, sidePx: Int, scale: Scale): Bitmap {
        val request = ImageRequest.Builder(context)
            .data(uri)
            .size(sidePx)
            .scale(scale) // FIT: the longest side is sidePx; FILL: the shortest
            .allowHardware(false) // a hardware bitmap cannot be compressed on every version
            .memoryCachePolicy(CachePolicy.DISABLED) // the small preview on screen must not be reused
            .build()
        val result = context.imageLoader.execute(request) as? SuccessResult
            ?: throw ApiError("PHOTO_UNREADABLE", "This photo cannot be opened. Choose another one.")
        return result.image.toBitmap()
    }

    private suspend fun toJpeg(photo: Bitmap, edit: (Bitmap) -> Bitmap): ByteArray = withContext(Dispatchers.Default) {
        ByteArrayOutputStream().also { edit(photo).compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }.toByteArray()
    }
}

/** Uploaded photos come as a path ("/api/v1/venues/…/photo?v=…"); null when [value] is already a full address. */
internal fun serverImageUrl(baseUrl: String, value: String): String? =
    if (value.startsWith("/")) baseUrl.toHttpUrlOrNull()?.resolve(value)?.toString() else null

/** Registered once in the app's ImageLoader, so every image in the app accepts a path on our server. */
class ServerImageMapper(private val baseUrl: () -> String) : Mapper<String, Uri> {
    override fun map(data: String, options: Options): Uri? = serverImageUrl(baseUrl(), data)?.toUri()
}
