package mihon.feature.guide

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.ui.model.LayoutPreset
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import mihon.app.di.appGraph
import mihon.feature.extensions.ImportExtensionsScreen
import mihon.feature.extensions.ShareSourcesScreen
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.Explore
import mihon.icons.materialsymbols.rounded.Eyeglasses2
import mihon.icons.materialsymbols.rounded.Favorite
import mihon.icons.materialsymbols.rounded.LocalLibrary
import mihon.icons.materialsymbols.rounded.Newspaper
import mihon.icons.materialsymbols.rounded.Schedule
import mihon.icons.materialsymbols.roundedfilled.Extension
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.core.common.Constants
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** Explains the app in words, and starts the tours again. */
class GuideScreen : Screen() {

    @Composable
    override fun Content() {
        val graph = LocalContext.current.appGraph
        val navigator = LocalNavigator.currentOrThrow
        val uriHandler = LocalUriHandler.current
        val preset by remember { graph.layoutPreferences.preset }.collectAsState()

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(MR.strings.guide),
                    navigateUp = navigator::pop,
                    scrollBehavior = it,
                )
            },
        ) { contentPadding ->
            GuideContent(
                preset = preset,
                onStart = {
                    // The home screen shows it
                    graph.tour.start(it)
                    navigator.popUntilRoot()
                },
                onAddSources = { navigator.push(ImportExtensionsScreen()) },
                onShareSources = { navigator.push(ShareSourcesScreen()) },
                onEpisode = { navigator.push(EpisodeScreen()) },
                onHelp = { uriHandler.openUri(Constants.URL_HELP) },
                contentPadding = contentPadding,
            )
        }
    }
}

private class Term(val icon: ImageVector, val name: StringResource, val meaning: StringResource)

private val Terms = listOf(
    Term(MaterialSymbols.RoundedFilled.Extension, MR.strings.label_sources, MR.strings.guide_sources),
    Term(MaterialSymbols.Rounded.LocalLibrary, MR.strings.label_library, MR.strings.guide_library),
    Term(MaterialSymbols.Rounded.Newspaper, MR.strings.label_recent_updates, MR.strings.guide_updates),
    Term(MaterialSymbols.Rounded.Schedule, MR.strings.label_recent_manga, MR.strings.guide_history),
    Term(MaterialSymbols.Rounded.Explore, MR.strings.browse, MR.strings.guide_browse),
    Term(MaterialSymbols.Rounded.Download, MR.strings.label_downloaded, MR.strings.guide_downloads),
    Term(MaterialSymbols.Rounded.Eyeglasses2, MR.strings.vault, MR.strings.guide_private),
    Term(MaterialSymbols.Rounded.Favorite, MR.strings.label_twin, MR.strings.guide_twin),
    Term(MaterialSymbols.RoundedFilled.PlayArrow, MR.strings.label_recap, MR.strings.guide_recap),
)

@Composable
internal fun GuideContent(
    preset: LayoutPreset,
    onStart: (TourKind) -> Unit,
    onAddSources: () -> Unit,
    onShareSources: () -> Unit,
    onEpisode: () -> Unit,
    onHelp: () -> Unit,
    contentPadding: PaddingValues,
) {
    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(MR.strings.guide_tour_info), style = MaterialTheme.typography.bodyLarge)
        Button(onClick = { onStart(TourKind.APP) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(MR.strings.guide_tour))
        }
        OutlinedButton(onClick = { onStart(TourKind.LAYOUT) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(MR.strings.guide_tour_layout, stringResource(preset.titleRes)))
        }
        OutlinedButton(onClick = onEpisode, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(MR.strings.episode))
        }

        Heading(MR.strings.guide_start)
        listOf(
            MR.strings.guide_step_sources,
            MR.strings.guide_step_search,
            MR.strings.guide_step_library,
            MR.strings.guide_step_read,
        ).forEachIndexed { index, text -> Step(index + 1, stringResource(text)) }
        Button(onClick = onAddSources, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(MR.strings.import_extensions))
        }

        Heading(MR.strings.guide_search)
        Text(stringResource(MR.strings.guide_search_text), style = MaterialTheme.typography.bodyLarge)

        Heading(MR.strings.guide_new_phone)
        Text(stringResource(MR.strings.guide_new_phone_text), style = MaterialTheme.typography.bodyLarge)
        OutlinedButton(onClick = onShareSources, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(MR.strings.sources_share))
        }

        Heading(MR.strings.guide_terms)
        Terms.forEach { term ->
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                Icon(term.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = stringResource(term.name),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(stringResource(term.meaning), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        TextButton(onClick = onHelp, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(stringResource(MR.strings.guide_more_help))
        }
    }
}

@Composable
private fun Heading(text: StringResource) {
    Text(
        text = stringResource(text),
        modifier = Modifier.padding(top = 16.dp).semantics { heading() },
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.titleLarge,
    )
}

@Composable
private fun Step(number: Int, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(
            modifier = Modifier.size(28.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number.toString(),
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.labelLarge,
            )
        }
        Text(text, Modifier.weight(1f).padding(top = 2.dp), style = MaterialTheme.typography.bodyLarge)
    }
}
