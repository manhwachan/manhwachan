package eu.kanade.domain.ui

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.ui.model.AppLayout
import eu.kanade.domain.ui.model.LayoutPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences

@Inject
@SingleIn(AppScope::class)
class LayoutPreferences(
    preferenceStore: PreferenceStore,
    private val libraryPreferences: LibraryPreferences,
) {

    val preset: Preference<LayoutPreset> = preferenceStore.getEnum("pref_layout_preset", LayoutPreset.MIHON)

    private val custom: Preference<AppLayout> = preferenceStore.getObjectFromString(
        key = "pref_layout_custom",
        defaultValue = AppLayout(),
        serializer = AppLayout::serialize,
        deserializer = AppLayout::deserialize,
    )

    fun current(): AppLayout = preset.get().layout ?: custom.get()

    fun changes(): Flow<AppLayout> = combine(preset.changes(), custom.changes()) { preset, custom ->
        preset.layout ?: custom
    }

    fun select(new: LayoutPreset) {
        val old = preset.get()
        if (new == old) return
        when {
            // The library's own menu can have changed these since
            old == LayoutPreset.CUSTOM -> custom.set(custom.get().withLibrary())
            // The first own layout starts as a copy of the one in use
            new == LayoutPreset.CUSTOM && !custom.isSet() -> custom.set(current().withLibrary())
        }
        preset.set(new)
        applyLibrary(current())
    }

    /** Changes the user's own layout. */
    fun edit(change: (AppLayout) -> AppLayout) {
        val layout = change(custom.get().withLibrary())
        custom.set(layout)
        applyLibrary(layout)
    }

    private fun AppLayout.withLibrary() = copy(
        libraryDisplay = libraryPreferences.displayMode.get().serialize(),
        libraryColumns = libraryPreferences.portraitColumns.get(),
    )

    private fun applyLibrary(layout: AppLayout) {
        libraryPreferences.displayMode.set(LibraryDisplayMode.deserialize(layout.libraryDisplay))
        libraryPreferences.portraitColumns.set(layout.libraryColumns)
    }
}
