package eu.kanade.tachiyomi.ui.home

import androidx.compose.ui.graphics.vector.ImageVector
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.ui.model.HomeTab
import eu.kanade.domain.ui.model.PageNames
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Book
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.Explore
import mihon.icons.materialsymbols.rounded.Favorite
import mihon.icons.materialsymbols.rounded.Home
import mihon.icons.materialsymbols.rounded.MoreHoriz
import mihon.icons.materialsymbols.rounded.Newspaper
import mihon.icons.materialsymbols.rounded.Person
import mihon.icons.materialsymbols.rounded.Schedule
import mihon.icons.materialsymbols.rounded.Search
import mihon.icons.materialsymbols.roundedfilled.Home
import mihon.icons.materialsymbols.roundedfilled.Person
import tachiyomi.i18n.MR

/** What a page is called in the navigation bar, null for Mihon's own names and icons. */
internal fun HomeTab.name(names: PageNames): StringResource? = when (names) {
    PageNames.MIHON -> null
    PageNames.MANGAZONE -> when (this) {
        HomeTab.HOME -> MR.strings.page_discover
        HomeTab.LIBRARY -> MR.strings.page_favorites
        HomeTab.HISTORY -> MR.strings.page_recent
        HomeTab.DOWNLOADS -> MR.strings.page_download
        HomeTab.MORE -> MR.strings.page_account
        else -> titleRes
    }
    PageNames.WEBTOON -> when (this) {
        HomeTab.BROWSE -> MR.strings.action_search
        HomeTab.LIBRARY -> MR.strings.page_my
        HomeTab.DOWNLOADS -> MR.strings.page_downloads
        else -> titleRes
    }
}

internal fun HomeTab.icon(names: PageNames, isSelected: Boolean): ImageVector? = when (names) {
    PageNames.MIHON -> null
    PageNames.MANGAZONE -> when (this) {
        HomeTab.HOME -> MaterialSymbols.Rounded.Explore
        HomeTab.LIBRARY -> MaterialSymbols.Rounded.Favorite
        HomeTab.UPDATES -> MaterialSymbols.Rounded.Newspaper
        HomeTab.HISTORY -> MaterialSymbols.Rounded.Book
        HomeTab.BROWSE -> MaterialSymbols.Rounded.Search
        HomeTab.DOWNLOADS -> MaterialSymbols.Rounded.Download
        HomeTab.MORE -> MaterialSymbols.Rounded.Person
    }
    PageNames.WEBTOON -> when (this) {
        HomeTab.HOME -> if (isSelected) MaterialSymbols.RoundedFilled.Home else MaterialSymbols.Rounded.Home
        HomeTab.LIBRARY -> if (isSelected) MaterialSymbols.RoundedFilled.Person else MaterialSymbols.Rounded.Person
        HomeTab.UPDATES -> MaterialSymbols.Rounded.Newspaper
        HomeTab.HISTORY -> MaterialSymbols.Rounded.Schedule
        HomeTab.BROWSE -> MaterialSymbols.Rounded.Search
        HomeTab.DOWNLOADS -> MaterialSymbols.Rounded.Download
        HomeTab.MORE -> MaterialSymbols.Rounded.MoreHoriz
    }
}
