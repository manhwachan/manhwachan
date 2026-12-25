package mihon.feature.social

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.core.graphics.scale
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private const val PHOTO_SIZE = 256
private const val BANNER_WIDTH = 720
private const val BANNER_HEIGHT = 480

/** Far more than [PHOTO_SIZE], but others decide what's in their profile. */
private const val MAX_SIZE = 1024

/**
 * The middle of the image at [uri] as a small square, ready to be stored in [Profile.photo]. It's drawn anew, so where
 * and when it was taken isn't in there. Null if it can't be read.
 */
suspend fun profilePhoto(context: Context, uri: Uri): String? =
    picture(context, uri, PHOTO_SIZE, PHOTO_SIZE, Profile.PHOTO_LENGTH)

/** The middle of the image at [uri], ready to be stored in [Showcase.banner]. */
suspend fun bannerPhoto(context: Context, uri: Uri): String? =
    picture(context, uri, BANNER_WIDTH, BANNER_HEIGHT, Showcase.BANNER_LENGTH)

private suspend fun picture(context: Context, uri: Uri, width: Int, height: Int, maxLength: Int): String? =
    withContext(Dispatchers.IO) {
        val request = ImageRequest.Builder(context)
            .data(uri)
            .size(maxOf(width, height) * 2)
            .allowHardware(false)
            .build()
        context.imageLoader.execute(request).image?.toBitmap()?.asText(width, height, maxLength)
    }

/** The middle of this image at the given size, as text. Null if it can't be made short enough. */
internal fun Bitmap.asText(width: Int, height: Int, maxLength: Int): String? {
    if (this.width == 0 || this.height == 0) return null
    val scale = minOf(this.width.toFloat() / width, this.height.toFloat() / height)
    val cutWidth = (width * scale).toInt().coerceIn(1, this.width)
    val cutHeight = (height * scale).toInt().coerceIn(1, this.height)
    val cut = Bitmap.createBitmap(this, (this.width - cutWidth) / 2, (this.height - cutHeight) / 2, cutWidth, cutHeight)
        .scale(width, height)
    return (90 downTo 10 step 10).firstNotNullOfOrNull { quality ->
        val bytes = ByteArrayOutputStream()
        cut.compress(Bitmap.CompressFormat.JPEG, quality, bytes)
        Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP).takeIf { it.length <= maxLength }
    }
}

/** Null for anything that isn't a small image. */
internal fun decodePhoto(photo: String, maxLength: Int = Profile.PHOTO_LENGTH): Bitmap? {
    if (photo.isEmpty() || photo.length > maxLength) return null
    return try {
        val bytes = Base64.decode(photo, Base64.DEFAULT)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth !in 1..MAX_SIZE || bounds.outHeight !in 1..MAX_SIZE) return null
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: IllegalArgumentException) {
        null
    }
}
