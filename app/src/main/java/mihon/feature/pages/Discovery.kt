package mihon.feature.pages

import androidx.compose.runtime.Immutable
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.Manga
import kotlin.math.ln

@Immutable
data class HomeSource(val id: Long, val name: String)

/** What a source has to offer. */
@Immutable
data class Catalog(
    val sourceId: Long,
    val popular: List<Manga>,
    val latest: List<Manga>,
) {
    /** What's new, and what's popular as well if that's little, such as when most of it is for adults. */
    val row: List<Manga>
        get() = if (latest.size >= ENOUGH) latest else (latest + popular).distinctBy { it.id }

    private companion object {
        const val ENOUGH = 6
    }
}

/**
 * What all of the installed sources have to offer, as far as they were loaded.
 *
 * @property sources all of them, those the user likely wants first.
 * @property catalogs by source, in the order in which they came in.
 * @property failed sources that couldn't be reached, or have nothing.
 * @property round goes up each time everything is loaded anew.
 */
@Immutable
data class Discovery(
    val sources: List<HomeSource> = emptyList(),
    val catalogs: Map<Long, Catalog> = emptyMap(),
    val failed: Set<Long> = emptySet(),
    val round: Int = 0,
) {
    val tried: Int
        get() = catalogs.size + failed.size

    /** What's new everywhere, with the sources taking turns, since most don't tell when something was added. */
    val latest: List<Manga>
        get() = mixed(catalogs.values.map { it.latest })

    val popular: List<Manga>
        get() = mixed(catalogs.values.map { it.popular })

    fun nameOf(manga: Manga): String? = sources.find { it.id == manga.source }?.name

    /**
     * What isn't in the [library] yet, best guess first. Counts for a manga: the genres that the user has the most of,
     * coming from a source they read from, and being popular on several sources.
     */
    fun picks(library: List<LibraryManga>): List<Manga> {
        if (catalogs.isEmpty()) return emptyList()
        val tastes = library.flatMap { it.manga.genre.orEmpty() }.shares { it.trim().lowercase() }
        val origins = library.shares { it.manga.source }
        val owned = library.mapTo(HashSet()) { it.manga.title.simplified() }
        val offers = catalogs.values.flatMap { it.popular.distinctBy { manga -> manga.title.simplified() } }
        val popularOn = offers.groupingBy { it.title.simplified() }.eachCount()
        val scores = HashMap<Long, Double>()
        catalogs.values.forEach { catalog ->
            catalog.popular.forEachIndexed { index, manga ->
                val taste = manga.genre.orEmpty().distinct().sumOf { tastes[it.trim().lowercase()] ?: 0.0 }
                val score = taste * 2 +
                    (origins[manga.source] ?: 0.0) +
                    ln(popularOn.getValue(manga.title.simplified()).toDouble()) / 2 +
                    0.4 * (1 - index.toDouble() / catalog.popular.size)
                scores.merge(manga.id, score, ::maxOf)
            }
        }
        val best = mixed(catalogs.values.map { it.popular })
            .filter { !it.favorite && it.title.simplified() !in owned }
            .sortedByDescending { scores.getValue(it.id) }
        // One source mustn't fill the whole row
        val (first, rest) = best.withIndex()
            .groupBy { it.value.source }.values
            .flatMap { ofSource -> ofSource.mapIndexed { place, item -> item to place } }
            .sortedBy { it.first.index }
            .partition { it.second < MAX_OF_SOURCE }
        return (first + rest).map { it.first.value }
    }

    companion object {
        /** How many sources are loaded at first, and each time that there's more to show. */
        const val BATCH = 10
        private const val MAX_OF_SOURCE = 4

        /** One of each in turn. What comes in later is only added at the end, so that nothing moves away. */
        private fun mixed(lists: List<List<Manga>>): List<Manga> = lists.chunked(BATCH)
            .flatMap { batch ->
                (0 until batch.maxOf { it.size }).flatMap { place -> batch.mapNotNull { it.getOrNull(place) } }
            }
            .distinctBy { it.title.simplified() }

        /** Sources write the same title in different ways. */
        private fun String.simplified(): String =
            lowercase().filter { it.isLetterOrDigit() }.ifEmpty { this }

        private fun <T, K> List<T>.shares(key: (T) -> K): Map<K, Double> =
            groupingBy(key).eachCount().mapValues { it.value.toDouble() / size }
    }
}
