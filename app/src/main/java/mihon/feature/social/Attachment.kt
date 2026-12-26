package mihon.feature.social

import android.content.Context
import android.util.Base64
import androidx.annotation.DrawableRes
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * What comes along with a message. The text of the message says which it is, since that's also what older versions of
 * the app show. They're all kept the way images are.
 */
internal sealed interface Attachment {
    data object Picture : Attachment
    data object Sticker : Attachment
    data class Voice(val seconds: Int) : Attachment
}

/** Null if it's only text. */
internal val Message.attachment: Attachment?
    get() = when {
        !image -> null
        text == STICKER -> Attachment.Sticker
        else -> voiceSeconds(text)?.let(Attachment::Voice) ?: Attachment.Picture
    }

internal const val PICTURE = "Picture"
internal const val GIF = "GIF"
internal const val STICKER = "Sticker"

private val VOICE = Regex("Voice message ([0-9]{1,2}):([0-5][0-9])")

internal fun voiceText(seconds: Int) = "Voice message ${clock(seconds)}"

internal fun voiceSeconds(text: String): Int? =
    VOICE.matchEntire(text)?.destructured?.let { (minutes, seconds) -> minutes.toInt() * 60 + seconds.toInt() }

/** Such as 1:05. */
internal fun clock(seconds: Int) = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"

/** The stickers that come with the app. */
internal val Stickers = listOf(
    R.drawable.sticker_heart,
    R.drawable.recap_kitty,
    R.drawable.sticker_flame,
    R.drawable.recap_robot,
    R.drawable.sticker_bolt,
    R.drawable.recap_puffs,
    R.drawable.recap_cat_walk,
    R.drawable.recap_friends_jump,
    R.drawable.sticker_ramen,
    R.drawable.recap_star,
    R.drawable.recap_blanket,
    R.drawable.sticker_tea,
    R.drawable.recap_beat,
    R.drawable.recap_sunny,
    R.drawable.sticker_onigiri,
    R.drawable.recap_fox,
    R.drawable.recap_calm,
    R.drawable.sticker_headphones,
    R.drawable.recap_teal,
    R.drawable.recap_forest,
    R.drawable.sticker_book,
    R.drawable.recap_book,
    R.drawable.sticker_crane,
)

internal suspend fun sticker(context: Context, @DrawableRes id: Int): ChatFile = withContext(Dispatchers.IO) {
    val bytes = context.resources.openRawResource(id).use { it.readBytes() }
    ChatFile(Base64.encodeToString(bytes, Base64.NO_WRAP), STICKER)
}

/** The stickers, pictures and GIFs that the user kept from their chats, to send them again. */
@Inject
@SingleIn(AppScope::class)
class KeptStickers(private val context: Context) {
    private val folder get() = File(context.filesDir, "stickers").apply { mkdirs() }

    private val mutableAll = MutableStateFlow<List<File>>(emptyList())

    /** The latest first, after [load]. */
    val all = mutableAll.asStateFlow()

    suspend fun load() = withContext(Dispatchers.IO) {
        mutableAll.value = folder.listFiles().orEmpty().sortedByDescending { it.lastModified() }
    }

    suspend fun keep(bytes: ByteArray) {
        withContext(Dispatchers.IO) {
            // The same one twice is still one
            File(folder, "${bytes.contentHashCode().toUInt().toString(16)}-${bytes.size}").run {
                writeBytes(bytes)
                setLastModified(System.currentTimeMillis())
            }
        }
        load()
    }

    suspend fun remove(file: File) {
        withContext(Dispatchers.IO) { file.delete() }
        load()
    }

    suspend fun read(file: File): ChatFile = withContext(Dispatchers.IO) {
        val bytes = file.readBytes()
        ChatFile(Base64.encodeToString(bytes, Base64.NO_WRAP), if (bytes.isMoving()) GIF else STICKER)
    }
}
