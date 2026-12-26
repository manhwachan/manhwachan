package mihon.feature.vault

import androidx.paging.PagingSource.LoadParams
import androidx.paging.PagingSource.LoadResult
import androidx.paging.PagingState
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import mihon.domain.source.interactor.UpdateMangaFromRemote
import mihon.domain.vault.HiddenManga
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.repository.SourcePagingSource
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SortedPagingSourceTest {

    private val hidden = HiddenManga(InMemoryPreferenceStore(), mockk()).apply {
        rememberSources(emptyList(), listOf(1))
        pin.set("x")
    }

    private var looked = 0

    private fun titles(genre: suspend (Manga) -> String) = TitleCheck(
        hidden,
        mockk<UpdateMangaFromRemote> {
            coEvery { details(any()) } coAnswers {
                looked++
                firstArg<Manga>().let { it.copy(genre = listOf(genre(it)), initialized = true) }
            }
        },
    )

    private fun pages(source: Long = 1, isDown: Boolean = false) = object : SourcePagingSource() {
        override suspend fun load(params: LoadParams<Long>): LoadResult<Long, Manga> {
            if (isDown) return LoadResult.Error(IOException("down"))
            val page = params.key ?: 1
            val manga = List(20) {
                val id = page * 100 + it
                Manga.create().copy(id = id, source = source, url = "/$id", title = "Manga $id")
            }
            return LoadResult.Page(manga, prevKey = null, nextKey = page + 1)
        }

        override fun getRefreshKey(state: PagingState<Long, Manga>): Long? = null
    }

    private suspend fun SortedPagingSource.page(number: Long) =
        load(LoadParams.Append(number, 25, false)).shouldBeInstanceOf<LoadResult.Page<Long, Manga>>()

    private fun CoroutineScope.sorted(titles: TitleCheck, source: Long = 1) =
        SortedPagingSource(pages(source), titles, this)

    @Test
    fun `a page only has what belongs to the side that's open`() = runTest {
        val titles = titles { if (it.id % 2 == 0L) "Comedy" else "Smut" }
        backgroundScope.sorted(titles).page(1).data.map { it.id } shouldBe (100L..118L step 2).toList()
        looked shouldBe 20
        hidden.setPrivateMode(true)
        backgroundScope.sorted(titles).page(1).data.map { it.id } shouldBe (101L..119L step 2).toList()
        looked shouldBe 20
    }

    @Test
    fun `only sources that have both are looked up`() = runTest {
        val titles = titles { "Smut" }
        backgroundScope.sorted(titles, source = 2).page(1).data.size shouldBe 20
        looked shouldBe 0
    }

    @Test
    fun `it's the same without a PIN, and when only the kind of comic is said`() = runTest {
        hidden.pin.delete()
        val titles = titles { if (it.id % 2 == 0L) "Comedy" else "Manga" }
        backgroundScope.sorted(titles).page(1).data.map { it.id } shouldBe (100L..118L step 2).toList()
        looked shouldBe 20
    }

    @Test
    fun `slow sources show what's known and the rest later`() = runTest {
        val titles = titles {
            delay(3_000)
            "Comedy"
        }
        val data = backgroundScope.sorted(titles).page(1).data
        (currentTime <= 7_000) shouldBe true
        data.size shouldBe 20
        val first = titles.verdicts()
        val shown = data.takeWhile(first::isOffered).size
        (shown in 4..12) shouldBe true
        data.drop(shown).none(first::isOffered) shouldBe true
        titles.verdictsAsFlow(1).first { data.all(it::isOffered) }
    }

    @Test
    fun `it waits for something to show, and gives up on what never comes`() = runTest {
        val titles = titles {
            if (it.id == 119L) "Comedy" else awaitCancellation()
        }
        backgroundScope.sorted(titles).page(1).data.filter(titles.verdicts()::isOffered).map { it.id } shouldBe
            listOf(119L)
        // Those that couldn't be loaded might be for adults
        hidden.setPrivateMode(true)
        backgroundScope.sorted(titles).page(1).data.size shouldBe 19
    }

    @Test
    fun `it stops after many pages without anything`() = runTest {
        val sorted = backgroundScope.sorted(titles { "Smut" })
        val keys = (1L..8L).map { sorted.page(it).nextKey }
        keys.dropLast(1) shouldBe (2L..8L).toList()
        keys.last() shouldBe null
    }

    @Test
    fun `errors are passed on`() = runTest {
        SortedPagingSource(pages(isDown = true), titles { "Comedy" }, backgroundScope)
            .load(LoadParams.Refresh(null, 25, false))
            .shouldBeInstanceOf<LoadResult.Error<Long, Manga>>()
    }

    @Test
    fun `searching shows results as they are found out`() = runTest {
        val titles = titles { if (it.id == 1L) "Comedy" else "Smut" }
        val found = List(15) { Manga.create().copy(id = it + 1L, source = 1, url = "/$it", title = "$it") }
        titles.offered(found, atMost = 10).first { it.isNotEmpty() }.map { it.id } shouldBe listOf(1L)
        looked shouldBe 10
    }
}
