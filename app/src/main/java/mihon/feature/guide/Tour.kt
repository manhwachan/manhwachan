package mihon.feature.guide

import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.ui.LayoutPreferences
import eu.kanade.domain.ui.model.AccountStyle
import eu.kanade.domain.ui.model.AppLayout
import eu.kanade.domain.ui.model.ChapterStyle
import eu.kanade.domain.ui.model.HomeStyle
import eu.kanade.domain.ui.model.HomeTab
import eu.kanade.domain.ui.model.LayoutPreset
import eu.kanade.domain.ui.model.ReadBar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.i18n.MR

/** Something on the screen that the tour can point at. */
sealed interface TourSpot {
    data object Menu : TourSpot
    data object PrivateMode : TourSpot
    data class Page(val page: HomeTab) : TourSpot
}

/**
 * One stop of the tour.
 *
 * @property spot what it points at, null when it's about the app as a whole.
 * @property page the page that is opened behind it.
 * @property isAboutSources whether sources can be added from here.
 */
data class TourStop(
    val title: StringResource,
    val text: StringResource,
    val spot: TourSpot? = null,
    val page: HomeTab? = null,
    val isAboutSources: Boolean = false,
)

enum class TourKind {
    /** Everything, the first time the app is used. */
    APP,

    /** Only what the layout does its own way, the first time it's used. */
    LAYOUT,
}

/** Shows new users around, and everyone else when they change to a layout that they haven't had before. */
@Inject
@SingleIn(AppScope::class)
class Tour(
    preferenceStore: PreferenceStore,
    private val layoutPreferences: LayoutPreferences,
) {
    /** @property number of the stop, from 0. */
    data class State(val kind: TourKind, val stops: List<TourStop>, val number: Int = 0) {
        val stop get() = stops[number]
        val isLast get() = number == stops.lastIndex
    }

    private val hasSeenApp = preferenceStore.getBoolean(Preference.appStateKey("tour_shown"), false)
    private val seenLayouts = preferenceStore.getStringSet(Preference.appStateKey("tour_shown_layouts"), emptySet())

    private val mutableState = MutableStateFlow<State?>(null)
    val state = mutableState.asStateFlow()

    /** Starts what the user hasn't seen yet, if anything. */
    fun offer() {
        if (state.value != null) return
        when {
            !hasSeenApp.get() -> start(TourKind.APP)
            layoutPreferences.preset.get().name !in seenLayouts.get() -> start(TourKind.LAYOUT)
        }
    }

    fun start(kind: TourKind) {
        val layout = layoutPreferences.current()
        val stops = when (kind) {
            TourKind.APP -> appTour(layout)
            TourKind.LAYOUT -> layoutTour(layoutPreferences.preset.get(), layout)
        }
        mutableState.value = State(kind, stops)
    }

    fun next() {
        val state = state.value ?: return
        if (state.isLast) finish() else mutableState.value = state.copy(number = state.number + 1)
    }

    fun back() {
        val state = state.value ?: return
        if (state.number > 0) mutableState.value = state.copy(number = state.number - 1)
    }

    /** Also when it's skipped, so that it doesn't come back by itself. */
    fun finish() {
        val state = state.value ?: return
        if (state.kind == TourKind.APP) hasSeenApp.set(true)
        // The big one goes through the pages of the layout too
        seenLayouts.getAndSet { it + layoutPreferences.preset.get().name }
        mutableState.value = null
    }

    companion object {
        internal fun appTour(layout: AppLayout): List<TourStop> = buildList {
            add(TourStop(MR.strings.tour_welcome, MR.strings.tour_welcome_text, page = layout.startTab))
            add(
                TourStop(
                    title = MR.strings.tour_sources,
                    text = MR.strings.tour_sources_text,
                    page = layout.startTab,
                    isAboutSources = true,
                ),
            )
            addAll(pages(layout))
            if (HomeTab.BROWSE !in layout.shownTabs) add(menuStop(layout, MR.strings.tour_search_in_menu))
            add(menuStop(layout, MR.strings.tour_menu_text))
            add(
                TourStop(
                    title = MR.strings.vault,
                    text = MR.strings.tour_private_text,
                    spot = TourSpot.PrivateMode,
                    page = layout.startTab,
                ),
            )
            addAll(reading(layout))
            add(TourStop(MR.strings.tour_done, MR.strings.tour_done_text, page = layout.startTab))
        }

        internal fun layoutTour(preset: LayoutPreset, layout: AppLayout): List<TourStop> = buildList {
            val text = when (preset) {
                LayoutPreset.MIHON -> MR.strings.tour_layout_mihon
                LayoutPreset.MANGAZONE -> MR.strings.tour_layout_mangazone
                LayoutPreset.WEBTOON -> MR.strings.tour_layout_webtoon
                LayoutPreset.CUSTOM -> MR.strings.tour_layout_custom
            }
            add(TourStop(preset.titleRes, text, page = layout.startTab))
            addAll(pages(layout))
            add(menuStop(layout, menuText(layout)))
            addAll(reading(layout))
            add(TourStop(MR.strings.tour_done, MR.strings.tour_layout_done_text, page = layout.startTab))
        }

        private fun pages(layout: AppLayout) = layout.shownTabs.map {
            TourStop(it.titleRes, pageText(it, layout), spot = TourSpot.Page(it), page = it)
        }

        private fun pageText(page: HomeTab, layout: AppLayout) = when (page) {
            HomeTab.HOME -> when (layout.home) {
                HomeStyle.SECTIONS -> MR.strings.tour_home_text
                HomeStyle.BIG_COVER -> MR.strings.tour_home_big_text
            }
            HomeTab.LIBRARY -> if (layout.seriesList) MR.strings.tour_series_text else MR.strings.tour_library_text
            HomeTab.UPDATES -> MR.strings.tour_updates_text
            HomeTab.HISTORY -> MR.strings.tour_history_text
            HomeTab.BROWSE -> MR.strings.tour_browse_text
            HomeTab.DOWNLOADS -> MR.strings.tour_downloads_text
            HomeTab.MORE -> when (layout.account) {
                AccountStyle.LIST -> MR.strings.tour_more_text
                AccountStyle.GRADIENT, AccountStyle.PROFILE -> MR.strings.tour_account_text
            }
        }

        private fun menuStop(layout: AppLayout, text: StringResource) =
            TourStop(MR.strings.action_menu, text, spot = TourSpot.Menu, page = layout.startTab)

        /** Pages that aren't at the bottom are easily missed. */
        private fun menuText(layout: AppLayout) = if (HomeTab.entries.all { it in layout.shownTabs }) {
            MR.strings.tour_menu_layout_text
        } else {
            MR.strings.tour_menu_pages_text
        }

        /** What a manga looks like once it's opened. */
        private fun reading(layout: AppLayout) = listOf(
            TourStop(
                title = MR.strings.layout_chapters,
                text = when (layout.chapters) {
                    ChapterStyle.LIST -> MR.strings.tour_chapters_list
                    ChapterStyle.GRID -> MR.strings.tour_chapters_grid
                    ChapterStyle.EPISODES -> MR.strings.tour_chapters_episodes
                },
                page = layout.startTab,
            ),
            TourStop(
                title = MR.strings.tour_start_reading,
                text = when (layout.readBar) {
                    ReadBar.NONE -> MR.strings.tour_read_floating
                    ReadBar.READ -> MR.strings.tour_read_bar
                    ReadBar.FAVORITE_AND_READ -> MR.strings.tour_read_favorite
                },
                page = layout.startTab,
            ),
        )
    }
}
