package mihon.feature.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.TabOptions
import coil3.compose.AsyncImage
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.domain.ui.model.HomeStyle
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.more.AppLogo
import eu.kanade.presentation.theme.LocalAppLayout
import eu.kanade.presentation.util.Tab
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceScreen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import kotlinx.coroutines.launch
import mihon.feature.social.SocialViewModel
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowForward
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.Explore
import mihon.icons.materialsymbols.rounded.Home
import mihon.icons.materialsymbols.rounded.KeyboardArrowRight
import mihon.icons.materialsymbols.rounded.Search
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.interactor.GetRemoteManga
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.screens.LoadingScreen

private const val MAX_BANNERS = 8
private const val MAX_IN_ROW = 15
private const val MAX_RANKED = 9

data object StartTab : Tab {

    override val options: TabOptions
        @Composable
        get() = TabOptions(
            index = 6u,
            title = stringResource(MR.strings.label_home),
            icon = rememberVectorPainter(MaterialSymbols.Rounded.Home),
        )

    override suspend fun onReselect(navigator: Navigator) {
        navigator.push(GlobalSearchScreen())
    }

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val viewModel = metroViewModel<PagesViewModel>()
        val shelf by viewModel.shelf.collectAsState()
        val catalog by viewModel.catalog.collectAsState()
        val profile by metroViewModel<SocialViewModel>().profile.collectAsState()

        LaunchedEffect(Unit) { viewModel.loadCatalog() }
        LaunchedEffect(shelf.isLoading) {
            if (!shelf.isLoading) (context as? MainActivity)?.ready = true
        }

        HomePage(
            shelf = shelf,
            catalog = catalog,
            name = profile?.profile?.name.orEmpty(),
            onSearch = { navigator.push(GlobalSearchScreen()) },
            onOpen = { navigator.push(MangaScreen(it.id, fromSource = !it.favorite)) },
            onContinue = { history -> scope.launch { viewModel.chapterToContinue(history)?.let(context::read) } },
            onOpenLibrary = { scope.launch { HomeScreen.openTab(HomeScreen.Tab.Library()) } },
            onOpenSources = { scope.launch { HomeScreen.openTab(HomeScreen.Tab.Browse()) } },
            onBrowse = { isLatest ->
                catalog?.let {
                    val listing = if (isLatest) GetRemoteManga.QUERY_LATEST else GetRemoteManga.QUERY_POPULAR
                    navigator.push(BrowseSourceScreen(it.sourceId, listing))
                }
            },
        )
    }
}

/** What there is to do on the page. */
private class HomeActions(
    val onOpen: (Manga) -> Unit,
    val onContinue: (HistoryWithRelations) -> Unit,
    val onOpenLibrary: () -> Unit,
    val onBrowse: (isLatest: Boolean) -> Unit,
)

@Composable
internal fun HomePage(
    shelf: Shelf,
    catalog: Catalog?,
    name: String,
    onSearch: () -> Unit,
    onOpen: (Manga) -> Unit,
    onContinue: (HistoryWithRelations) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenSources: () -> Unit,
    onBrowse: (isLatest: Boolean) -> Unit,
) {
    val isBigCover = LocalAppLayout.current.home == HomeStyle.BIG_COVER
    val actions = HomeActions(onOpen, onContinue, onOpenLibrary, onBrowse)
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var genre by rememberSaveable { mutableStateOf("") }

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                titleContent = {
                    if (isBigCover) AppLogo(Modifier.height(32.dp)) else TextTabs(tab) { tab = it }
                },
                actions = {
                    AppBarActions(
                        listOf(
                            AppBar.Action(
                                title = stringResource(MR.strings.action_search),
                                icon = MaterialSymbols.Rounded.Search,
                                onClick = onSearch,
                            ),
                        ),
                    )
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        when {
            shelf.isLoading -> LoadingScreen(Modifier.padding(contentPadding))
            catalog == null && shelf.library.isEmpty() && shelf.recent.isEmpty() -> EmptyScreen(
                stringRes = MR.strings.home_empty,
                modifier = Modifier.padding(contentPadding),
                actions = listOf(
                    EmptyScreenAction(MR.strings.home_add_sources, MaterialSymbols.Rounded.Explore, onOpenSources),
                ),
            )
            else -> LazyColumn(contentPadding = contentPadding) {
                when {
                    isBigCover -> bigCoverPage(shelf, catalog, name, genre, { genre = it }, actions)
                    tab == 0 -> sectionsPage(shelf, catalog, actions)
                    else -> {
                        val isLatest = tab == 2
                        val all = catalog?.let { if (isLatest) it.latest else it.popular }.orEmpty()
                        coverRows(all.ifEmpty { shelf.library.map { it.manga } }, ranked = false, onOpen)
                        if (all.isNotEmpty()) item("more") { MoreButton { onBrowse(isLatest) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun TextTabs(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(MR.strings.home_for_you, MR.strings.all, MR.strings.latest).forEachIndexed { index, title ->
            val isSelected = index == selected
            Text(
                text = stringResource(title),
                modifier = Modifier
                    .selectable(isSelected, role = Role.Tab) { onSelect(index) }
                    .padding(vertical = 8.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                style = if (isSelected) {
                    MaterialTheme.typography.titleLarge
                } else {
                    MaterialTheme.typography.titleMedium
                },
            )
        }
    }
}

private fun banners(shelf: Shelf, catalog: Catalog?): List<Manga> =
    (catalog?.popular.orEmpty().ifEmpty { shelf.updated.map { it.manga } }.ifEmpty { shelf.library.map { it.manga } })
        .take(MAX_BANNERS)

/** A wide banner and rows of covers under it. */
private fun LazyListScope.sectionsPage(shelf: Shelf, catalog: Catalog?, actions: HomeActions) {
    item("banners") { Banners(banners(shelf, catalog), ratio = 16f / 9f, actions.onOpen) }
    if (shelf.updated.isNotEmpty()) {
        item("hot") {
            Section(stringResource(MR.strings.home_hot), hasMark = true, onMore = actions.onOpenLibrary) {
                items(shelf.updated.take(MAX_IN_ROW), key = { it.id }) { item ->
                    CoverCard(
                        manga = item.manga,
                        above = null,
                        below = pluralStringResource(
                            MR.plurals.library_num_unread,
                            count = item.unreadCount.toInt(),
                            item.unreadCount,
                        ),
                        onClick = { actions.onOpen(item.manga) },
                    )
                }
            }
        }
    }
    if (shelf.recent.isNotEmpty()) {
        item("continue") {
            Section(stringResource(MR.strings.home_continue), hasMark = true, onMore = null) {
                items(shelf.recent.take(MAX_IN_ROW), key = { it.mangaId }) { history ->
                    RecentCard(history) { actions.onContinue(history) }
                }
            }
        }
    }
    if (catalog != null) {
        if (catalog.popular.isNotEmpty()) {
            item("recommended") {
                Section(
                    title = stringResource(MR.strings.home_recommended),
                    hasMark = true,
                    onMore = { actions.onBrowse(false) },
                ) {
                    items(catalog.popular.drop(MAX_BANNERS).ifEmpty { catalog.popular }.take(MAX_IN_ROW)) { manga ->
                        CoverCard(manga, above = null, below = manga.author) { actions.onOpen(manga) }
                    }
                }
            }
        }
        if (catalog.latest.isNotEmpty()) {
            item("new") {
                Section(
                    title = stringResource(MR.strings.home_new, catalog.name),
                    hasMark = true,
                    onMore = { actions.onBrowse(true) },
                ) {
                    items(catalog.latest.take(MAX_IN_ROW)) { manga ->
                        CoverCard(manga, above = null, below = manga.author) { actions.onOpen(manga) }
                    }
                }
            }
        }
    }
    item("end") { Spacer(Modifier.height(24.dp)) }
}

/** A big cover from edge to edge, the user's series and what else there is. */
private fun LazyListScope.bigCoverPage(
    shelf: Shelf,
    catalog: Catalog?,
    name: String,
    genre: String,
    onGenre: (String) -> Unit,
    actions: HomeActions,
) {
    item("banners") { Banners(banners(shelf, catalog), ratio = 8f / 5f, actions.onOpen) }
    if (shelf.library.isNotEmpty()) {
        item("series") {
            Section(stringResource(MR.strings.page_my_series), hasMark = false, onMore = actions.onOpenLibrary) {
                val series = shelf.library.sortedByDescending { it.lastRead ?: it.latestUpload }
                items(series.take(MAX_IN_ROW), key = { it.id }) { item ->
                    SubscribedCard(item.manga) { actions.onOpen(item.manga) }
                }
            }
        }
    }
    val owned = shelf.library.mapTo(mutableSetOf()) { it.id }
    val picks = catalog?.run { (latest + popular.drop(MAX_BANNERS)).filter { it.id !in owned }.distinctBy { it.id } }
        .orEmpty()
        .ifEmpty { shelf.library.filter { !it.hasStarted }.map { it.manga } }
    if (picks.isNotEmpty()) {
        item("picks") {
            Section(
                title = if (name.isBlank()) {
                    stringResource(MR.strings.home_picks)
                } else {
                    stringResource(MR.strings.home_recommendations_for, name)
                },
                hasMark = false,
                onMore = if (catalog != null) ({ actions.onBrowse(true) }) else null,
            ) {
                items(picks.take(MAX_IN_ROW), key = { it.id }) { manga ->
                    CoverCard(manga, above = manga.genre?.firstOrNull(), below = manga.author) { actions.onOpen(manga) }
                }
            }
        }
    }
    val ranked = catalog?.popular.orEmpty().ifEmpty { shelf.library.map { it.manga } }
    val genres = ranked.flatMap { it.genre.orEmpty() }.groupingBy { it }.eachCount()
        .filterValues { it >= 3 }.entries.sortedByDescending { it.value }.take(8).map { it.key }
    item("categories") {
        Column {
            SectionTitle(
                title = stringResource(MR.strings.home_by_category).takeIf { genres.isNotEmpty() }
                    ?: stringResource(MR.strings.popular),
                hasMark = false,
                onMore = if (catalog != null) ({ actions.onBrowse(false) }) else null,
            )
            if (genres.isNotEmpty()) GenrePills(genres, genre, onGenre)
        }
    }
    val chosen = if (genre in genres) ranked.filter { genre in it.genre.orEmpty() } else ranked
    coverRows(chosen.take(MAX_RANKED), ranked = true, actions.onOpen)
    item("end") { Spacer(Modifier.height(24.dp)) }
}

@Composable
private fun Banners(manga: List<Manga>, ratio: Float, onOpen: (Manga) -> Unit) {
    if (manga.isEmpty()) return
    val state = rememberPagerState { manga.size }
    Box {
        HorizontalPager(state) { page ->
            val item = manga[page]
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(ratio)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(role = Role.Button) { onOpen(item) },
            ) {
                AsyncImage(
                    model = item,
                    contentDescription = null,
                    modifier = Modifier.matchParentSize(),
                    alignment = Alignment.TopCenter,
                    contentScale = ContentScale.Crop,
                )
                Text(
                    text = item.title,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
                        .padding(start = 24.dp, top = 48.dp, end = 24.dp, bottom = 32.dp),
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
            }
        }
        PageDots(manga.size, state.currentPage, Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp))
    }
}

@Composable
private fun Section(
    title: String,
    hasMark: Boolean,
    onMore: (() -> Unit)?,
    content: LazyListScope.() -> Unit,
) {
    Column {
        SectionTitle(title, hasMark, onMore)
        LazyRow(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

/** @param hasMark whether there's a small colored bar before the title and words, not an arrow, after it. */
@Composable
private fun SectionTitle(title: String, hasMark: Boolean, onMore: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onMore != null) Modifier.clickable(onClick = onMore) else Modifier)
            .padding(start = 16.dp, top = 20.dp, end = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hasMark) {
            Spacer(
                Modifier
                    .padding(end = 8.dp)
                    .size(width = 4.dp, height = 18.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
            )
        }
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium,
        )
        if (onMore != null) {
            if (hasMark) {
                Text(
                    text = stringResource(MR.strings.home_more),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                Icon(MaterialSymbols.Rounded.KeyboardArrowRight, contentDescription = null)
            }
        }
    }
}

@Composable
private fun CoverCard(manga: Manga, above: String?, below: String?, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(108.dp)
            .clickable(onClick = onClick),
    ) {
        MangaCover.Square(data = manga, modifier = Modifier.fillMaxWidth())
        if (above != null) Detail(above, Modifier.padding(top = 6.dp))
        Text(
            text = manga.title,
            modifier = Modifier.padding(top = if (above == null) 6.dp else 0.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (!below.isNullOrBlank()) Detail(below)
    }
}

@Composable
private fun RecentCard(history: HistoryWithRelations, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(108.dp)
            .clickable(onClick = onClick),
    ) {
        MangaCover.Square(data = history.coverData, modifier = Modifier.fillMaxWidth())
        Text(
            text = history.title,
            modifier = Modifier.padding(top = 6.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (history.chapterNumber >= 0) {
            Detail(stringResource(MR.strings.home_read_to, formatChapterNumber(history.chapterNumber)))
        }
    }
}

@Composable
private fun SubscribedCard(manga: Manga, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(120.dp)
            .clip(pageCoverShape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, pageCoverShape)
            .clickable(onClick = onClick),
    ) {
        MangaCover.Square(data = manga, modifier = Modifier.fillMaxWidth(), shape = RectangleShape)
        Column(Modifier.padding(8.dp)) {
            Text(
                text = manga.title,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
            )
            Detail(manga.author.orEmpty())
            Row(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
                    .padding(vertical = 5.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Detail(stringResource(MR.strings.manga_subscribed), Modifier.padding(start = 4.dp))
            }
        }
    }
}

@Composable
private fun Detail(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.labelSmall,
    )
}

@Composable
private fun GenrePills(genres: List<String>, selected: String, onSelect: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        (listOf("") + genres).forEach { genre ->
            val isSelected = genre == selected || (genre.isEmpty() && selected !in genres)
            Text(
                text = genre.ifEmpty { stringResource(MR.strings.all) },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isSelected) colors.inverseSurface else colors.surfaceContainerHigh)
                    .selectable(isSelected, role = Role.Tab) { onSelect(genre) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                color = if (isSelected) colors.inverseOnSurface else colors.onSurface,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

/** Three covers next to each other, with their place on them when they're [ranked]. */
private fun LazyListScope.coverRows(manga: List<Manga>, ranked: Boolean, onOpen: (Manga) -> Unit) {
    items(manga.withIndex().chunked(3), key = { row -> "row-${row.first().value.id}" }) { row ->
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            row.forEach { (index, item) ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpen(item) },
                ) {
                    Box {
                        MangaCover.Book(data = item, modifier = Modifier.fillMaxWidth())
                        if (ranked) {
                            Text(
                                text = "${index + 1}",
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(start = 6.dp),
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    shadow = Shadow(Color.Black, blurRadius = 12f),
                                ),
                            )
                        }
                    }
                    Text(
                        text = item.title,
                        modifier = Modifier.padding(top = 4.dp),
                        maxLines = 2,
                        minLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun MoreButton(onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Text(stringResource(MR.strings.home_more))
        Icon(MaterialSymbols.AutoMirroredRounded.ArrowForward, contentDescription = null, Modifier.size(18.dp))
    }
}
