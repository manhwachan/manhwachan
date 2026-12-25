package tachiyomi.domain.manga.interactor

import dev.zacsweers.metro.Inject
import mihon.domain.vault.HiddenManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaWithChapterCount
import tachiyomi.domain.manga.repository.MangaRepository

@Inject
class GetDuplicateLibraryManga(
    private val mangaRepository: MangaRepository,
    private val hiddenManga: HiddenManga,
) {

    suspend operator fun invoke(manga: Manga): List<MangaWithChapterCount> {
        val rules = hiddenManga.rules()
        return mangaRepository.getDuplicateLibraryManga(manga.id, manga.title.lowercase())
            .filter { rules.isVisible(it.manga) }
    }
}
