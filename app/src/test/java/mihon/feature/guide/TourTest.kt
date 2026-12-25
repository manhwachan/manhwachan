package mihon.feature.guide

import eu.kanade.domain.ui.LayoutPreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.HomeTab
import eu.kanade.domain.ui.model.LayoutPreset
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR

class TourTest {

    private val store = InMemoryPreferenceStore()
    private val layouts = LayoutPreferences(store, LibraryPreferences(store), UiPreferences(store))
    private val tour = Tour(store, layouts)

    private fun Tour.goThrough() {
        while (state.value != null) next()
    }

    @Test
    fun `the app is explained once, and then each layout the first time it's used`() {
        tour.offer()
        tour.state.value?.kind shouldBe TourKind.APP
        tour.goThrough()
        // It went through the pages of this layout too
        tour.offer()
        tour.state.value.shouldBeNull()

        layouts.select(LayoutPreset.WEBTOON)
        tour.offer()
        tour.state.value?.kind shouldBe TourKind.LAYOUT
        tour.goThrough()

        layouts.select(LayoutPreset.MIHON)
        tour.offer()
        layouts.select(LayoutPreset.WEBTOON)
        tour.offer()
        tour.state.value.shouldBeNull()
    }

    @Test
    fun `skipping counts too, and it can be started again`() {
        tour.offer()
        tour.next()
        tour.finish()
        tour.offer()
        tour.state.value.shouldBeNull()
        tour.start(TourKind.APP)
        tour.state.value?.number shouldBe 0
    }

    @Test
    fun `going back stops at the start`() {
        tour.offer()
        tour.next()
        tour.back()
        tour.back()
        tour.state.value?.number shouldBe 0
    }

    @ParameterizedTest
    @EnumSource(LayoutPreset::class)
    fun `every page of a layout is explained, and only those`(preset: LayoutPreset) {
        layouts.select(preset)
        val layout = layouts.current()
        for (stops in listOf(Tour.appTour(layout), Tour.layoutTour(preset, layout))) {
            stops.mapNotNull { (it.spot as? TourSpot.Page)?.page } shouldBe layout.shownTabs
            stops.map { it.spot } shouldContain TourSpot.Menu
            layout.shownTabs shouldContainAll stops.mapNotNull { it.page }
        }
        Tour.appTour(layout).count { it.isAboutSources } shouldBe 1
    }

    @Test
    fun `the user's own layout is explained the way they made it`() {
        layouts.select(LayoutPreset.CUSTOM)
        layouts.edit { it.showTab(HomeTab.HISTORY, false).copy(seriesList = true) }
        val stops = Tour.layoutTour(LayoutPreset.CUSTOM, layouts.current())
        stops.first().text shouldBe MR.strings.tour_layout_custom
        stops.map { it.spot } shouldNotContain TourSpot.Page(HomeTab.HISTORY)
        stops.map { it.text } shouldContain MR.strings.tour_series_text
    }
}
