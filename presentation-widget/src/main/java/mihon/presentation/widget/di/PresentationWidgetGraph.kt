package mihon.presentation.widget.di

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import mihon.presentation.widget.reading.ReadingSource
import tachiyomi.presentation.widget.BaseUpdatesGridGlanceWidget

@ContributesTo(AppScope::class)
interface PresentationWidgetGraph {
    val readingSource: ReadingSource

    fun inject(widget: BaseUpdatesGridGlanceWidget)
}
