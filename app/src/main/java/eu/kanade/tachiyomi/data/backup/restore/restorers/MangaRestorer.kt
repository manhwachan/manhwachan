package eu.kanade.tachiyomi.data.backup.restore.restorers

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import tachiyomi.domain.backup.model.RestoredHistory
import tachiyomi.domain.backup.model.RestoredManga
import tachiyomi.domain.backup.repository.RestoreRepository
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.manga.interactor.FetchInterval
import tachiyomi.domain.manga.repository.MangaRepository
import kotlin.time.Clock

@Inject
class MangaRestorer(
    private val restoreRepository: RestoreRepository,
    private val getCategories: GetCategories,
    private val fetchInterval: FetchInterval,
    private val mangaRepository: MangaRepository,
) {

    private val timeZone = TimeZone.currentSystemDefault()
    private val now = Clock.System.now().toLocalDateTime(timeZone)
    private val currentFetchWindow = fetchInterval.getWindow(now.date, timeZone)

    /**
     * Restores [backupMangas] all together, so either every one of them is restored or none is.
     *
     * @param combine keeps the categories that manga already in the library are in.
     * @param isShared leaves out what someone else read, for a backup of theirs.
     */
    suspend fun restore(
        backupMangas: List<BackupManga>,
        backupCategories: List<BackupCategory>,
        combine: Boolean = false,
        isShared: Boolean = false,
    ) {
        val dbCategoriesByName = getCategories.await().associateBy { it.name }
        val backupCategoriesByOrder = backupCategories.associateBy { it.order }

        val mangas = if (isShared) {
            CombineRules.shared(backupMangas, Clock.System.now().toEpochMilliseconds())
        } else {
            backupMangas
        }
        val entries = mangas.map { backupManga ->
            val categoryIds = backupManga.categories.mapNotNull { backupCategoryOrder ->
                backupCategoriesByOrder[backupCategoryOrder]?.let { backupCategory ->
                    dbCategoriesByName[backupCategory.name]?.id
                }
            }
            RestoredManga(
                manga = backupManga.getMangaImpl(),
                chapters = backupManga.chapters.map { it.toChapterImpl() },
                categoryIds = if (combine) {
                    val existing = mangaRepository.getMangaByUrlAndSourceId(backupManga.url, backupManga.source)
                    CombineRules.categories(
                        inLibrary = existing?.favorite == true,
                        current = existing?.let { getCategories.await(it.id) }.orEmpty()
                            .filterNot(Category::isSystemCategory)
                            .map { it.id },
                        added = categoryIds,
                        isShared = isShared,
                    )
                } else {
                    categoryIds
                },
                history = backupManga.history.map {
                    val history = it.getHistoryImpl()
                    RestoredHistory(it.url, history.readAt, history.readDuration)
                },
                tracks = backupManga.tracking.map { it.getTrackImpl() },
                excludedScanlators = backupManga.excludedScanlators,
            )
        }

        restoreRepository.restoreManga(entries) { manga ->
            fetchInterval.withFetchInterval(manga, now, timeZone, currentFetchWindow).apply {
                // A next update still ahead was worked out with the chapters the backup came from
                manga.nextUpdate
                    ?.takeIf { it >= currentFetchWindow.start }
                    ?.let { nextUpdate = it }
            }
        }
    }
}
