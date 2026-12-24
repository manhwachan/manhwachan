package eu.kanade.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.kanade.domain.ui.model.TabRowStyle
import eu.kanade.presentation.theme.LocalAppLayout

@Immutable
data class PillTab(val title: String, val count: Int? = null)

/** Tabs in the style of the layout, for every style but the underlined one of Mihon. */
@Composable
fun PillTabRow(
    tabs: List<PillTab>,
    selectedIndex: Int,
    onClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = LocalAppLayout.current.tabRow
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex.coerceAtLeast(0))
    LaunchedEffect(selectedIndex) {
        if (selectedIndex in tabs.indices) listState.animateScrollToItem(selectedIndex)
    }
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(tabs) { index, tab ->
            val selected = index == selectedIndex
            if (style == TabRowStyle.TEXT) {
                TextTab(tab, selected, onClick = { onClick(index) })
                return@itemsIndexed
            }
            val isDark = style == TabRowStyle.DARK_PILLS
            Surface(
                selected = selected,
                onClick = { onClick(index) },
                modifier = Modifier.semantics { role = Role.Tab },
                shape = CircleShape,
                color = when {
                    selected && isDark -> MaterialTheme.colorScheme.inverseSurface
                    selected -> MaterialTheme.colorScheme.secondaryContainer
                    isDark -> MaterialTheme.colorScheme.surfaceVariant
                    else -> MaterialTheme.colorScheme.background
                },
                contentColor = when {
                    selected && isDark -> MaterialTheme.colorScheme.inverseOnSurface
                    selected -> MaterialTheme.colorScheme.onSecondaryContainer
                    isDark -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> MaterialTheme.colorScheme.onBackground
                },
                border = if (selected || isDark) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Text(
                    text = if (tab.count != null) "${tab.title}  ${tab.count}" else tab.title,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Only words, where the selected one is bigger and in color. */
@Composable
private fun TextTab(tab: PillTab, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .selectable(selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (tab.count != null) "${tab.title}  ${tab.count}" else tab.title,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            style = if (selected) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
            maxLines = 1,
        )
    }
}
