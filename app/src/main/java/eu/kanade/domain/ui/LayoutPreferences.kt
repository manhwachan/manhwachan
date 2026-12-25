package eu.kanade.domain.ui

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.ui.model.AppLayout
import eu.kanade.domain.ui.model.AppTheme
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
    private val uiPreferences: UiPreferences,
) {

    val preset: Preference<LayoutPreset> = preferenceStore.getEnum("pref_layout_preset", LayoutPreset.MIHON)

    private val custom: Preference<AppLayout> = preferenceStore.getObjectFromString(
        key = "pref_layout_custom",
        defaultValue = AppLayout(),
        serializer = AppLayout::serialize,
        deserializer = AppLayout::deserialize,
    )

    /** The user's own choice of colors, to go back to after a layout that comes with its own. */
    private val ownTheme: Preference<AppTheme> = preferenceStore.getEnum(
        "pref_layout_own_theme",
        uiPreferences.appTheme.defaultValue(),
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
        // The user's own layout is colored like the one it was started from
        if (new != LayoutPreset.CUSTOM) applyTheme(new.theme)
    }

    private fun applyTheme(theme: AppTheme?) {
        val current = uiPreferences.appTheme.get()
        if (LayoutPreset.entries.none { it.theme == current }) ownTheme.set(current)
        uiPreferences.appTheme.set(theme ?: ownTheme.get())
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
