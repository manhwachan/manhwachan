package eu.kanade.presentation.more.settings.screen.appearance

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.ui.model.AccountStyle
import eu.kanade.domain.ui.model.AppLayout
import eu.kanade.domain.ui.model.ChapterStyle
import eu.kanade.domain.ui.model.CoverCorners
import eu.kanade.domain.ui.model.HeaderStyle
import eu.kanade.domain.ui.model.HomeStyle
import eu.kanade.domain.ui.model.HomeTab
import eu.kanade.domain.ui.model.LayoutPreset
import eu.kanade.domain.ui.model.MangaPageStyle
import eu.kanade.domain.ui.model.PageNames
import eu.kanade.domain.ui.model.ReadBar
import eu.kanade.domain.ui.model.TabRowStyle
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.more.settings.widget.PreferenceGroupHeader
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import eu.kanade.presentation.util.Screen
import mihon.app.di.appGraph
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.KeyboardArrowDown
import mihon.icons.materialsymbols.rounded.KeyboardArrowUp
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import kotlin.math.roundToInt

private const val MAX_COLUMNS = 6

/** Choice between the ready-made layouts and the user's own, which can be changed here. */
class LayoutScreen : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val preferences = remember { context.appGraph.layoutPreferences }
        val uiPreferences = remember { context.appGraph.uiPreferences }
        val libraryPreferences = remember { context.appGraph.libraryPreferences }
        val preset by preferences.preset.collectAsState()
        val layout by remember { preferences.changes() }.collectAsState(remember { preferences.current() })
        val display by libraryPreferences.displayMode.collectAsState()
        val columns by libraryPreferences.portraitColumns.collectAsState()

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(MR.strings.pref_layout),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(contentPadding)
                    .padding(vertical = MaterialTheme.padding.small),
            ) {
                PresetRow(selected = preset, custom = layout, onSelect = {
                    val theme = uiPreferences.appTheme.get()
                    preferences.select(it)
                    // Colors are only read when the page is made
                    if (uiPreferences.appTheme.get() != theme) (context as? Activity)?.let(ActivityCompat::recreate)
                })
                Text(
                    text = stringResource(MR.strings.layout_colors_note),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                if (preset == LayoutPreset.CUSTOM) {
                    LayoutEditor(
                        layout = layout.copy(libraryDisplay = display.serialize(), libraryColumns = columns),
                        onEdit = preferences::edit,
                    )
                }
            }
        }
    }
}

@Composable
private fun PresetRow(
    selected: LayoutPreset,
    custom: AppLayout,
    onSelect: (LayoutPreset) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LayoutPreset.entries.forEach { preset ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.medium)
                    .selectable(
                        selected = preset == selected,
                        role = Role.RadioButton,
                        onClick = { onSelect(preset) },
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Shows the layout in use as the start of the user's own
                LayoutPreview(layout = preset.layout ?: custom, isSelected = preset == selected)
                Text(
                    text = stringResource(preset.titleRes),
                    modifier = Modifier.padding(vertical = 8.dp),
                    textAlign = TextAlign.Center,
                    minLines = 2,
                    maxLines = 2,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

/** A tiny library page. */
@Composable
private fun LayoutPreview(layout: AppLayout, isSelected: Boolean) {
    val colors = MaterialTheme.colorScheme
    val isColored = layout.header == HeaderStyle.COLORED
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(9f / 16f)
            .border(
                width = if (isSelected) 3.dp else 1.dp,
                color = if (isSelected) colors.primary else DividerDefaults.color,
                shape = RoundedCornerShape(12.dp),
            )
            .padding(3.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(colors.background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isColored) colors.primaryContainer else colors.background)
                .padding(8.dp),
        ) {
            Bar(if (isColored) colors.onPrimaryContainer else colors.onSurface, width = 28)
        }
        Row(
            modifier = Modifier.padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            val isPills = layout.tabRow == TabRowStyle.PILLS || layout.tabRow == TabRowStyle.DARK_PILLS
            val isText = layout.tabRow == TabRowStyle.TEXT
            repeat(3) { index ->
                Box(
                    modifier = Modifier
                        .size(
                            width = if (isText && index == 0) 22.dp else 16.dp,
                            height = when {
                                isPills -> 8.dp
                                isText && index == 0 -> 6.dp
                                isText -> 4.dp
                                else -> 2.dp
                            },
                        )
                        .background(
                            color = when {
                                index > 0 -> DividerDefaults.color
                                layout.tabRow == TabRowStyle.DARK_PILLS -> colors.inverseSurface
                                isPills -> colors.secondaryContainer
                                else -> colors.primary
                            },
                            shape = CircleShape,
                        ),
                )
            }
        }
        val isList = layout.libraryDisplay == LibraryDisplayMode.List.serialize()
        val columns = if (isList) 1 else layout.libraryColumns.takeIf { it > 0 }?.coerceAtMost(4) ?: 3
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 6.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            repeat(if (isList) 4 else 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(columns) {
                        PreviewCover(layout, isList, Modifier.weight(1f))
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surfaceContainer)
                .padding(6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            layout.shownTabs.forEachIndexed { index, _ ->
                Box(Modifier.size(6.dp).background(if (index == 0) colors.primary else colors.outline, CircleShape))
            }
        }
    }
}

@Composable
private fun PreviewCover(layout: AppLayout, isList: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(
        when (layout.covers) {
            CoverCorners.SQUARE -> 0.dp
            CoverCorners.SMALL -> 2.dp
            CoverCorners.LARGE -> 6.dp
        },
    )
    val art = Brush.verticalGradient(listOf(colors.tertiaryContainer, colors.tertiary))
    if (isList) {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(12.dp).background(art, shape))
            Spacer(Modifier.width(4.dp))
            Bar(colors.outline, width = 24)
        }
        return
    }
    Column(modifier) {
        Box(Modifier.fillMaxWidth().aspectRatio(MangaCover.Book.ratio).background(art, shape))
        if (layout.libraryDisplay == LibraryDisplayMode.ComfortableGrid.serialize()) {
            Spacer(Modifier.height(2.dp))
            Bar(colors.outline, width = 12)
        }
    }
}

@Composable
private fun Bar(color: Color, width: Int) {
    Box(Modifier.size(width = width.dp, height = 4.dp).background(color, CircleShape))
}

@Composable
private fun LayoutEditor(layout: AppLayout, onEdit: ((AppLayout) -> AppLayout) -> Unit) {
    PreferenceGroupHeader(title = stringResource(MR.strings.label_library))
    Choice(
        title = MR.strings.action_display_mode,
        options = listOf(
            LibraryDisplayMode.CompactGrid to MR.strings.layout_display_compact,
            LibraryDisplayMode.ComfortableGrid to MR.strings.layout_display_comfortable,
            LibraryDisplayMode.CoverOnlyGrid to MR.strings.layout_display_covers,
            LibraryDisplayMode.List to MR.strings.action_display_list,
        ),
        selected = LibraryDisplayMode.deserialize(layout.libraryDisplay),
        onSelect = { mode -> onEdit { it.copy(libraryDisplay = mode.serialize()) } },
    )
    if (layout.libraryDisplay != LibraryDisplayMode.List.serialize()) {
        val label = stringResource(MR.strings.pref_library_columns)
        val value = layout.libraryColumns.takeIf { it > 0 }?.toString() ?: stringResource(MR.strings.label_auto)
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text("$label: $value", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = layout.libraryColumns.toFloat(),
                onValueChange = { columns -> onEdit { it.copy(libraryColumns = columns.roundToInt()) } },
                modifier = Modifier.semantics { contentDescription = label },
                valueRange = 0f..MAX_COLUMNS.toFloat(),
                steps = MAX_COLUMNS - 1,
            )
        }
    }
    Choice(
        title = MR.strings.layout_covers,
        options = CoverCorners.entries.map { it to it.titleRes },
        selected = layout.covers,
        onSelect = { value -> onEdit { it.copy(covers = value) } },
    )
    Choice(
        title = MR.strings.layout_tabs,
        options = TabRowStyle.entries.map { it to it.titleRes },
        selected = layout.tabRow,
        onSelect = { value -> onEdit { it.copy(tabRow = value) } },
    )
    SwitchPreferenceWidget(
        title = stringResource(MR.strings.layout_round_badges),
        checked = layout.roundBadges,
        onCheckedChanged = { value -> onEdit { it.copy(roundBadges = value) } },
    )
    SwitchPreferenceWidget(
        title = stringResource(MR.strings.layout_library_bar),
        checked = layout.libraryBar,
        onCheckedChanged = { value -> onEdit { it.copy(libraryBar = value) } },
    )
    SwitchPreferenceWidget(
        title = stringResource(MR.strings.layout_series_list),
        checked = layout.seriesList,
        onCheckedChanged = { value -> onEdit { it.copy(seriesList = value) } },
    )

    PreferenceGroupHeader(title = stringResource(MR.strings.layout_pages))
    Choice(
        title = MR.strings.layout_top,
        options = HeaderStyle.entries.map { it to it.titleRes },
        selected = layout.header,
        onSelect = { value -> onEdit { it.copy(header = value) } },
    )
    Choice(
        title = MR.strings.layout_manga,
        options = MangaPageStyle.entries.map { it to it.titleRes },
        selected = layout.mangaPage,
        onSelect = { value -> onEdit { it.copy(mangaPage = value) } },
    )
    Choice(
        title = MR.strings.layout_chapters,
        options = ChapterStyle.entries.map { it to it.titleRes },
        selected = layout.chapters,
        onSelect = { value -> onEdit { it.copy(chapters = value) } },
    )
    Choice(
        title = MR.strings.layout_read_bar,
        options = ReadBar.entries.map { it to it.titleRes },
        selected = layout.readBar,
        onSelect = { value -> onEdit { it.copy(readBar = value) } },
    )
    if (layout.readBar == ReadBar.NONE) {
        SwitchPreferenceWidget(
            title = stringResource(MR.strings.layout_wide_read),
            checked = layout.wideReadButton,
            onCheckedChanged = { value -> onEdit { it.copy(wideReadButton = value) } },
        )
    }
    if (HomeTab.HOME in layout.shownTabs) {
        Choice(
            title = MR.strings.layout_home,
            options = HomeStyle.entries.map { it to it.titleRes },
            selected = layout.home,
            onSelect = { value -> onEdit { it.copy(home = value) } },
        )
    }
    Choice(
        title = MR.strings.layout_account,
        options = AccountStyle.entries.map { it to it.titleRes },
        selected = layout.account,
        onSelect = { value -> onEdit { it.copy(account = value) } },
    )
    SwitchPreferenceWidget(
        title = stringResource(MR.strings.layout_centered_titles),
        checked = layout.centeredTitles,
        onCheckedChanged = { value -> onEdit { it.copy(centeredTitles = value) } },
    )
    SwitchPreferenceWidget(
        title = stringResource(MR.strings.layout_large_history),
        checked = layout.largeHistory,
        onCheckedChanged = { value -> onEdit { it.copy(largeHistory = value) } },
    )

    PreferenceGroupHeader(title = stringResource(MR.strings.layout_navigation))
    layout.orderedTabs.forEachIndexed { index, tab ->
        TabRowItem(
            tab = tab,
            isShown = tab in layout.shownTabs,
            canMoveUp = index > 0,
            canMoveDown = index < layout.orderedTabs.lastIndex,
            onEdit = onEdit,
        )
    }
    Choice(
        title = MR.strings.layout_names,
        options = PageNames.entries.map { it to it.titleRes },
        selected = layout.names,
        onSelect = { value -> onEdit { it.copy(names = value) } },
    )
    SwitchPreferenceWidget(
        title = stringResource(MR.strings.layout_plain_navigation),
        checked = layout.plainNavigation,
        onCheckedChanged = { value -> onEdit { it.copy(plainNavigation = value) } },
    )
    SwitchPreferenceWidget(
        title = stringResource(MR.strings.layout_navigation_labels),
        checked = layout.tabLabels,
        onCheckedChanged = { value -> onEdit { it.copy(tabLabels = value) } },
    )
    if (layout.tabLabels) {
        SwitchPreferenceWidget(
            title = stringResource(MR.strings.layout_navigation_capitals),
            checked = layout.capitalLabels,
            onCheckedChanged = { value -> onEdit { it.copy(capitalLabels = value) } },
        )
    }
}

@Composable
private fun <T> Choice(
    title: StringResource,
    options: List<Pair<T, StringResource>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            options.forEachIndexed { index, (value, label) ->
                SegmentedButton(
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size),
                    icon = {},
                ) {
                    Text(stringResource(label), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun TabRowItem(
    tab: HomeTab,
    isShown: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onEdit: ((AppLayout) -> AppLayout) -> Unit,
) {
    val title = stringResource(tab.titleRes)
    Row(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        IconButton(onClick = { onEdit { it.moveTab(tab, by = -1) } }, enabled = canMoveUp) {
            Icon(MaterialSymbols.Rounded.KeyboardArrowUp, stringResource(MR.strings.layout_move_up, title))
        }
        IconButton(onClick = { onEdit { it.moveTab(tab, by = 1) } }, enabled = canMoveDown) {
            Icon(MaterialSymbols.Rounded.KeyboardArrowDown, stringResource(MR.strings.layout_move_down, title))
        }
        Spacer(Modifier.width(8.dp))
        // Library and More always stay, as settings and manga are reached from there
        Switch(
            checked = isShown,
            onCheckedChange = { show -> onEdit { it.showTab(tab, show) } },
            modifier = Modifier.semantics { contentDescription = title },
            enabled = tab.canHide,
        )
    }
}
