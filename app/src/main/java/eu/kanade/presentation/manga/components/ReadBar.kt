package eu.kanade.presentation.manga.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.domain.ui.model.ChapterStyle
import eu.kanade.domain.ui.model.ReadBar
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.ui.manga.ChapterList
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.Sort
import mihon.icons.materialsymbols.rounded.Favorite
import mihon.icons.materialsymbols.roundedfilled.Bookmark
import mihon.icons.materialsymbols.roundedfilled.CheckCircle
import mihon.icons.materialsymbols.roundedfilled.Favorite
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Instant

/** How many chapters are next to each other when only their numbers are shown. */
const val CHAPTERS_IN_ROW = 4

/** Bar at the bottom of the manga page with the button to read, and in some layouts to add it to the library. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MangaReadBar(
    style: ReadBar,
    nextChapter: Double?,
    favorite: Boolean,
    onRead: () -> Unit,
    onFavorite: () -> Unit,
    onEditCategory: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    if (style == ReadBar.READ) {
        // From edge to edge, with the color also behind the system's buttons
        Box(
            modifier = modifier
                .fillMaxWidth()
                .background(colors.primaryContainer)
                .clickable(role = Role.Button, onClick = onRead)
                .navigationBarsPadding()
                .heightIn(min = 56.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (nextChapter != null && nextChapter >= 0) {
                    stringResource(MR.strings.manga_read_episode, formatChapterNumber(nextChapter))
                } else {
                    stringResource(MR.strings.manga_read)
                },
                color = colors.onPrimaryContainer,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
            )
        }
        return
    }
    Column(modifier.background(colors.surface)) {
        HorizontalDivider()
        Row(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .combinedClickable(role = Role.Button, onLongClick = onEditCategory, onClick = onFavorite)
                    .semantics { selected = favorite }
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val tint = if (favorite) colors.primary else colors.onSurfaceVariant
                Icon(
                    imageVector = if (favorite) {
                        MaterialSymbols.RoundedFilled.Favorite
                    } else {
                        MaterialSymbols.Rounded.Favorite
                    },
                    contentDescription = null,
                    tint = tint,
                )
                Text(
                    text = stringResource(MR.strings.manga_favorite),
                    color = tint,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            Button(
                onClick = onRead,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = CircleShape,
            ) {
                Text(
                    text = if (nextChapter != null && nextChapter >= 0) {
                        stringResource(MR.strings.manga_read) + " " +
                            stringResource(MR.strings.manga_chapter_short, formatChapterNumber(nextChapter))
                    } else {
                        stringResource(MR.strings.manga_read)
                    },
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

/** Two figures next to each other, above the numbers of the chapters. */
@Composable
fun MangaFigures(chapterCount: Int, lastUpdate: Instant?, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Figure("$chapterCount", stringResource(MR.strings.chapters), Modifier.weight(1f))
        if (lastUpdate != null) {
            Figure(relativeDateText(lastUpdate), stringResource(MR.strings.manga_updated), Modifier.weight(1f))
        }
    }
}

@Composable
private fun Figure(value: String, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/**
 * Title above the chapters in the layouts that show more than their names.
 *
 * @param showsNames whether the numbers are swapped for the full list, with [onToggleNames] to change it.
 */
@Composable
fun StyledChapterHeader(
    style: ChapterStyle,
    enabled: Boolean,
    chapterCount: Int,
    isNewestFirst: Boolean,
    showsNames: Boolean,
    onToggleNames: () -> Unit,
    onSort: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    if (style == ChapterStyle.EPISODES) {
        Column(modifier) {
            Column(
                modifier = Modifier.padding(start = 16.dp).width(IntrinsicWidth),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(MR.strings.manga_episodes),
                    modifier = Modifier.padding(vertical = 12.dp),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(Modifier.fillMaxWidth().height(3.dp).background(colors.onSurface))
            }
            HorizontalDivider()
            Row(
                modifier = Modifier.padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = pluralStringResource(MR.plurals.manga_num_episodes, count = chapterCount, chapterCount),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                )
                HeaderButton(
                    text = stringResource(if (isNewestFirst) MR.strings.manga_newest else MR.strings.manga_oldest),
                    enabled = enabled,
                    onClick = onSort,
                    hasSortIcon = true,
                )
            }
            HorizontalDivider()
        }
        return
    }
    Row(
        modifier = modifier.padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(MR.strings.chapters),
            modifier = Modifier.weight(1f),
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
        )
        HeaderButton(
            text = stringResource(if (showsNames) MR.strings.manga_show_numbers else MR.strings.manga_see_all),
            enabled = true,
            onClick = onToggleNames,
        )
    }
}

private val IntrinsicWidth = 88.dp

@Composable
private fun HeaderButton(text: String, enabled: Boolean, onClick: () -> Unit, hasSortIcon: Boolean = false) {
    Row(
        modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (hasSortIcon) {
            Icon(
                imageVector = MaterialSymbols.AutoMirroredRounded.Sort,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Up to [CHAPTERS_IN_ROW] chapters by their numbers only. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChapterNumberRow(
    chapters: List<ChapterList.Item>,
    onClick: (ChapterList.Item) -> Unit,
    onLongClick: (ChapterList.Item) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        chapters.forEach { item ->
            val chapter = item.chapter
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(if (item.selected) colors.secondaryContainer else colors.surfaceContainerHigh)
                    .combinedClickable(onLongClick = { onLongClick(item) }) { onClick(item) }
                    .semantics { selected = item.selected },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (chapter.isRecognizedNumber) {
                        stringResource(MR.strings.manga_chapter_short, formatChapterNumber(chapter.chapterNumber))
                    } else {
                        chapter.name
                    },
                    modifier = Modifier.padding(horizontal = 6.dp),
                    color = when {
                        chapter.read -> colors.onSurface.copy(alpha = DISABLED_ALPHA)
                        chapter.lastPageRead > 0 -> colors.primary
                        else -> colors.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
                Row(Modifier.align(Alignment.TopEnd).padding(3.dp)) {
                    if (chapter.bookmark) {
                        Icon(
                            imageVector = MaterialSymbols.RoundedFilled.Bookmark,
                            contentDescription = stringResource(MR.strings.action_filter_bookmarked),
                            modifier = Modifier.size(12.dp),
                            tint = colors.primary,
                        )
                    }
                    if (item.isDownloaded) {
                        Icon(
                            imageVector = MaterialSymbols.RoundedFilled.CheckCircle,
                            contentDescription = stringResource(MR.strings.label_downloaded),
                            modifier = Modifier.size(12.dp),
                            tint = colors.tertiary,
                        )
                    }
                }
            }
        }
        repeat(CHAPTERS_IN_ROW - chapters.size) { Spacer(Modifier.weight(1f)) }
    }
}
