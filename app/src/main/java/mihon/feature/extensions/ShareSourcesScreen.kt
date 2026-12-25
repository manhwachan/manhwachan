package mihon.feature.extensions

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.google.zxing.common.BitMatrix
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.util.system.copyToClipboard
import kotlinx.coroutines.flow.map
import mihon.domain.extension.interactor.GetExtensionStores
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Add
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.screens.LoadingScreen

/** Takes the user's sources to another phone, as a link or a code to scan. */
class ShareSourcesScreen : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = metroViewModel<ShareSourcesViewModel>()
        val addresses by viewModel.addresses.collectAsState(null)
        val title = stringResource(MR.strings.sources_share)

        Scaffold(
            topBar = { AppBar(title = title, navigateUp = navigator::pop, scrollBehavior = it) },
        ) { contentPadding ->
            val text = addresses?.let(SourceLinks::toText)
            when {
                text == null -> LoadingScreen()
                text.isEmpty() -> EmptyScreen(
                    stringRes = MR.strings.sources_share_empty,
                    modifier = Modifier.padding(contentPadding),
                    actions = listOf(
                        EmptyScreenAction(MR.strings.import_extensions, MaterialSymbols.Rounded.Add) {
                            navigator.push(ImportExtensionsScreen())
                        },
                    ),
                )
                else -> ShareSourcesContent(
                    text = text,
                    onCopy = { context.copyToClipboard(title, text) },
                    onShare = {
                        val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                        context.startActivity(Intent.createChooser(intent, title))
                    },
                    contentPadding = contentPadding,
                )
            }
        }
    }
}

@Composable
internal fun ShareSourcesContent(
    text: String,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    contentPadding: PaddingValues,
) {
    val code = remember(text) { SourceLinks.toQrCode(text) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(MR.strings.sources_share_info),
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyLarge,
        )
        if (code != null) QrCode(code, Modifier.widthIn(max = 300.dp))
        SelectionContainer {
            Text(
                text = text,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onCopy, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(MR.strings.action_copy_link))
            }
            OutlinedButton(onClick = onShare, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(MR.strings.action_share))
            }
        }
        Text(
            text = stringResource(MR.strings.sources_share_how),
            modifier = Modifier.fillMaxWidth(),
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(MR.strings.sources_share_steps),
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

/** Dark on white in every theme, since cameras expect that. */
@Composable
private fun QrCode(code: BitMatrix, modifier: Modifier = Modifier) {
    val description = stringResource(MR.strings.sources_qr_code)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(MaterialTheme.shapes.large)
            .background(Color.White)
            .padding(24.dp)
            .semantics { contentDescription = description },
    ) {
        val cell = size.width / code.width
        for (y in 0 until code.height) {
            for (x in 0 until code.width) {
                // Slightly larger, so that there are no lines in between
                if (code[x, y]) drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
            }
        }
    }
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class ShareSourcesViewModel(getExtensionStores: GetExtensionStores) : ViewModel() {
    val addresses = getExtensionStores.subscribe().map { stores -> stores.map { it.indexUrl } }
}
