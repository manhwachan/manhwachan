package mihon.feature.social

import android.content.Context
import androidx.compose.runtime.Immutable
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.serialization.Serializable
import tachiyomi.domain.history.model.ReadChapter
import tachiyomi.domain.manga.model.MangaCover

/**
 * The pictures of a profile. Apart from [Profile], since they're large and only needed on the profile's own page.
 *
 * @property covers one line of text for each of [titles], see [profilePhoto]. Sent along rather than linked to, so that
 * they show without the extension, and looking at a profile doesn't reach out to an address that someone else chose.
 * @property pinned how many of [titles] were chosen to come first.
 */
@Immutable
@Serializable
data class Showcase(
    val banner: String = "",
    val status: String = "",
    val titles: List<String> = emptyList(),
    val counts: List<Int> = emptyList(),
    val covers: String = "",
    val pinned: Int = 0,
) {
    fun items(): List<ShowcaseItem> {
        val pictures = covers.split('\n')
        return titles.take(MAX_ITEMS).mapIndexed { index, title ->
            ShowcaseItem(
                title = title,
                chapters = counts.getOrElse(index) { 0 },
                cover = pictures.getOrElse(index) { "" },
                isPinned = index < pinned,
            )
        }
    }

    companion object {
        const val MAX_ITEMS = 12
        const val MAX_PINNED = 3
        const val STATUS_LENGTH = 60
        const val BANNER_LENGTH = 60_000
    }
}

@Immutable
data class ShowcaseItem(val title: String, val chapters: Int, val cover: String, val isPinned: Boolean)

internal class ShelfItem(val title: String, val cover: MangaCover, val chapters: Int)

/** What was [read] the most, after those that were [pinned]. */
internal fun shelf(read: List<ReadChapter>, pinned: List<String>): List<ShelfItem> = read
    .groupBy { it.cover.mangaId }
    .map { (_, chapters) -> ShelfItem(chapters.first().title.take(200), chapters.first().cover, chapters.size) }
    .distinctBy { it.title }
    .sortedWith(
        compareBy<ShelfItem> { item -> pinned.indexOf(item.title).takeIf { it >= 0 } ?: Int.MAX_VALUE }
            .thenByDescending { it.chapters }
            .thenBy { it.title },
    )
    .take(Showcase.MAX_ITEMS)

/** Makes a cover small enough to be part of a [Showcase]. */
fun interface CoverPictures {
    /** @return blank if there is no cover to be had. */
    suspend fun of(cover: MangaCover): String
}

@Inject
@ContributesBinding(AppScope::class)
class CoverPicturesImpl(private val context: Context) : CoverPictures {
    override suspend fun of(cover: MangaCover): String {
        val request = ImageRequest.Builder(context)
            .data(cover)
            .size(WIDTH * 2, HEIGHT * 2)
            .allowHardware(false)
            .build()
        return context.imageLoader.execute(request).image?.toBitmap()
            ?.asText(WIDTH, HEIGHT, Profile.PHOTO_LENGTH)
            .orEmpty()
    }

    private companion object {
        const val WIDTH = 210
        const val HEIGHT = 280
    }
}
