package mihon.feature.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.TabOptions
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.history.components.HistoryDeleteDialog
import eu.kanade.presentation.util.Tab
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.data.library.LibraryUpdateWorker
import eu.kanade.tachiyomi.ui.download.DownloadQueueScreen
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.launch
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.CollectionsBookmark
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.Refresh
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen

/** The library as one list, with what was read last first. [onOpenLibrary] opens the one with categories. */
@Composable
fun MySeries(onOpenLibrary: () -> Unit) {
    val navigator = LocalNavigator.currentOrThrow
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val viewModel = metroViewModel<PagesViewModel>()
    val shelf by viewModel.shelf.collectAsState()
    var toDelete by remember { mutableStateOf<HistoryWithRelations?>(null) }

    MySeriesPage(
        shelf = shelf,
        onOpenLibrary = onOpenLibrary,
        onUpdate = { scope.launch { LibraryUpdateWorker.startNow(context.workManager) } },
        onOpen = { navigator.push(MangaScreen(it)) },
        onContinue = { history -> scope.launch { viewModel.chapterToContinue(history)?.let(context::read) } },
        onRead = { manga -> scope.launch { viewModel.chapterToContinue(manga)?.let(context::read) } },
        onDelete = { toDelete = it },
    )

    toDelete?.let { history ->
        HistoryDeleteDialog(
            onDismissRequest = { toDelete = null },
            onDelete = { all -> viewModel.removeFromHistory(history, everything = all) },
        )
    }

    LaunchedEffect(shelf.isLoading) {
        if (!shelf.isLoading) (context as? MainActivity)?.ready = true
    }
}

@Composable
internal fun MySeriesPage(
    shelf: Shelf,
    onOpenLibrary: () -> Unit,
    onUpdate: () -> Unit,
    onOpen: (Long) -> Unit,
    onContinue: (HistoryWithRelations) -> Unit,
    onRead: (Manga) -> Unit,
    onDelete: (HistoryWithRelations) -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        topBar = {
            Column {
                AppBar(
                    titleContent = { Text(stringResource(MR.strings.page_my_series), fontWeight = FontWeight.Bold) },
                    actions = {
                        AppBarActions(
                            listOf(
                                AppBar.Action(
                                    title = stringResource(MR.strings.page_whole_library),
                                    icon = MaterialSymbols.Rounded.CollectionsBookmark,
                                    onClick = onOpenLibrary,
                                ),
                            ),
                        )
                    },
                )
                LineTabs(
                    tabs = listOf(
                        stringResource(MR.strings.page_recent),
                        stringResource(MR.strings.page_subscribed),
                        stringResource(MR.strings.page_downloads),
                    ),
                    selected = tab,
                    onSelect = { tab = it },
                )
            }
        },
    ) { contentPadding ->
        val isEmpty = when (tab) {
            0 -> shelf.recent.isEmpty()
            1 -> shelf.library.isEmpty()
            else -> shelf.downloads.isEmpty()
        }
        when {
            shelf.isLoading -> LoadingScreen(Modifier.padding(contentPadding))
            isEmpty -> EmptyScreen(
                stringRes = when (tab) {
                    0 -> MR.strings.information_no_recent_manga
                    1 -> MR.strings.information_empty_library
                    else -> MR.strings.downloads_empty
                },
                modifier = Modifier.padding(contentPadding),
            )
            else -> ScrollbarLazyColumn(contentPadding = contentPadding) {
                if (tab < 2) {
                    item(key = "counts-$tab") {
                        Counts(
                            total = if (tab == 0) shelf.recent.size else shelf.library.size,
                            unread = shelf.unreadCount,
                            onUpdate = onUpdate,
                        )
                    }
                }
                when (tab) {
                    0 -> items(shelf.recent, key = { "recent-${it.mangaId}" }) { history ->
                        SeriesRow(
                            cover = history.coverData,
                            title = history.title,
                            author = shelf.authors[history.mangaId],
                            info = stringResource(MR.strings.page_last_read, relativeDateText(history.readAt)),
                            onClick = { onOpen(history.mangaId) },
                            onLongClick = { onDelete(history) },
                        ) {
                            OutlinedBox(
                                text = stringResource(MR.strings.page_continue),
                                detail = history.chapterNumber.takeIf {
                                    it >= 0
                                }?.let { "# ${formatChapterNumber(it)}" },
                                onClick = { onContinue(history) },
                            )
                        }
                    }
                    1 -> items(shelf.library.sortedByDescending { it.latestUpload }, key = { "own-${it.id}" }) { item ->
                        SeriesRow(
                            cover = item.manga,
                            title = item.manga.title,
                            author = item.manga.author,
                            info = if (item.unreadCount > 0) {
                                pluralStringResource(
                                    MR.plurals.library_num_unread,
                                    count = item.unreadCount.toInt(),
                                    item.unreadCount,
                                )
                            } else {
                                stringResource(MR.strings.home_all_read)
                            },
                            onClick = { onOpen(item.id) },
                        ) {
                            OutlinedBox(
                                text = stringResource(
                                    if (item.hasStarted) MR.strings.page_continue else MR.strings.manga_read,
                                ),
                                detail = null,
                                onClick = { onRead(item.manga) },
                            )
                        }
                    }
                    else -> downloadRows(shelf, onOpen)
                }
            }
        }
    }
}

@Composable
private fun Counts(total: Int, unread: Int, onUpdate: () -> Unit) {
    Column {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onUpdate) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Refresh,
                        contentDescription = stringResource(MR.strings.action_update_library),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    text = stringResource(MR.strings.page_series_total, total).uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Text(
                text = stringResource(MR.strings.page_series_unread, unread).uppercase(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge,
            )
        }
        HorizontalDivider()
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.downloadRows(shelf: Shelf, onOpen: (Long) -> Unit) {
    items(shelf.downloads, key = { "downloaded-${it.first.id}" }) { (manga, count) ->
        SeriesRow(
            cover = manga,
            title = manga.title,
            author = manga.author,
            info = pluralStringResource(MR.plurals.manga_num_chapters, count = count, count),
            onClick = { onOpen(manga.id) },
        )
    }
}

/** Every manga with downloaded chapters. */
data object DownloadsTab : Tab {

    override val options: TabOptions
        @Composable
        get() = TabOptions(
            index = 5u,
            title = stringResource(MR.strings.label_downloaded),
            icon = rememberVectorPainter(MaterialSymbols.Rounded.Download),
        )

    override suspend fun onReselect(navigator: Navigator) {
        navigator.push(DownloadQueueScreen)
    }

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val shelf by metroViewModel<PagesViewModel>().shelf.collectAsState()
        DownloadsPage(
            shelf = shelf,
            onOpen = { navigator.push(MangaScreen(it)) },
            onOpenQueue = { navigator.push(DownloadQueueScreen) },
        )
    }
}

@Composable
internal fun DownloadsPage(shelf: Shelf, onOpen: (Long) -> Unit, onOpenQueue: () -> Unit) {
    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(MR.strings.page_download),
                actions = {
                    AppBarActions(
                        listOf(
                            AppBar.Action(
                                title = stringResource(MR.strings.label_download_queue),
                                icon = MaterialSymbols.Rounded.Download,
                                onClick = onOpenQueue,
                            ),
                        ),
                    )
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding: PaddingValues ->
        when {
            shelf.isLoading -> LoadingScreen(Modifier.padding(contentPadding))
            shelf.downloads.isEmpty() -> EmptyScreen(
                stringRes = MR.strings.downloads_empty,
                modifier = Modifier.padding(contentPadding),
            )
            else -> ScrollbarLazyColumn(contentPadding = contentPadding) { downloadRows(shelf, onOpen) }
        }
    }
}
