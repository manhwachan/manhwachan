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
 * @property tabs pages of the navigation bar in order. Use [shownTabs] to read them.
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
) {
    /** Every page exactly once, also when what was saved is incomplete. */
    val orderedTabs: List<HomeTab>
        get() = (tabs + HomeTab.entries).distinct()

    val shownTabs: List<HomeTab>
        get() = orderedTabs.filter { !it.canHide || it !in hiddenTabs }

    fun moveTab(tab: HomeTab, by: Int): AppLayout {
        val order = orderedTabs.toMutableList()
        val from = order.indexOf(tab)
        val to = (from + by).coerceIn(order.indices)
        order.add(to, order.removeAt(from))
        return copy(tabs = order)
    }

    fun showTab(tab: HomeTab, show: Boolean): AppLayout {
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

/** @property layout null for the layout that the user made. */
enum class LayoutPreset(val titleRes: StringResource, val layout: AppLayout?) {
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
            wideReadButton = true,
        ),
    ),
    WEBTOON(
        MR.strings.layout_webtoon,
        AppLayout(
            tabRow = TabRowStyle.DARK_PILLS,
            covers = CoverCorners.SMALL,
            mangaPage = MangaPageStyle.BANNER,
            libraryDisplay = LibraryDisplayMode.ComfortableGrid.serialize(),
            libraryColumns = 3,
            capitalLabels = true,
            tabs = listOf(HomeTab.LIBRARY, HomeTab.BROWSE, HomeTab.UPDATES, HomeTab.HISTORY, HomeTab.MORE),
        ),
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
}

/** @property canHide false for the pages without which the library or the settings can't be reached. */
enum class HomeTab(val titleRes: StringResource, val canHide: Boolean) {
    LIBRARY(MR.strings.label_library, false),
    UPDATES(MR.strings.label_recent_updates, true),
    HISTORY(MR.strings.label_recent_manga, true),
    BROWSE(MR.strings.browse, true),
    MORE(MR.strings.label_more, false),
}
