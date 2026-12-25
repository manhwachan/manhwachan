package mihon.domain.vault

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.repository.MangaRepository

/**
 * Splits the manga in two: those that anyone may see, and the private ones, which only show up in private mode. All of
 * them are updated, backed up and synced alike.
 *
 * What's for adults is private by itself once private mode has been set up, unless the user moved it.
 */
@Inject
@SingleIn(AppScope::class)
class HiddenManga(
    preferenceStore: PreferenceStore,
    private val mangaRepository: MangaRepository,
) {
    // What the user decided. By address, since ids differ between devices
    private val hidden = preferenceStore.getStringSet(HIDDEN_KEY, emptySet())
    private val shown = preferenceStore.getStringSet(SHOWN_KEY, emptySet())
    private val hiddenCategories = preferenceStore.getStringSet(CATEGORIES_KEY, emptySet())

    // Kept for when the extension is gone but what was read with it is still in the history
    private val adultSources = preferenceStore.getStringSet(Preference.appStateKey("adult_sources"), emptySet())

    /** Empty until private mode has been set up. Belongs to the lock, and isn't part of backups. */
    val pin: Preference<String> = preferenceStore.getString(Preference.appStateKey("vault_pin"), "")

    private val mutablePrivateMode = MutableStateFlow(false)
    val isPrivateMode = mutablePrivateMode.asStateFlow()

    fun setPrivateMode(isOn: Boolean) {
        mutablePrivateMode.value = isOn
    }

    /** What decides at one moment. */
    class Rules internal constructor(
        private val hidden: Set<String>,
        private val shown: Set<String>,
        private val adultSources: Set<String>,
        private val isSetUp: Boolean,
        val isPrivateMode: Boolean,
    ) {
        internal val isUsed = isSetUp || hidden.isNotEmpty() || isPrivateMode

        fun isHidden(manga: Manga): Boolean {
            val key = key(manga.source, manga.url)
            return when {
                key in hidden -> true
                key in shown -> false
                else -> isSetUp && (manga.source.toString() in adultSources || AdultContent.isAdult(manga))
            }
        }

        /** Whether it belongs to what the app shows now. */
        fun isVisible(manga: Manga): Boolean = isHidden(manga) == isPrivateMode

        fun isSourceVisible(id: Long): Boolean = isPrivateMode || !isSetUp || id.toString() !in adultSources
    }

    fun rules() = Rules(hidden.get(), shown.get(), adultSources.get(), pin.isSet(), isPrivateMode.value)

    fun rulesAsFlow(): Flow<Rules> = combine(
        hidden.changes(),
        shown.changes(),
        adultSources.changes(),
        pin.changes(),
        isPrivateMode,
    ) { _, _, _, _, _ -> rules() }

    operator fun contains(manga: Manga): Boolean = rules().isHidden(manga)

    /** What the user decided about a manga, null if they didn't. */
    fun decision(source: Long, url: String): Boolean? = when (key(source, url)) {
        in hidden.get() -> true
        in shown.get() -> false
        else -> null
    }

    @Synchronized
    fun decide(source: Long, url: String, isHidden: Boolean) {
        val key = key(source, url)
        hidden.getAndSet { if (isHidden) it + key else it - key }
        shown.getAndSet { if (isHidden) it - key else it + key }
    }

    fun decide(manga: List<Manga>, isHidden: Boolean) = manga.forEach { decide(it.source, it.url, isHidden) }

    /** What's new to the user and opened in private mode stays there. */
    fun keepPrivate(manga: Manga) {
        if (isPrivateMode.value && !manga.favorite && manga !in this) decide(manga.source, manga.url, isHidden = true)
    }

    fun setCategoryHidden(name: String, isHidden: Boolean) {
        hiddenCategories.getAndSet { if (isHidden) it + name else it - name }
    }

    fun hiddenCategoriesAsFlow(): Flow<Set<String>> = hiddenCategories.changes()

    fun rememberAdultSources(ids: Collection<Long>) {
        val names = ids.map { it.toString() }
        if (!adultSources.get().containsAll(names)) adultSources.getAndSet { it + names }
    }

    fun isAdultSource(id: Long): Boolean = id.toString() in adultSources.get()

    /** The ids of all private manga that are in the library or the history. */
    suspend fun ids(): Set<Long> {
        val rules = rules()
        if (!rules.isUsed) return emptySet()
        return mangaRepository.getFavoritesAndHistory().filter(rules::isHidden).mapTo(HashSet()) { it.id }
    }

    /** Only what belongs to manga that the app shows now, again whenever that changes. */
    fun <T> visibleById(flow: Flow<List<T>>, mangaId: (T) -> Long): Flow<List<T>> =
        combine(flow, rulesAsFlow()) { items, rules ->
            if (!rules.isUsed) return@combine items
            val ids = ids()
            items.filter { (mangaId(it) in ids) == rules.isPrivateMode }
        }

    fun <T> visible(flow: Flow<List<T>>, manga: (T) -> Manga): Flow<List<T>> =
        combine(flow, rulesAsFlow()) { items, rules ->
            if (rules.isUsed) items.filter { rules.isVisible(manga(it)) } else items
        }

    fun isUsedAsFlow(): Flow<Boolean> = rulesAsFlow().map { it.isUsed }

    companion object {
        private const val HIDDEN_KEY = "vault_manga"
        private const val SHOWN_KEY = "vault_shown"
        private const val CATEGORIES_KEY = "vault_categories"

        /** Restoring a backup adds to these, since what's private now has to stay that way. */
        val PREFERENCE_KEYS = setOf(HIDDEN_KEY, SHOWN_KEY, CATEGORIES_KEY)

        private fun key(source: Long, url: String) = "$source|$url"
    }
}
