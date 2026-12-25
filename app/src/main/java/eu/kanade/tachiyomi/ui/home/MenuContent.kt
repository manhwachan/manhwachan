package eu.kanade.tachiyomi.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.ui.model.AccountStyle
import eu.kanade.domain.ui.model.AppLayout
import eu.kanade.domain.ui.model.CoverCorners
import eu.kanade.domain.ui.model.HeaderStyle
import eu.kanade.domain.ui.model.TabRowStyle
import eu.kanade.presentation.more.AppLogo
import eu.kanade.presentation.more.GradientAccountHeader
import eu.kanade.presentation.more.ProfileAccountHeader
import mihon.feature.social.Profile
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.KeyboardArrowRight
import tachiyomi.presentation.core.i18n.stringResource

internal class MenuEntry(val title: String, val icon: ImageVector, val count: Int = 0, val onClick: () -> Unit)

internal class MenuGroup(val title: StringResource?, val entries: List<MenuEntry>)

/**
 * The side menu in the style of the [layout]: the top is that of its More page, the names of the groups look like its
 * category tabs, and the rows are cut like its covers. That way it also follows a layout that the user made.
 */
@Composable
internal fun MenuContent(
    layout: AppLayout,
    profile: Profile,
    account: MenuEntry,
    groups: List<MenuGroup>,
    onClickProfile: () -> Unit,
) {
    Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        when (layout.account) {
            AccountStyle.LIST -> LogoHeader(layout)
            AccountStyle.GRADIENT -> GradientAccountHeader(
                profile = profile,
                account = account.title,
                onClickProfile = onClickProfile,
                onClickAccount = account.onClick,
            )
            AccountStyle.PROFILE -> ProfileAccountHeader(
                profile = profile,
                account = account.title,
                onClickProfile = onClickProfile,
            )
        }
        groups.forEachIndexed { index, group ->
            // Mihon's own look has lines in between instead of names
            if (layout.tabRow == TabRowStyle.LINE) {
                if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 28.dp, vertical = 8.dp))
            } else if (group.title != null) {
                GroupTitle(stringResource(group.title), layout)
            }
            group.entries.forEach { MenuRow(it, layout) }
        }
    }
}

@Composable
private fun LogoHeader(layout: AppLayout) {
    val isColored = layout.header == HeaderStyle.COLORED
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isColored) Modifier.background(MaterialTheme.colorScheme.primaryContainer) else Modifier)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        AppLogo(Modifier.width(176.dp))
    }
}

/** Like the category tabs of the layout. */
@Composable
private fun GroupTitle(title: String, layout: AppLayout) {
    val colors = MaterialTheme.colorScheme
    val text = if (layout.capitalLabels) title.uppercase() else title
    val modifier = Modifier.padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 6.dp).semantics { heading() }
    when (layout.tabRow) {
        TabRowStyle.PILLS, TabRowStyle.DARK_PILLS -> {
            val isDark = layout.tabRow == TabRowStyle.DARK_PILLS
            Text(
                text = text,
                modifier = modifier
                    .background(if (isDark) colors.inverseSurface else colors.secondaryContainer, CircleShape)
                    .padding(horizontal = 14.dp, vertical = 5.dp),
                color = if (isDark) colors.inverseOnSurface else colors.onSecondaryContainer,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        else -> Text(
            text = text,
            modifier = modifier,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleLarge,
        )
    }
}

@Composable
private fun MenuRow(entry: MenuEntry, layout: AppLayout) {
    val colors = MaterialTheme.colorScheme
    val isList = layout.account == AccountStyle.LIST
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (layout.covers == CoverCorners.SQUARE) 0.dp else 12.dp)
            .clip(layout.rowShape())
            .clickable(role = Role.Button, onClick = entry.onClick)
            .heightIn(min = if (isList) 56.dp else 50.dp)
            .padding(horizontal = if (layout.covers == CoverCorners.SQUARE) 20.dp else 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = entry.icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            // Where the pages at the bottom only change color, that's what icons do here too
            tint = if (layout.plainNavigation) colors.primary else colors.onSurfaceVariant,
        )
        Text(
            text = entry.title,
            modifier = Modifier.weight(1f),
            color = if (isList) colors.onSurfaceVariant else colors.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = if (isList) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyLarge,
        )
        if (entry.count > 0) {
            Badge(containerColor = colors.primary, contentColor = colors.onPrimary) { Text(entry.count.toString()) }
        }
        if (layout.account == AccountStyle.PROFILE) {
            Icon(MaterialSymbols.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.onSurfaceVariant)
        }
    }
}

private fun AppLayout.rowShape(): Shape = when (covers) {
    CoverCorners.SQUARE -> RectangleShape
    CoverCorners.SMALL -> if (account == AccountStyle.LIST) CircleShape else RoundedCornerShape(8.dp)
    CoverCorners.LARGE -> RoundedCornerShape(20.dp)
}
