package mihon.feature.sync

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.data.backup.create.BackupOptions
import eu.kanade.tachiyomi.data.backup.create.creators.ExtensionStoresBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.MangaBackupCreator
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.restore.restorers.CategoriesRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.ExtensionStoreRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.MangaRestorer
import eu.kanade.tachiyomi.data.download.DownloadCache
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.source.online.HttpSource
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer
import kotlinx.serialization.protobuf.ProtoBuf
import logcat.LogPriority
import mihon.domain.vault.HiddenManga
import mihon.feature.sync.cloud.CloudDocument
import mihon.feature.sync.cloud.CloudException
import mihon.feature.sync.cloud.CloudWrite
import mihon.feature.sync.cloud.FirestoreApi
import okio.ByteString.Companion.toByteString
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.chapter.model.ChapterUpdate
import tachiyomi.domain.chapter.repository.ChapterRepository
import tachiyomi.domain.history.repository.HistoryRepository
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaUpdate
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.source.repository.StubSourceRepository
import tachiyomi.domain.source.service.SourceManager
import kotlin.time.Clock

/** Keeps the library, reading history and download list the same between this device and the signed in account. */
@Inject
@SingleIn(AppScope::class)
class SyncManager(
    private val firestore: FirestoreApi,
    private val accountManager: AccountManager,
    private val preferences: SyncPreferences,
    private val stateStore: SyncStateStore,
    private val protoBuf: ProtoBuf,
    private val mangaRepository: MangaRepository,
    private val chapterRepository: ChapterRepository,
    private val historyRepository: HistoryRepository,
    private val getCategories: GetCategories,
    private val sourceManager: SourceManager,
    private val stubSourceRepository: StubSourceRepository,
    private val mangaBackupCreator: MangaBackupCreator,
    private val mangaRestorer: MangaRestorer,
    private val categoriesRestorer: CategoriesRestorer,
    private val extensionStoresBackupCreator: ExtensionStoresBackupCreator,
    private val extensionStoreRestorer: ExtensionStoreRestorer,
    private val downloadManager: DownloadManager,
    private val downloadCache: DownloadCache,
    private val hiddenManga: HiddenManga,
) {
    private val mutex = Mutex()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing = _isSyncing.asStateFlow()

    suspend fun sync() = mutex.withLock {
        if (!accountManager.isSignedIn) throw CloudException.SignedOut()
        // Waits for the user to agree to put this library into another account
        if (accountManager.isLibraryFromOtherAccount) return@withLock

        _isSyncing.value = true
        try {
            val userId = preferences.userId.get()
            preferences.libraryOwner.set(userId)
            Run(userId, stateStore.load(userId)).sync()
            preferences.lastSync.set(Clock.System.now().toEpochMilliseconds())
        } finally {
            _isSyncing.value = false
        }
    }

    suspend fun downloadListText(): String =
        SyncRules.downloadListText(stateStore.load(preferences.userId.get()).downloads.values)

    /** Marks everything in the account's download list to be downloaded on this device. */
    suspend fun requestAllDownloads() = mutex.withLock {
        updateState { state ->
            state.copy(downloads = state.downloads.mapValues { (_, it) -> it.copy(pending = it.account - it.device) })
        }
    }

    /**
     * Queues the chapters still to be downloaded again. The ones whose extension isn't installed, or that aren't in
     * the library yet, wait for a later call.
     */
    suspend fun queuePendingDownloads() = mutex.withLock {
        if (!accountManager.isSignedIn) return@withLock
        var queuedAny = false
        updateState { state ->
            val downloads = state.downloads.mapValues { (_, entry) ->
                if (entry.pending.isEmpty() || sourceManager.get(entry.source) !is HttpSource) return@mapValues entry
                val manga = mangaRepository.getMangaByUrlAndSourceId(entry.url, entry.source)
                    ?: return@mapValues entry
                val chapters = chapterRepository.getChapterByMangaId(manga.id).filter { it.url in entry.pending }
                if (chapters.isEmpty()) return@mapValues entry
                downloadManager.downloadChapters(manga, chapters, autoStart = false)
                queuedAny = true
                entry.copy(pending = entry.pending - chapters.mapTo(HashSet()) { it.url })
            }
            state.copy(downloads = downloads)
        }
        if (queuedAny) downloadManager.startDownloads()
    }

    private suspend fun updateState(block: suspend (SyncState) -> SyncState) {
        val userId = preferences.userId.get().ifEmpty { return }
        val state = stateStore.load(userId)
        val updated = block(state)
        if (updated != state) stateStore.save(userId, updated)
    }

    private inner class Run(private val userId: String, private var state: SyncState) {

        private val manga = state.manga.toMutableMap()
        private val downloads = state.downloads.toMutableMap()

        suspend fun sync() {
            repeat(MAX_ATTEMPTS) { attempt ->
                try {
                    pullStores()
                    pullManga()
                    pullDownloads()
                    pushStores()
                    pushManga()
                    pushDownloads()
                    finish()
                    return
                } catch (e: CloudException.Conflict) {
                    // Another device got there first, so take what it stored and try again
                    save()
                    if (attempt == MAX_ATTEMPTS - 1) throw e
                }
            }
        }

        private suspend fun finish() {
            if (!state.firstSyncDone) {
                preferences.offerRedownload.set(downloads.values.sumOf { (it.account - it.device).size })
            }
            state = state.copy(firstSyncDone = true)
            save()
        }

        private suspend fun save() {
            state = state.copy(manga = manga.toMap(), downloads = downloads.toMap())
            stateStore.save(userId, state)
        }

        // region Extension stores

        private suspend fun pullStores() {
            val document = firestore.get(SETTINGS, STORES_ID) ?: return
            if (document.updateTime == state.storesUpdateTime) return
            val stores = decodeOrNull(SyncedStores.serializer(), document.payload)?.stores.orEmpty()
            val existing = extensionStoresBackupCreator().mapTo(HashSet()) { it.indexUrl }
            stores.filter { it.indexUrl !in existing }.forEach { extensionStoreRestorer(it) }
            state = state.copy(storesUpdateTime = document.updateTime)
        }

        private suspend fun pushStores() {
            val stores = extensionStoresBackupCreator().sortedBy { it.indexUrl }
            val payload = protoBuf.encodeToByteArray(SyncedStores.serializer(), SyncedStores(stores))
            val fingerprint = payload.toByteString().sha256().hex()
            if (fingerprint == state.storesFingerprint || stores.isEmpty()) return
            val write = CloudWrite(SETTINGS, STORES_ID, SyncRules.compress(payload), state.storesUpdateTime)
            val updateTime = firestore.commit(listOf(write)).single()
            state = state.copy(storesFingerprint = fingerprint, storesUpdateTime = updateTime)
        }

        // endregion

        // region Manga

        private suspend fun pullManga() {
            firestore.changes(MANGA, state.mangaCursor) { page ->
                val entries = page
                    .filter { manga[it.id]?.updateTime != it.updateTime }
                    .mapNotNull { document ->
                        decodeOrNull(SyncedManga.serializer(), document.payload)?.let { document to it }
                    }

                categoriesRestorer(
                    entries.flatMap { (_, entry) -> entry.categories }
                        .distinct()
                        .mapIndexed { index, name -> BackupCategory(name = name, order = index.toLong()) },
                )
                entries.forEach { (document, entry) ->
                    currentCoroutineContext().ensureActive()
                    pull(document, entry)
                }
                state = state.copy(mangaCursor = page.last().changedAt)
                save()
            }
        }

        private suspend fun pull(document: CloudDocument, entry: SyncedManga) {
            val remote = entry.manga
            if (entry.sourceName.isNotBlank() &&
                sourceManager.get(remote.source) == null &&
                stubSourceRepository.getStubSource(remote.source) == null
            ) {
                stubSourceRepository.upsertStubSource(remote.source, lang = "", name = entry.sourceName)
            }

            // Read right before writing, so what the user does during a long sync counts as a change of theirs
            val before = mangaRepository.getMangaByUrlAndSourceId(remote.url, remote.source)
            val local = before?.let { snapshot(listOf(it)).single() }
            val plan = SyncRules.planPull(
                state = manga[document.id],
                localFingerprint = local?.let(SyncRules::fingerprint),
                localFavorite = before?.favorite ?: false,
                accountFavorite = remote.favorite,
            )

            // The restorer replaces the categories a manga is in, so a merge has to name the ones from both sides
            val localCategories = if (plan is PullPlan.Merge) local?.categories.orEmpty() else emptyList()
            val categories = (entry.categories + localCategories).distinct()
                .mapIndexed { index, name -> BackupCategory(name = name, order = index.toLong()) }
            remote.categories = categories.map { it.order }
            // Before it's in the library, so that it doesn't show up there even for a moment
            SyncRules.isHidden(plan, hiddenManga.decision(remote.source, remote.url), entry.hidden)
                ?.let { hiddenManga.decide(remote.source, remote.url, it) }
            mangaRestorer.restore(listOf(remote), categories)

            val restored = mangaRepository.getMangaByUrlAndSourceId(remote.url, remote.source) ?: return
            val favorite = when (plan) {
                PullPlan.TakeAccount -> remote.favorite
                is PullPlan.Merge -> plan.favorite
            }
            if (plan is PullPlan.TakeAccount) {
                takeAccountState(restored, entry)
            } else if (restored.notes.isBlank() && remote.notes.isNotBlank()) {
                mangaRepository.update(MangaUpdate(restored.id) { notes = remote.notes })
            }
            if (restored.favorite && !favorite) {
                mangaRepository.update(MangaUpdate(restored.id) { favoriteAt = null })
            }

            val after = mangaRepository.getMangaById(restored.id)
            val result = snapshot(listOf(after)).single()
            val fingerprint = SyncRules.fingerprint(result)
            val needsUpload = (plan is PullPlan.Merge && fingerprint != SyncRules.fingerprint(entry)) ||
                (result.hidden != null && result.hidden != entry.hidden)
            manga[document.id] = MangaState(
                source = remote.source,
                url = remote.url,
                // Nothing matches an empty one, so the merged result is uploaded
                fingerprint = if (needsUpload) "" else fingerprint,
                favorite = favorite,
                updateTime = document.updateTime,
            )
        }

        /** The restorer only ever adds progress, so this also brings over what was undone, such as marking unread. */
        private suspend fun takeAccountState(restored: Manga, entry: SyncedManga) {
            val remote = entry.manga
            mangaRepository.update(
                MangaUpdate(restored.id) {
                    viewerFlags = (remote.viewer_flags ?: remote.viewer).toLong()
                    chapterFlags = remote.chapterFlags.toLong()
                    notes = remote.notes
                },
            )
            if (entry.categories.isEmpty()) mangaRepository.setMangaCategories(restored.id, emptyList())
            mangaRepository.setExcludedScanlators(restored.id, remote.excludedScanlators.toSet())

            val remoteChapters = remote.chapters.associateBy { it.url }
            val updates = chapterRepository.getChapterByMangaId(restored.id).mapNotNull { chapter ->
                val wanted = remoteChapters[chapter.url]?.toChapterImpl() ?: return@mapNotNull null
                if (chapter.read == wanted.read &&
                    chapter.bookmark == wanted.bookmark &&
                    chapter.lastPageRead == wanted.lastPageRead
                ) {
                    return@mapNotNull null
                }
                ChapterUpdate(chapter.id) {
                    read = wanted.read
                    bookmark = wanted.bookmark
                    lastPageRead = wanted.lastPageRead
                }
            }
            if (updates.isNotEmpty()) chapterRepository.updateAll(updates)

            // Otherwise this device would bring back history that was deleted on another
            val remoteHistory = remote.history.mapTo(HashSet()) { it.url }
            val urls = chapterRepository.getChapterByMangaId(restored.id).associate { it.id to it.url }
            val deleted = historyRepository.getHistoryByMangaId(restored.id)
                .filter { it.readAt != null && urls[it.chapterId] !in remoteHistory }
            deleted.forEach { historyRepository.resetHistory(it.id) }
            if (deleted.isNotEmpty()) historyRepository.deleteResetHistory()
        }

        private suspend fun pushManga() {
            val library = syncableManga()
            val seen = HashSet<String>()

            library.chunked(CHUNK_SIZE).forEach { chunk ->
                val changed = snapshot(chunk).mapNotNull { entry ->
                    val id = SyncRules.documentId(entry.manga.source, entry.manga.url)
                    seen += id
                    val fingerprint = SyncRules.fingerprint(entry)
                    if (manga[id]?.fingerprint == fingerprint) null else Change(id, entry, fingerprint)
                }
                push(changed)
            }

            // Gone from this device's database after being taken out of the library
            val removed = manga.filter { (id, known) -> id !in seen && known.favorite }.mapNotNull { (id, known) ->
                if (mangaRepository.getMangaByUrlAndSourceId(known.url, known.source) != null) return@mapNotNull null
                val stored = firestore.get(MANGA, id) ?: return@mapNotNull null
                if (stored.updateTime != known.updateTime) return@mapNotNull null
                val entry = decodeOrNull(SyncedManga.serializer(), stored.payload) ?: return@mapNotNull null
                entry.manga.favorite = false
                Change(id, entry, SyncRules.fingerprint(entry))
            }
            push(removed)
        }

        private suspend fun push(changes: List<Change>) {
            val writes = changes.map {
                val payload = encode(SyncedManga.serializer(), it.entry)
                it to CloudWrite(MANGA, it.id, payload, manga[it.id]?.updateTime)
            }
            commitAll(writes) { change, updateTime ->
                manga[change.id] = MangaState(
                    source = change.entry.manga.source,
                    url = change.entry.manga.url,
                    fingerprint = change.fingerprint,
                    favorite = change.entry.manga.favorite,
                    updateTime = updateTime,
                )
            }
        }

        /** The library, whatever else has been read, and what has been synced before but isn't either anymore. */
        private suspend fun syncableManga(): List<Manga> {
            val current = (mangaRepository.getFavorites() + mangaRepository.getReadMangaNotInLibrary())
                .filter { it.source != LOCAL_SOURCE_ID }
            val ids = current.mapTo(HashSet()) { SyncRules.documentId(it.source, it.url) }
            val others = manga.filterKeys { it !in ids }.values
                .mapNotNull { mangaRepository.getMangaByUrlAndSourceId(it.url, it.source) }
            return current + others
        }

        private suspend fun snapshot(mangas: List<Manga>): List<SyncedManga> {
            val names = getCategories.await().filterNot(Category::isSystemCategory).associate { it.order to it.name }
            val rules = hiddenManga.rules()
            val private = mangas.filter(rules::isHidden).mapTo(HashSet()) { it.source to it.url }
            return buildList {
                mangaBackupCreator(mangas, BackupOptions()).collect { backup: BackupManga ->
                    val categories = backup.categories.mapNotNull(names::get)
                    backup.categories = emptyList()
                    add(
                        SyncedManga(
                            manga = backup,
                            categories = categories,
                            sourceName = sourceManager.getOrStub(backup.source).name,
                            // Other devices don't have to work out again what's for adults
                            hidden = if ((backup.source to backup.url) in private) {
                                true
                            } else {
                                hiddenManga.decision(backup.source, backup.url)
                            },
                        ),
                    )
                }
            }
        }

        // endregion

        // region Download list

        private suspend fun pullDownloads() {
            firestore.changes(DOWNLOADS, state.downloadsCursor) { page ->
                page.filter { downloads[it.id]?.updateTime != it.updateTime }.forEach { document ->
                    val entry = decodeOrNull(SyncedDownloads.serializer(), document.payload) ?: return@forEach
                    val known = downloads[document.id]
                    val account = entry.chapters.toSet()
                    downloads[document.id] = DownloadState(
                        source = entry.source,
                        url = entry.url,
                        title = entry.title,
                        account = account,
                        device = known?.device.orEmpty(),
                        pending = known?.pending.orEmpty() intersect account,
                        updateTime = document.updateTime,
                    )
                }
                state = state.copy(downloadsCursor = page.last().changedAt)
                save()
            }
        }

        private suspend fun pushDownloads() {
            downloadCache.isInitializing.first { !it }
            // No downloads at all is what missing storage or a moved folder looks like
            val canRemove = downloadManager.getDownloadCount() > 0

            val library = syncableManga().associateBy { SyncRules.documentId(it.source, it.url) }
            val counts = downloadManager.getDownloadCounts(library.values.toList())
            val writes = library.mapNotNull { (id, manga) ->
                val known = downloads[id]
                val count = counts[manga.id] ?: 0
                if (count == 0 && known?.device.isNullOrEmpty()) return@mapNotNull null

                val onDevice = if (count == 0) {
                    emptySet()
                } else {
                    val chapters = chapterRepository.getChapterByMangaId(manga.id)
                    val ids = downloadManager.getDownloadedChapterIds(chapters, manga)
                    chapters.filter { it.id in ids }.mapTo(HashSet()) { it.url }
                }
                val previous = known?.device.orEmpty()
                val account = SyncRules.mergeDownloads(known?.account.orEmpty(), previous, onDevice, canRemove)
                val updated = DownloadState(
                    source = manga.source,
                    url = manga.url,
                    title = manga.title,
                    account = account,
                    // Also when everything is gone, so that it can be downloaded again and isn't taken for deleted later
                    device = onDevice,
                    pending = known?.pending.orEmpty() - onDevice,
                    updateTime = known?.updateTime,
                )
                if (account == known?.account.orEmpty()) {
                    downloads[id] = updated
                    return@mapNotNull null
                }
                val entry = SyncedDownloads(manga.source, manga.url, manga.title, account.sorted())
                val payload = encode(SyncedDownloads.serializer(), entry)
                (id to updated) to CloudWrite(DOWNLOADS, id, payload, known?.updateTime)
            }
            commitAll(writes) { (id, updated), updateTime ->
                downloads[id] = updated.copy(updateTime = updateTime)
            }
        }

        // endregion

        private suspend fun <T> commitAll(writes: List<Pair<T, CloudWrite>>, onStored: (T, String) -> Unit) {
            var batch = mutableListOf<Pair<T, CloudWrite>>()
            var size = 0

            suspend fun flush() {
                if (batch.isEmpty()) return
                currentCoroutineContext().ensureActive()
                val stored = try {
                    firestore.commit(batch.map { it.second })
                } catch (e: CloudException.Conflict) {
                    forgetDeleted(batch.map { it.second })
                    throw e
                }
                batch.zip(stored).forEach { (write, updateTime) -> onStored(write.first, updateTime) }
                save()
                batch = mutableListOf()
                size = 0
            }

            writes.forEach { write ->
                val bytes = write.second.payload.size
                if (bytes > MAX_DOCUMENT_BYTES) {
                    // It would be refused along with everything else in its batch
                    logcat(LogPriority.WARN) { "Skipped ${write.second.collection}/${write.second.id}: $bytes bytes" }
                    return@forEach
                }
                if (batch.size == MAX_BATCH_WRITES || size + bytes > MAX_BATCH_BYTES) flush()
                batch += write
                size += bytes
            }
            flush()
        }

        /** A document that's gone from the account never shows up as a change, so it would conflict every time. */
        private suspend fun forgetDeleted(writes: List<CloudWrite>) {
            writes.filter { it.replaces != null && firestore.get(it.collection, it.id) == null }.forEach { write ->
                when (write.collection) {
                    MANGA -> manga -= write.id
                    DOWNLOADS -> downloads.computeIfPresent(write.id) { _, it -> it.copy(updateTime = null) }
                }
            }
        }
    }

    private class Change(val id: String, val entry: SyncedManga, val fingerprint: String)

    private fun <T> encode(serializer: KSerializer<T>, value: T) =
        SyncRules.compress(protoBuf.encodeToByteArray(serializer, value))

    /** Null for a document that can't be read, so that it doesn't keep all the others from syncing. */
    private fun <T> decodeOrNull(serializer: KSerializer<T>, payload: ByteArray): T? = try {
        protoBuf.decodeFromByteArray(serializer, SyncRules.decompress(payload))
    } catch (e: Exception) {
        logcat(LogPriority.ERROR, e) { "Unreadable document in the account" }
        null
    }

    private companion object {
        const val MANGA = "manga"
        const val DOWNLOADS = "downloads"
        const val SETTINGS = "settings"
        const val STORES_ID = "extensionStores"

        const val LOCAL_SOURCE_ID = 0L
        const val CHUNK_SIZE = 100
        const val MAX_ATTEMPTS = 3
        const val MAX_BATCH_WRITES = 100
        const val MAX_BATCH_BYTES = 4 * 1024 * 1024

        // Firestore takes up to 1 MiB, including the names and times stored with the payload
        const val MAX_DOCUMENT_BYTES = 1_000_000
    }
}
