package eu.kanade.presentation.library.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.KeyboardArrowDown
import tachiyomi.domain.library.model.LibrarySort
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** How much there is and how it's sorted, above the covers. */
@Composable
internal fun LibraryBar(count: Int, sort: LibrarySort.Type, onClick: () -> Unit) {
    Row(
        modifier = Modifier.padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = pluralStringResource(MR.plurals.library_num_manga, count = count, count),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(
            modifier = Modifier
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 44.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(MR.strings.home_sort_by) + " ",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(stringResource(sort.titleRes), maxLines = 1, style = MaterialTheme.typography.bodyMedium)
            Icon(MaterialSymbols.Rounded.KeyboardArrowDown, contentDescription = null)
        }
    }
}

private val LibrarySort.Type.titleRes
    get() = when (this) {
        LibrarySort.Type.Alphabetical -> MR.strings.action_sort_alpha
        LibrarySort.Type.TotalChapters -> MR.strings.action_sort_total
        LibrarySort.Type.LastRead -> MR.strings.action_sort_last_read
        LibrarySort.Type.LastUpdate -> MR.strings.action_sort_last_manga_update
        LibrarySort.Type.UnreadCount -> MR.strings.action_sort_unread_count
        LibrarySort.Type.LatestChapter -> MR.strings.action_sort_latest_chapter
        LibrarySort.Type.ChapterFetchDate -> MR.strings.action_sort_chapter_fetch_date
        LibrarySort.Type.DateAdded -> MR.strings.action_sort_date_added
        LibrarySort.Type.TrackerMean -> MR.strings.action_sort_tracker_score
        LibrarySort.Type.Random -> MR.strings.action_sort_random
    }
