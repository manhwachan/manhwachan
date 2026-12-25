package mihon.feature.pages

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.data.download.DownloadCache
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.MangasPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import logcat.LogPriority
import mihon.domain.manga.model.toDomainManga
import mihon.domain.vault.HiddenManga
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.history.interactor.RemoveHistory
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds

/**
 * What the user has.
 *
 * @property recent the last chapter read of each manga, latest first.
 * @property downloads manga with downloaded chapters and how many.
 */
@Immutable
data class Shelf(
    val library: List<LibraryManga> = emptyList(),
    val recent: List<HistoryWithRelations> = emptyList(),
    val downloads: List<Pair<Manga, Int>> = emptyList(),
    val isLoading: Boolean = false,
) {
    val authors: Map<Long, String> = library.mapNotNull { item -> item.manga.author?.let { item.id to it } }.toMap()

    val unreadCount: Int
        get() = library.count { it.unreadCount > 0 }

    /** Library manga with something new to read, latest first. */
    val updated: List<LibraryManga>
        get() = library.filter { it.unreadCount > 0 }.sortedByDescending { it.latestUpload }
}

/** What a source has to offer. */
@Immutable
data class Catalog(
    val sourceId: Long,
    val name: String,
    val popular: List<Manga>,
    val latest: List<Manga>,
)

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class PagesViewModel(
    getLibraryManga: GetLibraryManga,
    getHistory: GetHistory,
    private val getManga: GetManga,
    private val getNextChapters: GetNextChapters,
    private val removeHistory: RemoveHistory,
    private val networkToLocalManga: NetworkToLocalManga,
    private val sourceManager: SourceManager,
    private val sourcePreferences: SourcePreferences,
    private val basePreferences: BasePreferences,
    private val downloadManager: DownloadManager,
    downloadCache: DownloadCache,
    private val hiddenManga: HiddenManga,
) : ViewModel() {

    val shelf: StateFlow<Shelf> = combine(
        getLibraryManga.subscribe(),
        getHistory.subscribe(""),
        downloadCache.changes,
    ) { library, history, _ ->
        val recent = history.distinctBy { it.mangaId }
        Shelf(library, recent, downloads(library.map { it.manga }, recent))
    }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds.inWholeMilliseconds), Shelf(isLoading = true))

    private val mutableCatalog = MutableStateFlow<Catalog?>(null)

    /** Null while loading, and when there's no source or it can't be reached. */
    val catalog: StateFlow<Catalog?> = mutableCatalog

    private var hasAskedForCatalog = false

    fun loadCatalog() {
        if (hasAskedForCatalog) return
        hasAskedForCatalog = true
        viewModelScope.launch {
            preferredSource().collectLatest { source ->
                // Another one's manga mustn't stay behind when private mode ends
                if (mutableCatalog.value?.sourceId != source?.id) mutableCatalog.value = null
                if (source != null && !basePreferences.downloadedOnly.get()) mutableCatalog.value = catalog(source)
            }
        }
    }

    suspend fun chapterToContinue(history: HistoryWithRelations): Chapter? =
        getNextChapters.await(history.mangaId, history.chapterId, onlyUnread = false).firstOrNull()

    suspend fun chapterToContinue(manga: Manga): Chapter? = getNextChapters.await(manga.id).firstOrNull()
        ?: getNextChapters.await(manga.id, onlyUnread = false).firstOrNull()

    fun removeFromHistory(history: HistoryWithRelations, everything: Boolean) {
        viewModelScope.launch {
            if (everything) removeHistory.await(history.mangaId) else removeHistory.await(history)
        }
    }

    private suspend fun downloads(library: List<Manga>, recent: List<HistoryWithRelations>): List<Pair<Manga, Int>> {
        val known = library.mapTo(mutableSetOf()) { it.id }
        val others = recent.filter { it.mangaId !in known }.take(MAX_OTHERS).mapNotNull { getManga.await(it.mangaId) }
        val all = library + others
        val counts = downloadManager.getDownloadCounts(all)
        return all.mapNotNull { manga -> counts[manga.id]?.takeIf { it > 0 }?.let { manga to it } }
            .sortedBy { it.first.title.lowercase() }
    }

    /** The source the user browsed last, else a pinned one, else any that isn't hidden. */
    private fun preferredSource(): Flow<Source?> = combine(sourceManager.sources, hiddenManga.rulesAsFlow()) {
            _,
            rules,
        ->
        val online = sourceManager.getOnlineSources()
            .filter { rules.isSourceVisible(it.id) }
            .filter { it.id.toString() !in sourcePreferences.disabledSources.get() }
        val pinned = sourcePreferences.pinnedSources.get()
        online.find { it.id == sourcePreferences.lastUsedSource.get() }
            ?: online.find { it.id.toString() in pinned }
            ?: online.firstOrNull()
    }.distinctUntilChanged { old, new -> old?.id == new?.id }

    private suspend fun catalog(source: Source): Catalog? = withContext(Dispatchers.IO) {
        coroutineScope {
            val popular = async { source.page { getPopularManga(1) } }
            val latest = async { if (source.supportsLatest) source.page { getLatestUpdates(1) } else emptyList() }
            Catalog(source.id, source.name, popular.await(), latest.await())
                .takeIf { it.popular.isNotEmpty() || it.latest.isNotEmpty() }
        }
    }

    private suspend fun Source.page(request: suspend Source.() -> MangasPage): List<Manga> = try {
        networkToLocalManga(request().mangas.map { it.toDomainManga(id) }).distinctBy { it.id }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        // Extensions can throw anything; the page then does without
        logcat(LogPriority.WARN, e) { "Couldn't load $name for the home page" }
        emptyList()
    }

    private companion object {
        const val MAX_OTHERS = 100
    }
}
