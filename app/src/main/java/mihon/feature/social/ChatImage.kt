package mihon.feature.social

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Movie
import android.net.Uri
import android.util.Base64
import androidx.core.graphics.createBitmap
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import kotlin.math.max

/**
 * What goes along with a message.
 *
 * @property data the file, as text.
 * @property text says what it is, see [attachment].
 */
class ChatFile(val data: String, val text: String)

/** What Firestore can keep in one record, less some space for the rest of it. */
internal const val CHAT_IMAGE_LENGTH = 900_000
internal const val MAX_BYTES = CHAT_IMAGE_LENGTH / 4 * 3

private const val MAX_FILE = 30 * 1024 * 1024
private const val PICTURE_SIZE = 1080
private const val MAX_DIMENSION = 2160

/**
 * The image at [uri], made small enough to be sent. GIFs and moving stickers keep moving. Others are drawn anew, so where
 * and when a photo was taken isn't in there. Null if it can't be read.
 */
suspend fun chatImage(context: Context, uri: Uri): ChatFile? = withContext(Dispatchers.IO) {
    try {
        val file = context.contentResolver.openInputStream(uri)?.use { input ->
            val bytes = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                bytes.write(buffer, 0, count)
                if (bytes.size() > MAX_FILE) return@withContext null
            }
            bytes.toByteArray()
        } ?: return@withContext null

        val moving = when {
            file.isGif() -> if (file.size <= MAX_BYTES && file.hasSafeSize()) file else shrinkGif(file)
            file.isMovingWebp() && file.size <= MAX_BYTES && file.hasSafeSize() -> file
            else -> null
        }
        if (moving != null) {
            ChatFile(Base64.encodeToString(moving, Base64.NO_WRAP), GIF)
        } else {
            still(context, file)?.let { ChatFile(Base64.encodeToString(it, Base64.NO_WRAP), PICTURE) }
        }
    } catch (e: IOException) {
        logcat(LogPriority.WARN, e)
        null
    } catch (e: SecurityException) {
        logcat(LogPriority.WARN, e)
        null
    }
}

private fun ByteArray.startsWith(text: String, at: Int = 0) =
    size >= at + text.length && text.indices.all { this[at + it] == text[it].code.toByte() }

private fun ByteArray.isGif() = startsWith("GIF8")

private fun ByteArray.isMovingWebp() =
    startsWith("RIFF") && startsWith("WEBPVP8X", at = 8) && size > 20 && this[20].toInt() and 0x02 != 0

internal fun ByteArray.isMoving() = isGif() || isMovingWebp()

/** Whether it's sound the way [VoiceRecorder] makes it, which only the player gets to open. */
internal fun ByteArray.isVoice() = size <= MAX_BYTES && startsWith("ftyp", at = 4)

/** Whether showing it can't use up all of the memory, since others decide what they send. */
internal fun ByteArray.hasSafeSize(): Boolean {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(this, 0, size, bounds)
    return bounds.outWidth in 1..MAX_DIMENSION && bounds.outHeight in 1..MAX_DIMENSION
}

private suspend fun still(context: Context, file: ByteArray): ByteArray? {
    val request = ImageRequest.Builder(context)
        .data(file)
        .size(PICTURE_SIZE)
        .allowHardware(false)
        .build()
    val source = context.imageLoader.execute(request).image?.toBitmap() ?: return null
    val scale = (PICTURE_SIZE.toFloat() / max(source.width, source.height)).coerceAtMost(1f)
    val picture = createBitmap(
        (source.width * scale).toInt().coerceAtLeast(1),
        (source.height * scale).toInt().coerceAtLeast(1),
    )
    // JPEG has nothing see-through
    Canvas(picture).run {
        drawColor(Color.WHITE)
        scale(scale, scale)
        drawBitmap(source, 0f, 0f, null)
    }
    return (80 downTo 20 step 15).firstNotNullOfOrNull { quality ->
        val bytes = ByteArrayOutputStream()
        picture.compress(Bitmap.CompressFormat.JPEG, quality, bytes)
        bytes.toByteArray().takeIf { it.size <= MAX_BYTES / 2 }
    }
}

/** Draws the GIF again with fewer and smaller frames, until it fits. */
@Suppress("DEPRECATION")
private fun shrinkGif(file: ByteArray): ByteArray? {
    val movie = Movie.decodeByteArray(file, 0, file.size) ?: return null
    if (movie.width() !in 1..MAX_DIMENSION || movie.height() !in 1..MAX_DIMENSION) return null
    val duration = movie.duration().coerceIn(1, 12_000)
    return listOf(280 to 40, 220 to 30, 160 to 24, 110 to 16).firstNotNullOfOrNull { (side, maxFrames) ->
        val scale = (side.toFloat() / max(movie.width(), movie.height())).coerceAtMost(1f)
        val width = (movie.width() * scale).toInt().coerceAtLeast(1)
        val height = (movie.height() * scale).toInt().coerceAtLeast(1)
        val delay = max(80, duration / maxFrames) / 10 * 10
        val bitmap = createBitmap(width, height)
        val canvas = Canvas(bitmap).apply { scale(scale, scale) }
        val frames = (0 until duration step delay).map { time ->
            canvas.drawColor(Color.WHITE)
            movie.setTime(time)
            movie.draw(canvas, 0f, 0f)
            IntArray(width * height).also { bitmap.getPixels(it, 0, width, 0, 0, width, height) }
        }
        GifEncoder(width, height).encode(frames, delay).takeIf { it.size <= MAX_BYTES }
    }
}

/** Keeps the images and voice messages of chats on the device, so that each is only downloaded once. */
@Inject
@SingleIn(AppScope::class)
class ChatImageCache(private val context: Context) {
    private val folder get() = File(context.cacheDir, "chat_images").apply { mkdirs() }

    /** @param download gets the text of the file. */
    suspend fun get(
        messageId: String,
        isVoice: Boolean,
        download: suspend () -> String?,
    ): ByteArray? = withContext(Dispatchers.IO) {
        // Others choose the name of a message, and it mustn't lead anywhere else
        if (!SAFE_NAME.matches(messageId)) return@withContext null
        val file = File(folder, messageId)
        if (file.exists()) {
            file.setLastModified(System.currentTimeMillis())
            return@withContext file.readBytes()
        }
        val text = download() ?: return@withContext null
        val bytes = try {
            Base64.decode(text, Base64.DEFAULT)
        } catch (_: IllegalArgumentException) {
            return@withContext null
        }
        if (if (isVoice) !bytes.isVoice() else !bytes.hasSafeSize()) return@withContext null
        file.writeBytes(bytes)
        trim()
        bytes
    }

    private fun trim() {
        var size = 0L
        folder.listFiles().orEmpty().sortedByDescending { it.lastModified() }.forEach {
            size += it.length()
            if (size > MAX_CACHE) it.delete()
        }
    }

    private companion object {
        val SAFE_NAME = Regex("[A-Za-z0-9-]{1,64}")
        const val MAX_CACHE = 60L * 1024 * 1024
    }
}
