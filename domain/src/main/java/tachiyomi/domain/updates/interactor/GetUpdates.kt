package tachiyomi.domain.updates.interactor

import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import mihon.domain.vault.HiddenManga
import tachiyomi.domain.updates.model.UpdatesWithRelations
import tachiyomi.domain.updates.repository.UpdatesRepository
import kotlin.time.Instant

@Inject
class GetUpdates(
    private val repository: UpdatesRepository,
    private val hiddenManga: HiddenManga,
) {

    /** Never the private ones, since this is for what shows outside of the app. */
    suspend fun await(read: Boolean, after: Instant): List<UpdatesWithRelations> {
        val hidden = hiddenManga.ids()
        return repository.awaitWithRead(read, after, limit = 500).filterNot { it.mangaId in hidden }
    }

    fun subscribe(
        instant: Instant,
        unread: Boolean?,
        started: Boolean?,
        bookmarked: Boolean?,
        hideExcludedScanlators: Boolean,
        includedCategories: List<Long>,
        excludedCategories: List<Long>,
    ): Flow<List<UpdatesWithRelations>> {
        val updates = repository.subscribeAll(
            instant,
            limit = 500,
            unread = unread,
            started = started,
            bookmarked = bookmarked,
            hideExcludedScanlators = hideExcludedScanlators,
            includedCategories = includedCategories,
            excludedCategories = excludedCategories,
        )
        return hiddenManga.visibleById(updates) { it.mangaId }
    }

    fun subscribe(read: Boolean, after: Instant): Flow<List<UpdatesWithRelations>> {
        return hiddenManga.visibleById(repository.subscribeWithRead(read, after, limit = 500)) { it.mangaId }
    }
}
