package mihon.feature.vault

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import mihon.domain.vault.HiddenManga
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class VaultViewModel(
    private val hiddenManga: HiddenManga,
    private val getManga: GetManga,
    private val getLibraryManga: GetLibraryManga,
    val lock: VaultLock,
) : ViewModel() {

    fun isHidden(manga: Manga): Flow<Boolean> = hiddenManga.rulesAsFlow().map { it.isHidden(manga) }

    /** Whether all that a source has is private. */
    fun isSourceHidden(id: Long): Flow<Boolean> = hiddenManga.rulesAsFlow().map { hiddenManga.isAdultSource(id) }

    /** Makes a whole source private, or has it sorted manga by manga. */
    fun moveSource(id: Long, toPrivate: Boolean) = hiddenManga.setSourceHidden(id, toPrivate)

    /** Between the main library and the private one. */
    fun move(ids: List<Long>, toPrivate: Boolean) {
        viewModelScope.launch { hiddenManga.decide(ids.mapNotNull { getManga.await(it) }, toPrivate) }
    }

    /** Along with everything in it. */
    fun moveCategory(id: Long, name: String, toPrivate: Boolean) {
        viewModelScope.launch {
            hiddenManga.setCategoryHidden(name, toPrivate)
            val manga = getLibraryManga.await().filter { id in it.categories }.map { it.manga }
            hiddenManga.decide(manga, toPrivate)
        }
    }

    fun moveCategory(category: Category, toPrivate: Boolean) = moveCategory(category.id, category.name, toPrivate)

    fun choosePin(pin: String, onDone: () -> Unit) {
        viewModelScope.launch {
            lock.setPin(pin)
            onDone()
        }
    }

    fun enterPin(pin: String, onResult: (PinResult) -> Unit) {
        viewModelScope.launch { onResult(lock.open(pin)) }
    }
}
