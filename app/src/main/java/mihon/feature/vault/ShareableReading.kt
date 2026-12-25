package mihon.feature.vault

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.extension.ExtensionManager
import mihon.domain.vault.AdultContent
import mihon.domain.vault.HiddenManga
import tachiyomi.domain.history.model.ReadChapter
import tachiyomi.domain.history.repository.HistoryRepository
import kotlin.time.Instant

/** What was read, for anything that others get to see. */
fun interface ShareableReading {
    suspend fun since(time: Instant): List<ReadChapter>
}

/** Leaves out what's private and everything for adults, also when the user moved that to the main library. */
@Inject
@ContributesBinding(AppScope::class)
class ShareableReadingImpl(
    private val historyRepository: HistoryRepository,
    private val hiddenManga: HiddenManga,
    private val extensionManager: ExtensionManager,
) : ShareableReading {
    override suspend fun since(time: Instant): List<ReadChapter> {
        hiddenManga.rememberAdultSources(extensionManager.adultSources())
        val hidden = hiddenManga.ids()
        return historyRepository.getReadSince(time).filterNot {
            it.cover.mangaId in hidden ||
                hiddenManga.isAdultSource(it.cover.sourceId) ||
                AdultContent.isAdult(it.title, it.genres)
        }
    }
}
