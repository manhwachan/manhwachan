package mihon.feature.pages

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.Manga
import kotlin.time.Instant

class DiscoveryTest {

    private var lastId = 0L

    private fun manga(title: String, source: Long, vararg genres: String) =
        Manga.create().copy(id = ++lastId, source = source, title = title, url = title, genre = genres.toList())

    private fun discovery(vararg catalogs: Catalog) = Discovery(
        sources = catalogs.map { HomeSource(it.sourceId, "Source ${it.sourceId}") },
        catalogs = catalogs.associateBy { it.sourceId },
    )

    private fun library(vararg manga: Manga) = manga.map {
        LibraryManga(it, listOf(0), 1, 0, 0, Instant.DISTANT_PAST, Instant.DISTANT_PAST, Instant.DISTANT_PAST)
    }

    @Test
    fun `sources take turns, and the same title shows once`() {
        discovery(
            Catalog(1, emptyList(), listOf(manga("A", 1), manga("B", 1), manga("C", 1))),
            Catalog(2, emptyList(), listOf(manga("D", 2), manga("a!", 2))),
            Catalog(3, emptyList(), emptyList()),
        ).latest.map { it.title }.shouldContainExactly("A", "D", "B", "C")
        Discovery().latest shouldBe emptyList()
    }

    @Test
    fun `what loads later is added at the end`() {
        val first = (1L..10L).map { Catalog(it, listOf(manga("A$it", it), manga("B$it", it)), emptyList()) }
        val before = discovery(*first.toTypedArray()).popular
        val after = discovery(*first.toTypedArray(), Catalog(11, listOf(manga("New", 11)), emptyList())).popular
        after.take(before.size) shouldBe before
        after.last().title shouldBe "New"
    }

    @Test
    fun `picks go by genre, and leave out what's in the library`() {
        val owned = library(manga("Mine", 9, "Fantasy"), manga("Mine too", 9, "fantasy", "Drama"))
        val picks = discovery(
            Catalog(
                sourceId = 1,
                popular = listOf(
                    manga("MINE", 1, "Fantasy"),
                    manga("Sports one", 1, "Sports"),
                    manga("Magic", 1, "Fantasy"),
                ),
                latest = emptyList(),
            ),
        ).picks(owned).map { it.title }
        picks.shouldContainExactly("Magic", "Sports one")
        picks shouldNotContain "MINE"
    }

    @Test
    fun `picks go by the sources that are read, and what's popular on many`() {
        val owned = library(manga("Mine", 2))
        discovery(
            Catalog(1, listOf(manga("Only here", 1)), emptyList()),
            Catalog(2, listOf(manga("From a favorite source", 2)), emptyList()),
        ).picks(owned).first().title shouldBe "From a favorite source"
        discovery(
            Catalog(1, listOf(manga("Only here", 1), manga("Everywhere", 1)), emptyList()),
            Catalog(2, listOf(manga("Everywhere", 2)), emptyList()),
            Catalog(3, listOf(manga("Everywhere", 3)), emptyList()),
        ).picks(emptyList()).map { it.title }.shouldContainExactly("Everywhere", "Only here")
    }

    @Test
    fun `one source doesn't fill the start of the picks`() {
        val picks = discovery(
            Catalog(1, (1..20).map { manga("A$it", 1) }, emptyList()),
            Catalog(2, (1..2).map { manga("B$it", 2) }, emptyList()),
        ).picks(library(manga("Mine", 1)))
        picks.size shouldBe 22
        picks.take(6).count { it.source == 1L } shouldBe 4
    }
}
