package mihon.feature.sync

import eu.kanade.tachiyomi.data.backup.models.BackupExtensionStore
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber
import okio.Buffer
import okio.ByteString.Companion.encodeUtf8
import okio.GzipSink
import okio.GzipSource
import okio.buffer

/** One manga as it's stored in the account. Categories go by name, since their order differs between devices. */
@Serializable
class SyncedManga(
    @ProtoNumber(1) val manga: BackupManga,
    @ProtoNumber(2) val categories: List<String> = emptyList(),
    @ProtoNumber(3) val sourceName: String = "",
    /** Whether it's private. Null if nobody decided, or an app from before there was a private mode stored it. */
    @ProtoNumber(4) val hidden: Boolean? = null,
)

/** The chapters of one manga that the account has downloaded. */
@Serializable
data class SyncedDownloads(
    @ProtoNumber(1) val source: Long,
    @ProtoNumber(2) val url: String,
    @ProtoNumber(3) val title: String,
    @ProtoNumber(4) val chapters: List<String> = emptyList(),
)

@Serializable
class SyncedStores(
    @ProtoNumber(1) val stores: List<BackupExtensionStore> = emptyList(),
)

/** What this device knew about a manga when it was last the same as in the account. */
@Serializable
data class MangaState(
    val source: Long,
    val url: String,
    val fingerprint: String,
    val favorite: Boolean,
    val updateTime: String,
)

/**
 * @param account every chapter in the account's download list.
 * @param device the ones this device had downloaded when it was last synced.
 * @param pending the ones still to be downloaded again on this device.
 */
@Serializable
data class DownloadState(
    val source: Long,
    val url: String,
    val title: String,
    val account: Set<String> = emptySet(),
    val device: Set<String> = emptySet(),
    val pending: Set<String> = emptySet(),
    val updateTime: String? = null,
)

@Serializable
data class SyncState(
    val manga: Map<String, MangaState> = emptyMap(),
    val downloads: Map<String, DownloadState> = emptyMap(),
    val mangaCursor: String? = null,
    val downloadsCursor: String? = null,
    val storesFingerprint: String? = null,
    val storesUpdateTime: String? = null,
    val firstSyncDone: Boolean = false,
)

sealed interface PullPlan {
    /** Only the account's copy changed, so this device takes it as it is. */
    data object TakeAccount : PullPlan

    /** Both changed. Reading progress of the two is combined. */
    data class Merge(val favorite: Boolean) : PullPlan
}

object SyncRules {

    fun documentId(source: Long, url: String): String = "$source|$url".encodeUtf8().sha256().hex().take(40)

    /**
     * Identifies what the user did with a manga. Leaves out what comes from the source, such as its description or
     * chapters nobody has touched, so a library update alone doesn't upload anything.
     */
    fun fingerprint(entry: SyncedManga): String {
        val manga = entry.manga
        return buildString {
            field("favorite", manga.favorite)
            field("viewer", manga.viewer_flags ?: manga.viewer)
            field("flags", manga.chapterFlags)
            field("notes", manga.notes)
            // Only then, so that everything else doesn't have to be uploaded again
            if (entry.hidden != null) field("hidden", entry.hidden)
            entry.categories.sorted().forEach { field("category", it) }
            manga.excludedScanlators.sorted().forEach { field("scanlator", it) }
            manga.chapters
                .filter { it.read || it.bookmark || it.lastPageRead > 0 }
                .sortedBy { it.url }
                .forEach { field("chapter", it.url, it.read, it.bookmark, it.lastPageRead) }
            manga.history
                .filter { it.lastRead > 0 || it.readDuration > 0 }
                .sortedBy { it.url }
                .forEach { field("history", it.url, it.lastRead, it.readDuration) }
            manga.tracking
                .sortedBy { it.syncId }
                .forEach { field("track", it.syncId, it.mediaId, it.lastChapterRead, it.status, it.score) }
        }.encodeUtf8().sha256().hex()
    }

    // Lengths keep two different lists of values from ending up as the same text
    private fun StringBuilder.field(name: String, vararg values: Any?) {
        append(name)
        values.forEach {
            val text = it.toString()
            append('|').append(text.length).append(':').append(text)
        }
        append('\n')
    }

    fun planPull(
        state: MangaState?,
        localFingerprint: String?,
        localFavorite: Boolean,
        accountFavorite: Boolean,
    ): PullPlan = when {
        // Never synced on this device, so nothing says which side removed it from the library: keep it
        state == null -> PullPlan.Merge(favorite = localFavorite || accountFavorite)
        localFingerprint == null || localFingerprint == state.fingerprint -> PullPlan.TakeAccount
        // Whichever side changed it since the last sync is the one that decides
        else -> PullPlan.Merge(favorite = if (localFavorite != state.favorite) localFavorite else accountFavorite)
    }

    /**
     * Whether a manga is private after a pull, null if that's not decided. When it's unclear it stays private, since
     * showing it by mistake is what private mode is there to prevent.
     */
    fun isHidden(plan: PullPlan, local: Boolean?, account: Boolean?): Boolean? = when {
        account == null -> local
        local == null || plan is PullPlan.TakeAccount -> account
        else -> local || account
    }

    /**
     * What the account's download list becomes. A device only ever takes off chapters it had downloaded itself, so
     * a new device without any downloads can't empty the list.
     */
    fun mergeDownloads(
        account: Set<String>,
        previouslyOnDevice: Set<String>,
        onDevice: Set<String>,
        canRemove: Boolean,
    ): Set<String> {
        val removed = if (canRemove) previouslyOnDevice - onDevice else emptySet()
        return account + onDevice - removed
    }

    /** The download list as text that can be read, saved or shared outside of the app. */
    fun downloadListText(downloads: Collection<DownloadState>): String = buildString {
        downloads
            .filter { it.account.isNotEmpty() }
            .sortedBy { it.title.lowercase() }
            .forEach { entry ->
                append("# ").append(entry.title.replace('\n', ' '))
                append(" (").append(entry.account.size).append(")\n")
                entry.account.sorted().forEach { append(entry.source).append('\t').append(it).append('\n') }
                append('\n')
            }
    }

    fun compress(bytes: ByteArray): ByteArray {
        val output = Buffer()
        GzipSink(output).buffer().use { it.write(bytes) }
        return output.readByteArray()
    }

    fun decompress(bytes: ByteArray): ByteArray = GzipSource(Buffer().write(bytes)).buffer().use { it.readByteArray() }
}
