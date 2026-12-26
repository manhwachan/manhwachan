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
 * What's for adults is private by itself once private mode has been set up, unless the user moved it. Sources that
 * only have that are private as a whole. Those that have both are sorted manga by manga.
 *
 * Until then the library stays as it is, but what's for adults isn't offered either.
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

    // Also what the user decided, about all that a source has
    private val hiddenSources = preferenceStore.getStringSet(HIDDEN_SOURCES_KEY, emptySet())
    private val sortedSources = preferenceStore.getStringSet(SORTED_SOURCES_KEY, emptySet())

    // Kept for when the extension is gone but what was read with it is still in the history
    private val adultSources = preferenceStore.getStringSet(Preference.appStateKey("adult_sources"), emptySet())
    private val mixedSources = preferenceStore.getStringSet(Preference.appStateKey("mixed_sources"), emptySet())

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
        private val sources: SourceRules,
        private val isSetUp: Boolean,
        val isPrivateMode: Boolean,
    ) {
        val isUsed = isSetUp || hidden.isNotEmpty() || sources.hidden.isNotEmpty() || isPrivateMode

        fun isHidden(manga: Manga): Boolean {
            val key = key(manga.source, manga.url)
            return when {
                key in hidden -> true
                key in shown -> false
                isSourceHidden(manga.source) -> true
                !isSetUp -> false
                else -> isForAdults(manga)
            }
        }

        private fun isForAdults(manga: Manga): Boolean = if (sources.isMixed(manga.source)) {
            !manga.hasDetails() || !manga.isForEveryone()
        } else {
            AdultContent.isAdult(manga)
        }

        /** Whether its details have to be looked up first to tell on which side it belongs. */
        fun isUnsure(manga: Manga): Boolean {
            val key = key(manga.source, manga.url)
            return sources.isMixed(manga.source) && !manga.hasDetails() && key !in hidden && key !in shown &&
                !AdultContent.isAdult(manga)
        }

        /** Whether it belongs to what the app shows now. */
        fun isVisible(manga: Manga): Boolean = isHidden(manga) == isPrivateMode

        /**
         * Whether to offer it when browsing and searching. In private mode that's everything, except for what sources
         * that have both show in the main app.
         */
        fun isOffered(manga: Manga): Boolean = when {
            isPrivateMode -> !sources.isMixed(manga.source) || isHidden(manga)
            isHidden(manga) -> false
            isSetUp || key(manga.source, manga.url) in shown -> true
            // Only seen when the user opened it. Without private mode there's no other place for what it has
            sources.isAdult(manga.source) -> true
            else -> !isForAdults(manga)
        }

        fun isSourceVisible(id: Long): Boolean = isPrivateMode || !isSourceHidden(id)

        /** Whether to show what it has without the user having chosen it, such as on the home page. */
        fun isSourceOffered(id: Long): Boolean = isPrivateMode || !(isSourceHidden(id) || sources.isAdult(id))

        private fun isSourceHidden(id: Long) =
            id.toString() in sources.hidden || (isSetUp && sources.isAdult(id))
    }

    /** [adult] and [mixed] as far as the extensions tell, the others are up to the user. */
    internal class SourceRules(
        val hidden: Set<String>,
        private val sorted: Set<String>,
        private val adult: Set<String>,
        private val mixed: Set<String>,
    ) {
        fun isAdult(id: Long) = id.toString().let { it in hidden || (it in adult && it !in sorted) }

        fun isMixed(id: Long) = !isAdult(id) && id.toString().let { it in mixed || it in adult }
    }

    private fun sourceRules() =
        SourceRules(hiddenSources.get(), sortedSources.get(), adultSources.get(), mixedSources.get())

    fun rules() = Rules(hidden.get(), shown.get(), sourceRules(), pin.isSet(), isPrivateMode.value)

    fun rulesAsFlow(): Flow<Rules> = combine(
        hidden.changes(),
        shown.changes(),
        combine(
            listOf(hiddenSources, sortedSources, adultSources, mixedSources).map { it.changes() },
        ) {},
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

    /**
     * @param adult the sources that only have things for adults.
     * @param mixed those that have both.
     */
    @Synchronized
    fun rememberSources(adult: Collection<Long>, mixed: Collection<Long>) {
        val adultNames = adult.mapTo(HashSet()) { it.toString() }
        val mixedNames = mixed.mapTo(HashSet()) { it.toString() } - adultNames
        val allAdult = adultSources.get() - mixedNames + adultNames
        val allMixed = mixedSources.get() - adultNames + mixedNames
        // In this order, so that none is in neither for a moment
        if (allMixed != mixedSources.get()) mixedSources.set(allMixed + mixedSources.get())
        if (allAdult != adultSources.get()) adultSources.set(allAdult)
        if (allMixed != mixedSources.get()) mixedSources.set(allMixed)
    }

    /** Makes all that a source has private, or has it sorted manga by manga if there's anything for adults. */
    @Synchronized
    fun setSourceHidden(id: Long, isHidden: Boolean) {
        val name = id.toString()
        hiddenSources.getAndSet { if (isHidden) it + name else it - name }
        sortedSources.getAndSet { if (isHidden) it - name else it + name }
    }

    fun isAdultSource(id: Long): Boolean = sourceRules().isAdult(id)

    fun isMixedSource(id: Long): Boolean = sourceRules().isMixed(id)

    /** Whether it's for adults, whatever the user decided about it. For what others get to see. */
    fun isForAdults(source: Long, title: String, genres: List<String>?, description: String? = null): Boolean = when {
        isAdultSource(source) -> true
        isMixedSource(source) -> !AdultContent.isForEveryone(title, genres, description)
        else -> AdultContent.isAdult(title, genres, description)
    }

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
        private const val HIDDEN_SOURCES_KEY = "vault_sources"
        private const val SORTED_SOURCES_KEY = "vault_sorted_sources"

        /** Restoring a backup adds to these, since what's private now has to stay that way. */
        val PREFERENCE_KEYS = setOf(HIDDEN_KEY, SHOWN_KEY, CATEGORIES_KEY, HIDDEN_SOURCES_KEY)

        private fun key(source: Long, url: String) = "$source|$url"

        /** Coming by in a list again takes [Manga.initialized] back, but not what was loaded. */
        private fun Manga.hasDetails() =
            initialized || (!genre.isNullOrEmpty() && !description.isNullOrBlank())

        private fun Manga.isForEveryone() = AdultContent.isForEveryone(title, genre, description)
    }
}
