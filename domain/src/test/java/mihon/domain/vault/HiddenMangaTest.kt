package mihon.domain.vault

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.repository.MangaRepository

class HiddenMangaTest {

    private fun manga(id: Long, source: Long = 1, vararg genres: String) =
        Manga.create().copy(id = id, source = source, url = "/$id", title = "Manga $id", genre = genres.toList())

    private val plain = manga(1)
    private val adult = manga(2, 1, "Smut")
    private val fromAdultSource = manga(3, 9)
    private val all = listOf(plain, adult, fromAdultSource)

    private val repository = mockk<MangaRepository> { coEvery { getFavoritesAndHistory() } returns all }
    private val hidden = HiddenManga(InMemoryPreferenceStore(), repository).apply {
        rememberSources(listOf(9), emptyList())
    }

    private suspend fun visible() = hidden.visible(flowOf(all)) { it }.first().map { it.id }
    private suspend fun visibleById() = hidden.visibleById(flowOf(listOf(1L, 2L, 3L))) { it }.first()

    @Test
    fun `what's for adults isn't offered without a PIN either`() {
        hidden.rememberSources(listOf(9), listOf(7))
        var rules = hidden.rules()
        rules.isOffered(plain) shouldBe true
        rules.isOffered(adult) shouldBe false
        rules.isOffered(known(4, "Manga", "Action")) shouldBe true
        rules.isOffered(known(5, "Manga")) shouldBe false
        rules.isUnsure(manga(6, 7)) shouldBe true
        // Still there for who opens it, as there's no other place for it
        rules.isSourceOffered(9) shouldBe false
        rules.isSourceVisible(9) shouldBe true
        rules.isOffered(fromAdultSource) shouldBe true
        rules.isSourceOffered(7) shouldBe true

        hidden.decide(listOf(adult), isHidden = false)
        rules = hidden.rules()
        rules.isOffered(adult) shouldBe true
    }

    @Test
    fun `the library doesn't change until there is a PIN`() = runBlocking<Unit> {
        visible().shouldContainExactly(1, 2, 3)
        visibleById().shouldContainExactly(1, 2, 3)
        hidden.rules().isSourceVisible(9) shouldBe true
    }

    @Test
    fun `what's for adults only shows in private mode`() = runBlocking<Unit> {
        hidden.pin.set("x")
        visible().shouldContainExactly(1)
        visibleById().shouldContainExactly(1)
        hidden.rules().isSourceVisible(9) shouldBe false
        hidden.setPrivateMode(true)
        visible().shouldContainExactly(2, 3)
        visibleById().shouldContainExactly(2, 3)
        hidden.rules().isSourceVisible(9) shouldBe true
    }

    @Test
    fun `the user has the last word, both ways`() = runBlocking<Unit> {
        hidden.pin.set("x")
        hidden.decide(listOf(plain), isHidden = true)
        hidden.decide(listOf(adult, fromAdultSource), isHidden = false)
        visible().shouldContainExactly(2, 3)
        visibleById().shouldContainExactly(2, 3)
        hidden.decision(plain.source, plain.url) shouldBe true
        hidden.decision(adult.source, adult.url) shouldBe false
        hidden.decide(listOf(plain), isHidden = false)
        visible().shouldContainExactly(1, 2, 3)
    }

    @Test
    fun `made private on another device stays private without a PIN`() = runBlocking<Unit> {
        hidden.decide(listOf(plain), isHidden = true)
        visible().shouldContainExactly(2, 3)
    }

    @Test
    fun `only what's new and opened in private mode is kept there`() {
        hidden.pin.set("x")
        hidden.keepPrivate(plain)
        (plain in hidden) shouldBe false
        hidden.setPrivateMode(true)
        hidden.keepPrivate(plain)
        (plain in hidden) shouldBe true
    }

    @Test
    fun `a category shows where its manga do`() {
        val categories = (0L..5L).map { Category(it, "c$it", it, 0) }
        fun ids(isPrivate: Boolean) = GetCategories.visibleCategories(
            categories = categories,
            withHidden = setOf(1, 2),
            withShown = setOf(2, 3),
            hiddenNames = setOf("c5"),
            isPrivateMode = isPrivate,
        ).map { it.id }
        // 1 has only private ones, 2 has both, 3 others, 4 is empty and 5 is empty but private
        ids(isPrivate = false).shouldContainExactly(0, 2, 3, 4)
        ids(isPrivate = true).shouldContainExactly(0, 1, 2, 5)
    }

    private fun known(id: Long, vararg genres: String) = manga(id, 7, *genres).copy(initialized = true)

    @Test
    fun `sources that have both are sorted manga by manga`() {
        hidden.rememberSources(listOf(9), listOf(7))
        val everyone = known(4, "Action", "Fantasy")
        val forAdults = known(5, "Romance", "Smut")
        val mature = known(6, "Mature")
        val silent = known(7)
        val notLoaded = manga(8, 7, "Action")
        val cameByAgain = notLoaded.copy(description = "About a farmer")

        hidden.pin.set("x")
        var rules = hidden.rules()
        rules.isSourceVisible(7) shouldBe true
        listOf(everyone, forAdults, mature, silent, notLoaded, cameByAgain).map(rules::isOffered)
            .shouldContainExactly(true, false, false, false, false, true)
        listOf(everyone, forAdults, mature, silent, notLoaded, cameByAgain).map(rules::isUnsure)
            .shouldContainExactly(false, false, false, false, true, false)

        hidden.setPrivateMode(true)
        rules = hidden.rules()
        listOf(everyone, forAdults, mature, silent, notLoaded, cameByAgain).map(rules::isOffered)
            .shouldContainExactly(false, true, true, true, true, false)
        // Other sources have everything there
        rules.isOffered(plain) shouldBe true

        hidden.decide(listOf(everyone), isHidden = true)
        hidden.decide(listOf(forAdults), isHidden = false)
        hidden.rules().isOffered(everyone) shouldBe true
        hidden.rules().isOffered(forAdults) shouldBe false
    }

    @Test
    fun `a source that turns out to have both isn't private as a whole any more`() {
        hidden.pin.set("x")
        hidden.isAdultSource(9) shouldBe true
        hidden.rememberSources(emptyList(), listOf(9))
        hidden.isAdultSource(9) shouldBe false
        hidden.isMixedSource(9) shouldBe true
        hidden.rememberSources(listOf(9), emptyList())
        hidden.isAdultSource(9) shouldBe true
        hidden.isMixedSource(9) shouldBe false
        // An extension that's gone is still known
        hidden.rememberSources(emptyList(), emptyList())
        hidden.isAdultSource(9) shouldBe true
    }

    @Test
    fun `the user has the last word about sources too`() {
        hidden.pin.set("x")
        hidden.setSourceHidden(9, isHidden = false)
        hidden.rules().isSourceVisible(9) shouldBe true
        // Still not everything, only what's surely for everyone
        hidden.rules().isOffered(fromAdultSource.copy(initialized = true)) shouldBe false
        hidden.rules().isOffered(manga(3, 9, "Comedy").copy(initialized = true)) shouldBe true
        // Also after the extension was loaded again
        hidden.rememberSources(listOf(9), emptyList())
        hidden.rules().isSourceVisible(9) shouldBe true

        hidden.setSourceHidden(1, isHidden = true)
        hidden.rules().isSourceVisible(1) shouldBe false
        hidden.rules().isOffered(plain) shouldBe false
        hidden.setSourceHidden(1, isHidden = false)
        hidden.rules().isOffered(plain) shouldBe true
    }

    @Test
    fun `others never get to see what's for adults, whatever the user decided`() {
        hidden.rememberSources(listOf(9), listOf(7))
        hidden.decide(listOf(adult), isHidden = false)
        hidden.isForAdults(1, adult.title, adult.genre) shouldBe true
        hidden.isForAdults(1, plain.title, plain.genre) shouldBe false
        hidden.isForAdults(9, plain.title, listOf("Comedy")) shouldBe true
        hidden.isForAdults(7, plain.title, listOf("Comedy")) shouldBe false
        hidden.isForAdults(7, plain.title, null) shouldBe true
    }
}
