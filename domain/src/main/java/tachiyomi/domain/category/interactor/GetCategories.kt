package tachiyomi.domain.category.interactor

import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import mihon.domain.vault.HiddenManga
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.category.repository.CategoryRepository
import tachiyomi.domain.manga.repository.MangaRepository

@Inject
class GetCategories(
    private val categoryRepository: CategoryRepository,
    private val mangaRepository: MangaRepository,
    private val hiddenManga: HiddenManga,
) {

    /** Those that the app shows now, since the name of a category can give away what's in it. */
    fun subscribe(): Flow<List<Category>> = hiddenManga.isUsedAsFlow().distinctUntilChanged().flatMapLatest { isUsed ->
        if (!isUsed) return@flatMapLatest categoryRepository.getAllAsFlow()
        combine(
            categoryRepository.getAllAsFlow(),
            mangaRepository.getLibraryMangaAsFlow(),
            hiddenManga.rulesAsFlow(),
            hiddenManga.hiddenCategoriesAsFlow(),
        ) { categories, library, rules, hiddenCategories ->
            val (hidden, shown) = library.partition { rules.isHidden(it.manga) }
            visibleCategories(
                categories = categories,
                withHidden = hidden.flatMapTo(HashSet()) { it.categories },
                withShown = shown.flatMapTo(HashSet()) { it.categories },
                hiddenNames = hiddenCategories,
                isPrivateMode = rules.isPrivateMode,
            )
        }.distinctUntilChanged()
    }

    fun subscribe(mangaId: Long): Flow<List<Category>> {
        return categoryRepository.getCategoriesByMangaIdAsFlow(mangaId)
    }

    /** All of them. */
    suspend fun await(): List<Category> {
        return categoryRepository.getAll()
    }

    suspend fun await(mangaId: Long): List<Category> {
        return categoryRepository.getCategoriesByMangaId(mangaId)
    }

    companion object {
        /**
         * @param withHidden the ids of the categories with private manga in them.
         * @param withShown the ids of those with others. A category can be in both.
         */
        internal fun visibleCategories(
            categories: List<Category>,
            withHidden: Set<Long>,
            withShown: Set<Long>,
            hiddenNames: Set<String>,
            isPrivateMode: Boolean,
        ): List<Category> = categories.filter {
            when {
                it.isSystemCategory -> true
                isPrivateMode -> it.id in withHidden || it.name in hiddenNames
                else -> it.id in withShown || (it.id !in withHidden && it.name !in hiddenNames)
            }
        }
    }
}
