package mihon.feature.pages

import androidx.lifecycle.viewModelScope
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.online.HttpSource
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import mihon.domain.source.interactor.UpdateMangaFromRemote
import mihon.domain.vault.HiddenManga
import mihon.feature.vault.TitleCheck
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import java.io.IOException
import java.util.Collections
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class HomeSourcesTest {

    private val mainThread = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val asked = Collections.synchronizedList(mutableListOf<Long>())

    private val hidden = HiddenManga(InMemoryPreferenceStore(), mockk(relaxed = true))
    private val sourcePreferences = SourcePreferences(InMemoryPreferenceStore())
    private val looked = Collections.synchronizedList(mutableListOf<Long>())

    /** Every second one is for adults. */
    private val details = mockk<UpdateMangaFromRemote> {
        coEvery { details(any()) } answers {
            val manga = firstArg<Manga>()
            looked += manga.id
            manga.copy(
                genre = if (manga.url.last() in
                    "02468"
                ) {
                    listOf("Comedy")
                } else {
                    listOf("Smut")
                },
                initialized = true,
            )
        }
    }
    private val downloadedOnly = InMemoryPreferenceStore().getBoolean("downloaded", false)

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(mainThread)
        sourcePreferences.enabledLanguages.set(setOf("en"))
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
        mainThread.close()
    }

    private fun source(number: Long, isDown: Boolean = false, language: String = "en") = mockk<HttpSource> {
        every { id } returns number
        every { name } returns "Source ${number.toString().padStart(3, '0')}"
        every { lang } returns language
        every { supportsLatest } returns true
        coEvery { getPopularManga(1) } answers {
            asked += number
            if (isDown) throw IOException("down")
            page("Popular", number)
        }
        coEvery { getLatestUpdates(1) } answers {
            // What an extension that's too old throws, which isn't an exception
            if (isDown) throw NoSuchMethodError("old")
            page("Latest", number)
        }
    }

    private fun page(kind: String, source: Long) = MangasPage(
        mangas = List(3) {
            SManga.create().apply {
                url = "/$kind/$source/$it"
                title = "$kind $source $it"
            }
        },
        hasNextPage = false,
    )

    private fun viewModel(sources: List<HttpSource>): PagesViewModel {
        val ids = AtomicLong()
        return PagesViewModel(
            getLibraryManga = mockk(relaxed = true) { coEvery { await() } returns emptyList() },
            getHistory = mockk(relaxed = true),
            getManga = mockk(),
            getNextChapters = mockk(),
            removeHistory = mockk(),
            networkToLocalManga = mockk<NetworkToLocalManga> {
                coEvery { this@mockk.invoke(any<List<Manga>>()) } answers {
                    firstArg<List<Manga>>().map { it.copy(id = ids.incrementAndGet()) }
                }
            },
            sourceManager = mockk<SourceManager> {
                every { this@mockk.sources } returns MutableStateFlow(sources)
                coEvery { getOnlineSources() } returns sources
                coEvery { this@mockk.get(any()) } answers { sources.find { it.id == firstArg() } }
            },
            sourcePreferences = sourcePreferences,
            basePreferences = mockk<BasePreferences> {
                every { downloadedOnly } returns this@HomeSourcesTest.downloadedOnly
            },
            downloadManager = mockk(),
            downloadCache = mockk(relaxed = true),
            hiddenManga = hidden,
            titleCheck = TitleCheck(hidden, details),
        )
    }

    private suspend fun PagesViewModel.await(condition: (Discovery) -> Boolean) =
        withTimeout(20.seconds) { discovery.first(condition) }

    private fun test(vararg sources: HttpSource, block: suspend PagesViewModel.() -> Unit) = runBlocking<Unit> {
        withContext(Dispatchers.Main) {
            val viewModel = viewModel(sources.toList()).apply { startDiscovery() }
            try {
                viewModel.block()
            } finally {
                // Nothing may still use the main thread when it's taken away
                viewModel.viewModelScope.coroutineContext.job.cancelAndJoin()
            }
        }
    }

    @Test
    fun `a hundred sources aren't all asked at once`() = test(*Array(100) { source(it + 1L) }) {
        val first = await { it.tried == Discovery.BATCH }
        first.sources.size shouldBe 100
        asked.shouldContainExactlyInAnyOrder((1L..10L).toList())
        loadMore()
        await { it.tried == 2 * Discovery.BATCH }
        asked.size shouldBe 20
        // Scrolled to, further down
        load(77)
        load(77)
        await { 77L in it.catalogs }
        asked.count { it == 77L } shouldBe 1
    }

    @Test
    fun `sources that are down make place for others`() =
        test(*Array(30) { source(it + 1L, isDown = it < 10) }) {
            val state = await { it.catalogs.size == Discovery.BATCH }
            state.failed.shouldContainExactlyInAnyOrder((1L..10L).toList())
            state.latest.size shouldBe 30
        }

    @Test
    fun `sources for adults are only asked in private mode`() {
        hidden.pin.set("x")
        hidden.rememberSources((1L..12L).toList(), emptyList())
        test(*Array(20) { source(it + 1L) }) {
            await { it.tried == 8 }.sources.map { it.id }.shouldContainExactlyInAnyOrder((13L..20L).toList())
            (1L..12L).forEach { asked shouldNotContain it }
            hidden.setPrivateMode(true)
            await { it.sources.size == 20 && it.catalogs.keys.containsAll((1L..10L).toList()) }
            hidden.setPrivateMode(false)
            await { it.sources.size == 8 }.catalogs.keys.none { it <= 12 } shouldBe true
        }
    }

    @Test
    fun `what a source with both has is split between the main app and private mode`() {
        hidden.pin.set("x")
        hidden.rememberSources(emptyList(), listOf(1L))
        test(source(1), source(2)) {
            val main = await { it.catalogs.size == 2 && it.catalogs.getValue(1).popular.size == 2 }
            main.catalogs.getValue(1).popular.map { it.title } shouldBe listOf("Popular 1 0", "Popular 1 2")
            main.catalogs.getValue(2).popular.size shouldBe 3
            looked.size shouldBe 6
            hidden.setPrivateMode(true)
            await { it.catalogs[1]?.popular?.map { manga -> manga.title } == listOf("Popular 1 1") }
                .catalogs.getValue(2).popular.size shouldBe 3
            // Nothing is looked up twice
            looked.size shouldBe 6
        }
    }

    @Test
    fun `what was loaded before a source was known to have both is sorted too`() = test(source(1)) {
        await { it.catalogs.size == 1 }.popular.size shouldBe 3
        looked.size shouldBe 0
        hidden.rememberSources(emptyList(), listOf(1L))
        await { it.popular.size == 2 }
    }

    @Test
    fun `without a PIN nothing for adults is shown either`() {
        hidden.rememberSources(listOf(2L), listOf(1L))
        test(source(1), source(2), source(3)) {
            val state = await { it.catalogs.size == 2 && it.catalogs.getValue(1).popular.size == 2 }
            state.sources.map { it.id } shouldBe listOf(1L, 3L)
            state.catalogs.getValue(1).latest.size shouldBe 2
            asked shouldNotContain 2L
        }
    }

    @Test
    fun `a row with little that's new goes on with what's popular`() {
        fun manga(ids: IntRange) = ids.map { Manga.create().copy(id = it.toLong()) }
        Catalog(1, popular = manga(2..9), latest = manga(1..2)).row.map { it.id } shouldBe (1L..9L).toList()
        Catalog(1, popular = manga(8..9), latest = manga(1..7)).row.map { it.id } shouldBe (1L..7L).toList()
    }

    @Test
    fun `other languages, turned off sources and offline mode are respected`() {
        sourcePreferences.disabledSources.set(setOf("2"))
        test(source(1), source(2), source(3, language = "fr")) {
            await { it.tried == 1 }.sources.map { it.id } shouldBe listOf(1L)
            downloadedOnly.set(true)
            await { it.sources.isEmpty() }.catalogs shouldBe emptyMap()
            asked shouldBe listOf(1L)
        }
    }

    @Test
    fun `refreshing asks again, and says when it's done`() = test(source(1), source(2, isDown = true)) {
        await { it.tried == 2 }
        refresh()
        isRefreshing.value shouldBe true
        await { it.round == 1 && it.tried == 2 }
        withTimeout(5.seconds) { isRefreshing.first { !it } }
        asked.shouldContainExactlyInAnyOrder(1L, 2L, 1L, 2L)
    }
}
