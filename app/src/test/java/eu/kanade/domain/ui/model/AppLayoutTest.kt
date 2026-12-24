package eu.kanade.domain.ui.model

import eu.kanade.domain.ui.LayoutPreferences
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences

class AppLayoutTest {

    @Test
    fun `layout survives being saved`() {
        val layout = AppLayout()
            .copy(header = HeaderStyle.COLORED, libraryColumns = 4)
            .moveTab(HomeTab.BROWSE, by = -2)
            .showTab(HomeTab.HISTORY, show = false)
        AppLayout.deserialize(layout.serialize()) shouldBe layout
        layout.shownTabs.shouldContainExactly(HomeTab.LIBRARY, HomeTab.BROWSE, HomeTab.UPDATES, HomeTab.MORE)
    }

    @Test
    fun `broken or incomplete saved layouts keep every page reachable`() {
        AppLayout.deserialize("nonsense") shouldBe AppLayout()
        AppLayout.deserialize("""{"tabs":["SOMETHING_NEW"]}""") shouldBe AppLayout()
        AppLayout.deserialize("""{"header":"SOMETHING_NEW"}""") shouldBe AppLayout()
        AppLayout.deserialize("""{"tabs":["MORE"],"hiddenTabs":["LIBRARY","MORE"]}""").shownTabs
            .shouldContainExactly(HomeTab.MORE, HomeTab.LIBRARY, HomeTab.UPDATES, HomeTab.HISTORY, HomeTab.BROWSE)
    }

    @Test
    fun `tabs stay put at the ends and Library and More can't be hidden`() {
        val layout = AppLayout()
        layout.moveTab(HomeTab.LIBRARY, by = -1) shouldBe layout
        layout.moveTab(HomeTab.MORE, by = 1) shouldBe layout
        layout.showTab(HomeTab.LIBRARY, show = false).showTab(HomeTab.MORE, show = false) shouldBe layout
    }

    @Test
    fun `own layout starts from the one in use and is kept when another is chosen`() {
        val store = InMemoryPreferenceStore()
        val library = LibraryPreferences(store)
        val preferences = LayoutPreferences(store, library)
        preferences.current() shouldBe AppLayout()

        preferences.select(LayoutPreset.WEBTOON)
        library.displayMode.get() shouldBe LibraryDisplayMode.ComfortableGrid
        library.portraitColumns.get() shouldBe 3

        preferences.select(LayoutPreset.CUSTOM)
        preferences.current() shouldBe LayoutPreset.WEBTOON.layout
        preferences.edit { it.copy(covers = CoverCorners.LARGE) }
        library.portraitColumns.set(5) // From the library's own menu
        val own = LayoutPreset.WEBTOON.layout!!.copy(covers = CoverCorners.LARGE, libraryColumns = 5)

        preferences.select(LayoutPreset.MIHON)
        preferences.current() shouldBe AppLayout()
        library.portraitColumns.get() shouldBe 0
        library.displayMode.get() shouldBe LibraryDisplayMode.CompactGrid

        preferences.select(LayoutPreset.CUSTOM)
        preferences.current() shouldBe own
        library.portraitColumns.get() shouldBe 5
    }
}
