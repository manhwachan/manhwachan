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

/** Far more than [PHOTO_SIZE], but others decide what's in their profile. */
private const val MAX_SIZE = 1024

/**
 * The middle of the image at [uri] as a small square, ready to be stored in [Profile.photo]. It's drawn anew, so where
 * and when it was taken isn't in there. Null if it can't be read.
 */
suspend fun profilePhoto(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    val request = ImageRequest.Builder(context)
        .data(uri)
        .size(PHOTO_SIZE * 3)
        .allowHardware(false)
        .build()
    val source = context.imageLoader.execute(request).image?.toBitmap() ?: return@withContext null
    val side = minOf(source.width, source.height)
    if (side == 0) return@withContext null
    val square = Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side)
        .scale(PHOTO_SIZE, PHOTO_SIZE)
    (90 downTo 10 step 10).firstNotNullOfOrNull { quality ->
        val bytes = ByteArrayOutputStream()
        square.compress(Bitmap.CompressFormat.JPEG, quality, bytes)
        Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP).takeIf { it.length <= Profile.PHOTO_LENGTH }
    }
}

/** Null for anything that isn't a small image. */
internal fun decodePhoto(photo: String): Bitmap? {
    if (photo.isEmpty() || photo.length > Profile.PHOTO_LENGTH) return null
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
