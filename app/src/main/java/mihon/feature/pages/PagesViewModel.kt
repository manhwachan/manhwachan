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
import eu.kanade.tachiyomi.source.online.HttpSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import logcat.LogPriority
import mihon.domain.manga.model.toDomainManga
import mihon.domain.vault.HiddenManga
import mihon.feature.vault.TitleCheck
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

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class PagesViewModel(
    private val getLibraryManga: GetLibraryManga,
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
    private val titleCheck: TitleCheck,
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

    private val mutableDiscovery = MutableStateFlow(Discovery())

    /** Without what belongs to the other side of private mode. */
    val discovery: StateFlow<Discovery> = combine(
        mutableDiscovery,
        hiddenManga.rulesAsFlow(),
        titleCheck.verdictsAsFlow(),
    ) { all, rules, verdicts ->
        val sources = all.sources.filter { rules.isSourceVisible(it.id) }
        val ids = sources.mapTo(HashSet()) { it.id }
        fun List<Manga>.shown() = filter(verdicts::isOffered)
        all.copy(
            sources = sources,
            catalogs = all.catalogs.filterKeys { it in ids }
                .mapValues { (_, it) -> it.copy(popular = it.popular.shown(), latest = it.latest.shown()) },
            failed = all.failed intersect ids,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, Discovery())

    private val mutableIsRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = mutableIsRefreshing

    // Only used on the main thread
    private val asked = mutableSetOf<Long>()
    private val slots = Semaphore(AT_ONCE)
    private val loads = CoroutineScope(
        viewModelScope.coroutineContext + SupervisorJob(viewModelScope.coroutineContext[Job]),
    )
    private var hasStarted = false

    fun startDiscovery() {
        if (hasStarted) return
        hasStarted = true
        // What was loaded before private mode was set up, or before a source was known to have things for adults
        viewModelScope.launch {
            hiddenManga.rulesAsFlow().drop(1).collect { mutableDiscovery.value.catalogs.values.forEach(::lookUp) }
        }
        viewModelScope.launch {
            homeSources().collect { sources ->
                val ids = sources.mapTo(HashSet()) { it.id }
                asked.retainAll(ids)
                mutableDiscovery.update { old ->
                    old.copy(
                        sources = sources,
                        catalogs = old.catalogs.filterKeys { it in ids },
                        failed = old.failed intersect ids,
                    )
                }
                if (sources.take(Discovery.BATCH).any { it.id !in asked }) loadMore()
            }
        }
    }

    /** Asks the next sources what they have, unless some still have to answer. */
    fun loadMore() {
        val state = mutableDiscovery.value
        if (state.tried < asked.size) return
        state.sources.filter { it.id !in asked }.take(Discovery.BATCH).forEach { load(it.id) }
    }

    fun load(sourceId: Long) {
        if (!asked.add(sourceId)) return
        loads.launch {
            val catalog = slots.withPermit { sourceManager.get(sourceId)?.let { catalog(it) } }
            // Mostly known by the time it shows up, so that little is added in between later on
            if (catalog != null) withTimeoutOrNull(MAX_LOOKUP_WAIT) { lookUp(catalog).join() }
            // Uninstalled or hidden in the meantime
            if (sourceId !in asked) return@launch
            mutableDiscovery.update {
                if (catalog == null) {
                    it.copy(failed = it.failed + sourceId)
                } else {
                    it.copy(catalogs = it.catalogs + (sourceId to catalog))
                }
            }
            val state = mutableDiscovery.value
            if (state.tried < asked.size) return@launch
            mutableIsRefreshing.value = false
            // Sources come and go, and a few that are down shouldn't leave the page empty
            if (state.catalogs.size < Discovery.BATCH / 2 && asked.size < MAX_TRIED) loadMore()
        }
    }

    fun refresh() {
        loads.coroutineContext.cancelChildren()
        asked.clear()
        titleCheck.retryFailed()
        mutableDiscovery.update { Discovery(it.sources, round = it.round + 1) }
        mutableIsRefreshing.value = mutableDiscovery.value.sources.isNotEmpty()
        loadMore()
    }

    /** Finds out which of the first ones are for adults, on sources that have both. */
    private fun lookUp(catalog: Catalog): Job = loads.launch {
        titleCheck.look(
            (catalog.latest.take(MAX_LOOKUPS) + catalog.popular.take(MAX_LOOKUPS)).distinctBy { it.id },
        )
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

    /** Those the user browsed last, pinned and reads from come first. */
    private fun homeSources(): Flow<List<HomeSource>> = combine(
        sourceManager.sources,
        hiddenManga.rulesAsFlow(),
        sourcePreferences.enabledLanguages.changes(),
        sourcePreferences.disabledSources.changes(),
        basePreferences.downloadedOnly.changes(),
    ) { _, rules, languages, disabled, downloadedOnly ->
        if (downloadedOnly) return@combine emptyList()
        val pinned = sourcePreferences.pinnedSources.get()
        val lastUsed = sourcePreferences.lastUsedSource.get()
        val inLibrary = getLibraryManga.await().groupingBy { it.manga.source }.eachCount()
        val sources = sourceManager.getOnlineSources()
            .filter { it.lang in languages && it.id.toString() !in disabled && rules.isSourceVisible(it.id) }
            .sortedWith(
                compareByDescending<HttpSource> { rules.isPrivateMode && hiddenManga.isAdultSource(it.id) }
                    .thenByDescending { rules.isPrivateMode && hiddenManga.isMixedSource(it.id) }
                    .thenByDescending { it.id == lastUsed }
                    .thenByDescending { it.id.toString() in pinned }
                    .thenByDescending { inLibrary[it.id] ?: 0 }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name },
            )
        val names = sources.groupingBy { it.name }.eachCount()
        sources.map {
            val isOneOfMany = names.getValue(it.name) > 1
            HomeSource(it.id, if (isOneOfMany) "${it.name} (${it.lang.uppercase()})" else it.name)
        }
    }
        .flowOn(Dispatchers.IO)
        .distinctUntilChanged()

    private suspend fun catalog(source: Source): Catalog? = withContext(Dispatchers.IO) {
        withTimeoutOrNull(MAX_WAIT) {
            val popular = async { source.page { getPopularManga(1) } }
            val latest = async { if (source.supportsLatest) source.page { getLatestUpdates(1) } else emptyList() }
            Catalog(source.id, popular.await(), latest.await())
                .takeIf { it.popular.isNotEmpty() || it.latest.isNotEmpty() }
        }
    }

    private suspend fun Source.page(request: suspend Source.() -> MangasPage): List<Manga> = try {
        networkToLocalManga(request().mangas.map { it.toDomainManga(id) }).distinctBy { it.id }
    } catch (e: Throwable) {
        currentCoroutineContext().ensureActive()
        // Extensions can throw anything; the page then does without
        logcat(LogPriority.WARN, e) { "Couldn't load $name for the home page" }
        emptyList()
    }

    private companion object {
        const val MAX_OTHERS = 100

        /** Sources loading at the same time. */
        const val AT_ONCE = 4

        /** Sources tried by themselves when those before them had nothing. */
        const val MAX_TRIED = 30
        val MAX_WAIT = 25.seconds

        /** Of each list. More than fits in a row. */
        const val MAX_LOOKUPS = 12
        val MAX_LOOKUP_WAIT = 8.seconds
    }
}
