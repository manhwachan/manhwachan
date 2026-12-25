package tachiyomi.domain.history.interactor

import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import mihon.domain.vault.HiddenManga
import tachiyomi.domain.history.model.History
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.history.repository.HistoryRepository

@Inject
class GetHistory(
    private val repository: HistoryRepository,
    private val hiddenManga: HiddenManga,
) {

    suspend fun await(mangaId: Long): List<History> {
        return repository.getHistoryByMangaId(mangaId)
    }

    fun subscribe(query: String): Flow<List<HistoryWithRelations>> {
        return hiddenManga.visibleById(repository.getHistory(query)) { it.mangaId }
    }

    /** What was read last, out of what the app shows now. */
    suspend fun awaitLast(): HistoryWithRelations? =
        if (hiddenManga.isPrivateMode.value) subscribe("").first().firstOrNull() else awaitLastPublic()

    /** What was read last and isn't private, whether or not the app is in private mode. */
    suspend fun awaitLastPublic(): HistoryWithRelations? {
        val last = repository.getLastHistory() ?: return null
        val hidden = hiddenManga.ids()
        if (last.mangaId !in hidden) return last
        return repository.getHistory("").first().firstOrNull { it.mangaId !in hidden }
    }
}
