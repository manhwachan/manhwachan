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
    private val hidden = HiddenManga(InMemoryPreferenceStore(), repository).apply { rememberAdultSources(listOf(9)) }

    private suspend fun visible() = hidden.visible(flowOf(all)) { it }.first().map { it.id }
    private suspend fun visibleById() = hidden.visibleById(flowOf(listOf(1L, 2L, 3L))) { it }.first()

    @Test
    fun `nothing changes until there is a PIN`() = runBlocking<Unit> {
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
}
