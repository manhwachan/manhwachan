package mihon.feature.social

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.DropdownMenu
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Book
import mihon.icons.materialsymbols.rounded.CalendarMonth
import mihon.icons.materialsymbols.rounded.Favorite
import mihon.icons.materialsymbols.rounded.GridView
import mihon.icons.materialsymbols.rounded.Public
import mihon.icons.materialsymbols.rounded.Security
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import java.text.NumberFormat

/** What the owner of a profile can do with it. */
@Immutable
internal class ProfileEditing(
    val onPicture: () -> Unit = {},
    val onStatus: () -> Unit = {},
    val onPin: (title: String) -> Unit = {},
    val onShowSeries: () -> Unit = {},
)

private enum class ProfileTab(val title: StringResource, val icon: ImageVector) {
    MANGA(MR.strings.social_grid, MaterialSymbols.Rounded.GridView),
    ACTIVITY(MR.strings.social_activity, MaterialSymbols.Rounded.CalendarMonth),
    TASTE(MR.strings.social_taste, MaterialSymbols.Rounded.Favorite),
}

/**
 * @param editing null if the profile isn't the user's own.
 * @param onOpen gets the title of a manga.
 * @param buttons go under the bio, for what else can be done with the profile.
 */
@Composable
internal fun ProfileContent(
    person: Person,
    showcase: Showcase,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    editing: ProfileEditing? = null,
    onOpen: (title: String) -> Unit = {},
    buttons: @Composable () -> Unit = {},
) {
    val profile = person.profile
    var tab by rememberSaveable { mutableStateOf(ProfileTab.MANGA) }
    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box {
            Banner(profile, showcase.banner, Modifier.matchParentSize())
            Column(
                modifier = Modifier
                    .padding(top = contentPadding.calculateTopPadding())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Header(person, showcase.status, editing)
                if (profile.bio.isNotEmpty()) Text(profile.bio, style = MaterialTheme.typography.bodyLarge)
                if (profile.reading.isNotEmpty()) Reading(profile.reading)
                buttons()
            }
        }
        PrimaryTabRow(selectedTabIndex = tab.ordinal, containerColor = Color.Transparent) {
            ProfileTab.entries.forEach {
                Tab(
                    selected = it == tab,
                    onClick = { tab = it },
                    icon = { Icon(it.icon, stringResource(it.title)) },
                    selectedContentColor = MaterialTheme.colorScheme.onSurface,
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        when (tab) {
            ProfileTab.MANGA -> Covers(profile, showcase, editing, onOpen)
            ProfileTab.ACTIVITY -> Page {
                if (profile.days.isEmpty()) Nothing()
                if (profile.days.isNotEmpty()) {
                    Section(stringResource(MR.strings.social_activity)) { Activity(profile.days) }
                }
            }
            ProfileTab.TASTE -> Page {
                if (profile.genres.isEmpty() && profile.likes.isEmpty() && profile.dislikes.isEmpty()) Nothing()
                if (profile.genres.isNotEmpty()) {
                    Section(stringResource(MR.strings.social_genres)) { Chips(profile.genres) }
                }
                Taste(profile)
            }
        }
        Spacer(Modifier.height(contentPadding.calculateBottomPadding() + 16.dp))
    }
}

/** The photo at the top, which fades into the page so that everything on it can be read. */
@Composable
private fun Banner(profile: Profile, banner: String, modifier: Modifier) {
    val photo = remember(banner) { decodePhoto(banner, Showcase.BANNER_LENGTH)?.asImageBitmap() }
    val background = MaterialTheme.colorScheme.background
    Box(modifier) {
        if (photo != null) {
            Image(
                bitmap = photo,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(Modifier.fillMaxSize().background(characterColor(profile.color).copy(alpha = 0.45f)))
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to background.copy(alpha = 0.3f),
                    0.25f to background.copy(alpha = 0.45f),
                    0.65f to background.copy(alpha = 0.92f),
                    0.85f to background,
                ),
            ),
        )
    }
}

@Composable
private fun Header(person: Person, status: String, editing: ProfileEditing?) {
    val profile = person.profile
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(
                text = person.displayName(),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (profile.handle.isNotEmpty()) {
                    Text(
                        text = "@${profile.handle}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (editing != null) {
                    Icon(
                        imageVector = if (profile.public) {
                            MaterialSymbols.Rounded.Public
                        } else {
                            MaterialSymbols.Rounded.Security
                        },
                        contentDescription = stringResource(
                            if (profile.public) MR.strings.social_is_public else MR.strings.social_is_private,
                        ),
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (profile.days.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Figure(profile.chapters, stringResource(MR.strings.recap_chapters))
                    Figure(profile.seriesCount, stringResource(MR.strings.social_series))
                    Figure(profile.streak, stringResource(MR.strings.social_streak))
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(PICTURE_SIZE)) {
            if (editing != null) {
                Thought(status.ifEmpty { stringResource(MR.strings.social_status) }, status.isEmpty(), editing.onStatus)
                PictureButton(profile, PICTURE_SIZE, editing.onPicture)
            } else {
                if (status.isNotEmpty()) Thought(status, isHint = false, onClick = null)
                CharacterPicture(profile, PICTURE_SIZE)
            }
        }
    }
}

/** A bubble that comes out of the picture below it. */
@Composable
private fun Thought(text: String, isHint: Boolean, onClick: (() -> Unit)?) {
    val color = MaterialTheme.colorScheme.surfaceContainerHighest
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp)) {
        Text(
            text = text,
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .background(color)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = if (isHint) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Box(Modifier.padding(start = 22.dp, top = 2.dp).size(10.dp).background(color, CircleShape))
        Box(Modifier.padding(start = 32.dp, top = 1.dp).size(5.dp).background(color, CircleShape))
    }
}

@Composable
private fun Reading(title: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(
            imageVector = MaterialSymbols.Rounded.Book,
            contentDescription = stringResource(MR.strings.social_reading_now),
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(title, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A button of the row under the bio. */
@Composable
internal fun ProfilePill(text: String, icon: ImageVector, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, contentPadding = PaddingValues(start = 12.dp, end = 16.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        Text(text, modifier = Modifier.padding(start = 8.dp), color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun Covers(
    profile: Profile,
    showcase: Showcase,
    editing: ProfileEditing?,
    onOpen: (title: String) -> Unit,
) {
    val items = remember(showcase) { showcase.items() }
    if (items.isEmpty()) {
        Page {
            if (editing != null && !profile.showSeries) {
                Text(
                    text = stringResource(MR.strings.social_grid_off),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = editing.onShowSeries, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(stringResource(MR.strings.social_grid_on))
                }
            } else {
                Nothing()
            }
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items.chunked(COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                row.forEach { Cover(it, editing, onOpen, Modifier.weight(1f)) }
                repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Cover(
    item: ShowcaseItem,
    editing: ProfileEditing?,
    onOpen: (title: String) -> Unit,
    modifier: Modifier,
) {
    val picture = remember(item.cover) { decodePhoto(item.cover)?.asImageBitmap() }
    var isMenuOpen by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .aspectRatio(3f / 4f)
            .background(characterColor((item.title.hashCode() and 0xFF) % CharacterColors.size))
            .clickable { if (editing != null) isMenuOpen = true else onOpen(item.title) }
            .semantics { contentDescription = item.title },
    ) {
        if (picture != null) {
            Image(
                bitmap = picture,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    (if (picture == null) 0f else 0.6f) to Color.Black.copy(alpha = if (picture == null) 0.45f else 0f),
                    1f to Color.Black.copy(alpha = 0.7f),
                ),
            ),
        )
        if (picture == null) {
            Text(
                text = item.title,
                modifier = Modifier.align(Alignment.Center).padding(8.dp).clearAndSetSemantics {},
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (item.isPinned) {
            Text(
                text = stringResource(MR.strings.social_pinned),
                modifier = Modifier
                    .padding(6.dp)
                    .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.extraSmall)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        Row(
            modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = MaterialSymbols.Rounded.Book,
                contentDescription = stringResource(MR.strings.recap_chapters),
                modifier = Modifier.size(16.dp),
                tint = Color.White,
            )
            Text(
                text = NumberFormat.getIntegerInstance().format(item.chapters),
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
            )
        }
        if (editing != null) {
            DropdownMenu(expanded = isMenuOpen, onDismissRequest = { isMenuOpen = false }) {
                DropdownMenuItem(
                    text = {
                        Text(stringResource(if (item.isPinned) MR.strings.social_unpin else MR.strings.social_pin))
                    },
                    onClick = {
                        isMenuOpen = false
                        editing.onPin(item.title)
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(MR.strings.action_search)) },
                    onClick = {
                        isMenuOpen = false
                        onOpen(item.title)
                    },
                )
            }
        }
    }
}

@Composable
private fun Page(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        content = content,
    )
}

@Composable
private fun Nothing() {
    Text(
        text = stringResource(MR.strings.social_nothing),
        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private const val COLUMNS = 3
private val PICTURE_SIZE = 112.dp

@Composable
internal fun Taste(profile: Profile) {
    if (profile.likes.isNotEmpty()) {
        Section(stringResource(MR.strings.social_likes)) { Text(profile.likes) }
    }
    if (profile.dislikes.isNotEmpty()) {
        Section(stringResource(MR.strings.social_dislikes)) { Text(profile.dislikes) }
    }
}

@Composable
internal fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

@Composable
internal fun Chips(texts: List<String>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        texts.forEach {
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(
                    text = it,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun Figure(number: Int, label: String) {
    Column {
        Text(
            text = NumberFormat.getIntegerInstance().format(number),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A square for every day, a week to each column, stronger the more was read. */
@Composable
private fun Activity(days: String) {
    val empty = MaterialTheme.colorScheme.surfaceVariant
    val full = MaterialTheme.colorScheme.primary
    val weeks = (days.length + 6) / 7
    val description = stringResource(MR.strings.social_activity_description, days.count { it != '0' }, days.length)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(weeks / 7f)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        val cell = size.width / weeks
        val square = cell * 0.82f
        days.forEachIndexed { index, digit ->
            val level = digit.digitToIntOrNull() ?: 0
            drawRoundRect(
                color = if (level == 0) empty else full.copy(alpha = 0.25f + 0.1875f * level),
                topLeft = Offset(index / 7 * cell, index % 7 * cell),
                size = Size(square, square),
                cornerRadius = CornerRadius(square * 0.22f),
            )
        }
    }
}
