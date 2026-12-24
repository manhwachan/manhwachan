package mihon.presentation.widget.reading

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.history.repository.HistoryRepository
import tachiyomi.domain.manga.interactor.GetLibraryManga

/** Where the reading widgets get what they show. */
@Inject
class ReadingSource(
    val getHistory: GetHistory,
    val historyRepository: HistoryRepository,
    val getNextChapters: GetNextChapters,
    val getLibraryManga: GetLibraryManga,
    val securityPreferences: SecurityPreferences,
)
