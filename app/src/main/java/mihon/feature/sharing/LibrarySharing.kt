package mihon.feature.sharing

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.BackupDecoder
import eu.kanade.tachiyomi.data.backup.BackupWriter
import eu.kanade.tachiyomi.data.backup.create.BackupOptions
import eu.kanade.tachiyomi.data.backup.create.creators.MangaBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.SourcesBackupCreator
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupSharedExtension
import eu.kanade.tachiyomi.data.backup.models.BackupSharedLibrary
import eu.kanade.tachiyomi.data.backup.restore.restorers.CombineRules
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.util.storage.getUriCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoBuf
import kotlinx.serialization.protobuf.ProtoNumber
import mihon.domain.extension.interactor.AddExtensionStore
import mihon.domain.extension.interactor.GetExtensionStores
import mihon.domain.extension.model.ContentWarning
import mihon.domain.vault.HiddenManga
import mihon.feature.extensions.ExtensionImporter
import okio.buffer
import okio.gzip
import okio.sink
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.repository.MangaRepository
import java.io.File
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

/**
 * What's in a file that someone sent.
 *
 * @property titles of the manga that aren't in this library yet.
 * @property missing the extensions that aren't installed here.
 */
@Immutable
data class ReceivedLibrary(
    val file: Uri,
    val isShared: Boolean,
    val titles: List<String>,
    val owned: Int,
    val missing: List<BackupSharedExtension>,
)

/** Makes a file of the library to give to someone else, and reads the one they gave. */
@Inject
class LibrarySharing(
    private val context: Context,
    private val parser: ProtoBuf,
    private val backupDecoder: BackupDecoder,
    private val mangaRepository: MangaRepository,
    private val mangaBackupCreator: MangaBackupCreator,
    private val sourcesBackupCreator: SourcesBackupCreator,
    private val extensionManager: ExtensionManager,
    private val importer: ExtensionImporter,
    private val getExtensionStores: GetExtensionStores,
    private val addExtensionStore: AddExtensionStore,
    private val hiddenManga: HiddenManga,
) {
    private val folder get() = File(context.cacheDir, "shared_library").apply { mkdirs() }

    // Files on this device are no use to anyone else
    private suspend fun library(): List<Manga> = mangaRepository.getFavorites().filter { it.source != LOCAL_SOURCE_ID }

    /** [library] without what's private or for adults. */
    private suspend fun shareable(): List<Manga> {
        extensionManager.adultSources().rememberIn(hiddenManga)
        return library().filterNot {
            it in hiddenManga || hiddenManga.isForAdults(it.source, it.title, it.genre, it.description)
        }
    }

    /** Those with anything for adults only if something of [shareable] is from there. */
    private suspend fun shareableExtensions(): List<Extension.Loaded> {
        val used = shareable().mapTo(HashSet()) { it.source }
        return extensionManager.getLoadedExtensions().filter { extension ->
            extension.contentWarning != ContentWarning.NSFW || extension.sources.any { it.id in used }
        }
    }

    /** How many manga and extensions there are to share. */
    suspend fun count(): Pair<Int, Int> = shareable().size to shareableExtensions().size

    suspend fun createFile(): Uri = withContext(Dispatchers.IO) {
        val file = File(folder, FILE_NAME)
        val options = BackupOptions(categories = false, tracking = false, history = false)
        val extensions = shareableExtensions()
            .map { BackupSharedExtension(it.pkgName, it.name, it.store?.indexUrl.orEmpty()) }
        file.sink().gzip().buffer().use { sink ->
            val writer = BackupWriter(sink, parser)
            val sources = mutableSetOf<Long>()
            val now = Clock.System.now().toEpochMilliseconds()
            mangaBackupCreator(shareable(), options).collect { manga ->
                // Also left out by whoever opens it, but what's private shouldn't leave this device at all
                CombineRules.shared(listOf(manga), now).forEach(writer::writeEntry)
                sources += manga.source
            }
            writer.writeMetadata(
                Backup(
                    backupManga = emptyList(),
                    backupSources = sourcesBackupCreator(sources),
                    sharedLibrary = BackupSharedLibrary(extensions),
                ),
            )
        }
        file.getUriCompat(context)
    }

    /** @throws IOException if it's something else. */
    suspend fun open(uri: Uri): ReceivedLibrary = withContext(Dispatchers.IO) {
        // The app it came from only lends it for as long as this one is open
        val copy = File(folder, "received_${Clock.System.now().toEpochMilliseconds()}")
        folder.listFiles { file -> file.name.startsWith("received_") }.orEmpty().sorted().dropLast(1)
            .forEach { it.delete() }
        val input = try {
            context.contentResolver.openInputStream(uri)
        } catch (e: SecurityException) {
            throw IOException(e)
        } ?: throw IOException("Nothing at $uri")
        input.use { from -> copy.outputStream().use { from.copyTo(it) } }

        val file = Uri.fromFile(copy)
        val manga = mutableListOf<SharedManga>()
        val shared = backupDecoder.decodeMetadata(file, SharedManga.serializer()) { if (it.favorite) manga += it }
            .backup.sharedLibrary
        val owned = library().mapTo(HashSet()) { it.source to it.url }
        val new = manga.filter { (it.source to it.url) !in owned }
        val installed = (extensionManager.getLoadedExtensions() + extensionManager.getNotLoadedExtensions())
            .mapTo(HashSet()) { it.pkgName }
        ReceivedLibrary(
            file = file,
            isShared = shared != null,
            titles = new.map { it.title },
            owned = manga.size - new.size,
            missing = shared?.extensions.orEmpty().filter { it.pkgName !in installed }.distinctBy { it.pkgName },
        )
    }

    var installsInApp: Boolean?
        get() = importer.installsInApp
        set(value) {
            importer.installsInApp = value
        }

    /**
     * Installs [extensions], adding the stores they come from.
     *
     * @return the ones that couldn't be.
     */
    suspend fun install(
        extensions: List<BackupSharedExtension>,
        onProgress: (done: Int) -> Unit,
    ): List<BackupSharedExtension> = withContext(Dispatchers.IO) {
        val known = getExtensionStores.get().mapTo(HashSet()) { it.indexUrl }
        // By address, so that the key its extensions have to be signed with comes from the store and not the file
        extensions.map { it.storeUrl }.distinct()
            .filter { it.startsWith("https://") && it !in known }
            .forEach { addExtensionStore(it) }

        extensionManager.findAvailableExtensions()
        val wanted = extensions.mapTo(HashSet()) { it.pkgName }
        val available = withTimeoutOrNull(3.seconds) {
            extensionManager.availableExtensionsFlow.first { found ->
                found.mapTo(HashSet()) { it.pkgName }.containsAll(wanted)
            }
        } ?: extensionManager.availableExtensionsFlow.value

        val listings = extensions.mapNotNull { listing(it, available) }
        val failed = importer.install(listings, onProgress).mapTo(HashSet()) { it.pkgName }
        val found = listings.mapTo(HashSet()) { it.pkgName }
        extensions.filter { it.pkgName !in found || it.pkgName in failed }
    }

    // Only the fields shown, so that the chapters are skipped
    @Serializable
    private class SharedManga(
        @ProtoNumber(1) val source: Long,
        @ProtoNumber(2) val url: String,
        @ProtoNumber(3) val title: String = "",
        @ProtoNumber(100) val favorite: Boolean = true,
    )

    companion object {
        private const val LOCAL_SOURCE_ID = 0L
        private const val FILE_NAME = "Manhwa Chan library.tachibk"
        const val FILE_TYPE = "application/octet-stream"

        /** The one from the store the sender has it from, if that's known here. */
        internal fun listing(wanted: BackupSharedExtension, available: List<Extension.Available>) = available
            .filter { it.pkgName == wanted.pkgName }
            .let { all -> all.find { it.store.indexUrl == wanted.storeUrl } ?: all.firstOrNull() }
    }
}
