package eu.kanade.domain.ui.model

import dev.icerock.moko.resources.StringResource
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.i18n.MR

/**
 * How the pages are laid out. The default values are Mihon's own layout.
 *
 * @property libraryDisplay the serialized [LibraryDisplayMode] that comes with the layout.
 * @property libraryColumns covers in a row of the library in portrait, 0 for as many as fit.
 * @property plainNavigation whether the selected page only has another color, instead of a pill around its icon.
 * @property centeredTitles whether the names of the pages are in the middle of the top bar.
 * @property libraryBar whether the library starts with how much is in it and how it's sorted.
 * @property seriesList whether the library is one list with what was read last first, instead of categories.
 * @property largeHistory whether history has bigger covers and lines between them.
 * @property tabs pages of the navigation bar in order. Use [shownTabs] to read them.
 * @property addedTabs pages that are only there when chosen, which Mihon doesn't have.
 */
@Serializable
data class AppLayout(
    val header: HeaderStyle = HeaderStyle.PLAIN,
    val tabRow: TabRowStyle = TabRowStyle.LINE,
    val covers: CoverCorners = CoverCorners.SMALL,
    val roundBadges: Boolean = false,
    val mangaPage: MangaPageStyle = MangaPageStyle.CLASSIC,
    val libraryDisplay: String = LibraryDisplayMode.default.serialize(),
    val libraryColumns: Int = 0,
    val tabLabels: Boolean = true,
    val capitalLabels: Boolean = false,
    val wideReadButton: Boolean = false,
    val tabs: List<HomeTab> = HomeTab.entries,
    val hiddenTabs: Set<HomeTab> = emptySet(),
    val addedTabs: Set<HomeTab> = emptySet(),
    val names: PageNames = PageNames.MIHON,
    val home: HomeStyle = HomeStyle.SECTIONS,
    val account: AccountStyle = AccountStyle.LIST,
    val chapters: ChapterStyle = ChapterStyle.LIST,
    val readBar: ReadBar = ReadBar.NONE,
    val plainNavigation: Boolean = false,
    val centeredTitles: Boolean = false,
    val libraryBar: Boolean = false,
    val seriesList: Boolean = false,
    val largeHistory: Boolean = false,
) {
    /** Every page exactly once, also when what was saved is incomplete. */
    val orderedTabs: List<HomeTab>
        get() = (tabs + HomeTab.entries).distinct()

    val shownTabs: List<HomeTab>
        get() = orderedTabs.filter {
            when {
                it.isExtra -> it in addedTabs
                else -> !it.canHide || it !in hiddenTabs
            }
        }

    /** The page that the app opens with. */
    val startTab: HomeTab
        get() = if (HomeTab.HOME in shownTabs) HomeTab.HOME else HomeTab.LIBRARY

    fun moveTab(tab: HomeTab, by: Int): AppLayout {
        val order = orderedTabs.toMutableList()
        val from = order.indexOf(tab)
        val to = (from + by).coerceIn(order.indices)
        order.add(to, order.removeAt(from))
        return copy(tabs = order)
    }

    fun showTab(tab: HomeTab, show: Boolean): AppLayout {
        if (tab.isExtra) return copy(addedTabs = if (show) addedTabs + tab else addedTabs - tab)
        return copy(hiddenTabs = if (show || !tab.canHide) hiddenTabs - tab else hiddenTabs + tab)
    }

    fun serialize(): String = json.encodeToString(this)

    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }

        fun deserialize(value: String): AppLayout = try {
            json.decodeFromString(value)
        } catch (_: IllegalArgumentException) {
            AppLayout()
        }
    }
}

/**
 * @property layout null for the layout that the user made.
 * @property theme the colors that belong to it, null for the user's own.
 */
enum class LayoutPreset(val titleRes: StringResource, val layout: AppLayout?, val theme: AppTheme? = null) {
    MIHON(MR.strings.layout_mihon, AppLayout()),
    MANGAZONE(
        MR.strings.layout_mangazone,
        AppLayout(
            tabRow = TabRowStyle.TEXT,
            covers = CoverCorners.SQUARE,
            mangaPage = MangaPageStyle.BLURRED,
            libraryDisplay = LibraryDisplayMode.ComfortableGrid.serialize(),
            libraryColumns = 3,
            capitalLabels = true,
            tabs = listOf(HomeTab.HOME, HomeTab.LIBRARY, HomeTab.HISTORY, HomeTab.DOWNLOADS, HomeTab.MORE),
            hiddenTabs = setOf(HomeTab.UPDATES, HomeTab.BROWSE),
            addedTabs = setOf(HomeTab.HOME, HomeTab.DOWNLOADS),
            names = PageNames.MANGAZONE,
            home = HomeStyle.SECTIONS,
            account = AccountStyle.GRADIENT,
            chapters = ChapterStyle.GRID,
            readBar = ReadBar.FAVORITE_AND_READ,
            plainNavigation = true,
            centeredTitles = true,
            libraryBar = true,
            largeHistory = true,
        ),
        theme = AppTheme.VIOLET,
    ),
    WEBTOON(
        MR.strings.layout_webtoon,
        AppLayout(
            tabRow = TabRowStyle.DARK_PILLS,
            covers = CoverCorners.SMALL,
            mangaPage = MangaPageStyle.CENTERED,
            libraryDisplay = LibraryDisplayMode.ComfortableGrid.serialize(),
            libraryColumns = 3,
            capitalLabels = true,
            tabs = listOf(HomeTab.HOME, HomeTab.UPDATES, HomeTab.BROWSE, HomeTab.LIBRARY, HomeTab.MORE),
            hiddenTabs = setOf(HomeTab.HISTORY),
            addedTabs = setOf(HomeTab.HOME),
            names = PageNames.WEBTOON,
            home = HomeStyle.BIG_COVER,
            account = AccountStyle.PROFILE,
            chapters = ChapterStyle.EPISODES,
            readBar = ReadBar.READ,
            plainNavigation = true,
            seriesList = true,
            largeHistory = true,
        ),
        theme = AppTheme.LIME,
    ),
    CUSTOM(MR.strings.layout_custom, null),
}

enum class HeaderStyle(val titleRes: StringResource) {
    PLAIN(MR.strings.layout_header_plain),
    COLORED(MR.strings.layout_header_colored),
}

enum class TabRowStyle(val titleRes: StringResource) {
    LINE(MR.strings.layout_tabs_line),
    PILLS(MR.strings.layout_tabs_pills),
    DARK_PILLS(MR.strings.layout_tabs_dark_pills),
    TEXT(MR.strings.layout_tabs_text),
}

enum class CoverCorners(val titleRes: StringResource) {
    SQUARE(MR.strings.layout_covers_square),
    SMALL(MR.strings.layout_covers_small),
    LARGE(MR.strings.layout_covers_large),
}

enum class MangaPageStyle(val titleRes: StringResource) {
    CLASSIC(MR.strings.layout_manga_classic),
    COLORED(MR.strings.layout_manga_colored),
    BANNER(MR.strings.layout_manga_banner),
    BLURRED(MR.strings.layout_manga_blurred),
    CENTERED(MR.strings.layout_manga_centered),
}

enum class PageNames(val titleRes: StringResource) {
    MIHON(MR.strings.layout_mihon),
    MANGAZONE(MR.strings.layout_mangazone_short),
    WEBTOON(MR.strings.layout_webtoon_short),
}

enum class HomeStyle(val titleRes: StringResource) {
    SECTIONS(MR.strings.layout_home_sections),
    BIG_COVER(MR.strings.layout_manga_banner),
}

enum class AccountStyle(val titleRes: StringResource) {
    LIST(MR.strings.layout_account_list),
    GRADIENT(MR.strings.layout_header_colored),
    PROFILE(MR.strings.label_profile),
}

enum class ChapterStyle(val titleRes: StringResource) {
    LIST(MR.strings.layout_chapters_list),
    GRID(MR.strings.layout_chapters_grid),
    EPISODES(MR.strings.layout_chapters_episodes),
}

/** Bar at the bottom of the manga page, in place of the floating button. */
enum class ReadBar(val titleRes: StringResource) {
    NONE(MR.strings.layout_read_bar_none),
    READ(MR.strings.layout_read_bar_read),
    FAVORITE_AND_READ(MR.strings.layout_read_bar_favorite),
}

/**
 * @property isExtra true for the pages that Mihon doesn't have.
 * @property canHide false for the pages without which the library or the settings can't be reached.
 */
enum class HomeTab(val titleRes: StringResource, val canHide: Boolean, val isExtra: Boolean = false) {
    HOME(MR.strings.label_home, true, isExtra = true),
    LIBRARY(MR.strings.label_library, false),
    UPDATES(MR.strings.label_recent_updates, true),
    HISTORY(MR.strings.label_recent_manga, true),
    BROWSE(MR.strings.browse, true),
    DOWNLOADS(MR.strings.label_downloaded, true, isExtra = true),
    MORE(MR.strings.label_more, false),
}
