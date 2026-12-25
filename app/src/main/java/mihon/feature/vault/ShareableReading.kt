package mihon.feature.vault

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.extension.ExtensionManager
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
        extensionManager.adultSources().rememberIn(hiddenManga)
        val hidden = hiddenManga.ids()
        return historyRepository.getReadSince(time).filterNot {
            it.cover.mangaId in hidden ||
                hiddenManga.isForAdults(it.cover.sourceId, it.title, it.genres)
        }
    }
}
