package mihon.feature.pages

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.theme.LocalAppLayout
import eu.kanade.presentation.theme.shape
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import tachiyomi.domain.chapter.model.Chapter

internal fun Context.read(chapter: Chapter) = startActivity(ReaderActivity.newIntent(this, chapter.mangaId, chapter.id))

/** Names in capitals with a line under the chosen one. */
@Composable
internal fun LineTabs(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp)
                .selectableGroup(),
        ) {
            tabs.forEachIndexed { index, tab ->
                val isSelected = index == selected
                Column(
                    modifier = Modifier
                        .width(IntrinsicSize.Max)
                        .selectable(selected = isSelected, role = Role.Tab) { onSelect(index) },
                ) {
                    Text(
                        text = tab.uppercase(),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent),
                    )
                }
            }
        }
        HorizontalDivider()
    }
}

/** A square cover with up to three lines of text next to it, and something at the end. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SeriesRow(
    cover: Any?,
    title: String,
    author: String?,
    info: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    end: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier.combinedClickable(onLongClick = onLongClick, onClick = onClick)) {
        Row(
            modifier = Modifier.padding(end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MangaCover.Square(data = cover, modifier = Modifier.size(80.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                )
                if (!author.isNullOrBlank()) {
                    Text(
                        text = author,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (info != null) {
                    Text(
                        text = info,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            end()
        }
        HorizontalDivider()
    }
}

/** An outlined button with a second, smaller line. */
@Composable
internal fun OutlinedBox(text: String, detail: String?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraSmall)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, maxLines = 1, style = MaterialTheme.typography.labelLarge)
        if (detail != null) {
            Text(
                text = detail,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
internal fun PageDots(count: Int, selected: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { index ->
            val color = Color.White
            Spacer(
                Modifier
                    .size(7.dp)
                    .then(
                        if (index == selected) {
                            Modifier.background(color, CircleShape)
                        } else {
                            Modifier.border(1.dp, color, CircleShape)
                        },
                    ),
            )
        }
    }
}

internal val pageCoverShape
    @Composable get() = LocalAppLayout.current.covers.shape
