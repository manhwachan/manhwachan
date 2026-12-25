package tachiyomi.domain.manga.interactor

import dev.zacsweers.metro.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.retry
import logcat.LogPriority
import mihon.domain.vault.HiddenManga
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.repository.MangaRepository
import kotlin.time.Duration.Companion.seconds

@Inject
class GetLibraryManga(
    private val mangaRepository: MangaRepository,
    private val hiddenManga: HiddenManga,
) {

    /** All of them, unlike [subscribe], which gives those that the app shows now. */
    suspend fun await(): List<LibraryManga> {
        return mangaRepository.getLibraryManga()
    }

    /** Whether or not the app is in private mode. */
    suspend fun awaitPublic(): List<LibraryManga> {
        val rules = hiddenManga.rules()
        return await().filterNot { rules.isHidden(it.manga) }
    }

    fun subscribe(): Flow<List<LibraryManga>> {
        return hiddenManga.visible(mangaRepository.getLibraryMangaAsFlow()) { it.manga }
            .retry {
                if (it is NullPointerException) {
                    delay(0.5.seconds)
                    true
                } else {
                    false
                }
            }.catch {
                this@GetLibraryManga.logcat(LogPriority.ERROR, it)
            }
    }
}
