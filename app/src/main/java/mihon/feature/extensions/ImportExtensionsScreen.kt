package mihon.feature.extensions

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.extension.model.Extension
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mihon.icons.custommaterialsymbols.CustomMaterialSymbols
import mihon.icons.custommaterialsymbols.rounded.QrCode
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** Takes the address of a store, or the code of another phone, and installs everything in it at once. */
class ImportExtensionsScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = metroViewModel<ImportExtensionsViewModel>()
        val state by viewModel.state.collectAsStateWithLifecycle()
        val progress by viewModel.progress.collectAsStateWithLifecycle()
        var isChoosing by rememberSaveable { mutableStateOf(false) }

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(MR.strings.import_extensions),
                    navigateUp = navigator::pop,
                    scrollBehavior = it,
                )
            },
        ) { contentPadding ->
            ImportExtensionsContent(
                state = state,
                progress = progress,
                onImport = viewModel::import,
                onScan = rememberSourceScanner(),
                onInstall = { if (viewModel.installsInApp == null) isChoosing = true else viewModel.install() },
                contentPadding = contentPadding,
            )
        }

        if (isChoosing) {
            InstallChoiceDialog(
                onChoose = {
                    isChoosing = false
                    viewModel.installsInApp = it
                    viewModel.install()
                },
                onDismiss = { isChoosing = false },
            )
        }

        LaunchedEffect(progress?.isFinished) { if (progress?.isFinished == true) viewModel.find() }
    }
}

@Composable
internal fun ImportExtensionsContent(
    state: ImportExtensionsViewModel.State,
    progress: ImportProgress?,
    onImport: (String) -> Unit,
    /** Hands over what was scanned. Null without a camera. */
    onScan: ((onResult: (String) -> Unit) -> Unit)?,
    onInstall: () -> Unit,
    contentPadding: PaddingValues,
) {
    var url by rememberSaveable { mutableStateOf("") }
    val canImport = url.isNotBlank() && !state.isLoading
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val find: (String) -> Unit = {
        url = it
        onImport(it)
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(MR.strings.import_extensions_info), style = MaterialTheme.typography.bodyLarge)
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(MR.strings.sources_link)) },
                    trailingIcon = {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    val text = clipboard.getClipEntry()?.clipData?.getItemAt(0)?.text
                                    if (!text.isNullOrBlank()) url = SourceLinks.toText(SourceLinks.fromText("$text"))
                                }
                            },
                        ) { Text(stringResource(MR.strings.sources_paste)) }
                    },
                    supportingText = if (state.hasFailed) {
                        {
                            Text(
                                if (state.failed.isEmpty()) {
                                    stringResource(MR.strings.import_extensions_failed)
                                } else {
                                    stringResource(MR.strings.sources_failed, state.failed.joinToString("\n"))
                                },
                            )
                        }
                    } else {
                        null
                    },
                    isError = state.hasFailed,
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(onGo = { if (canImport) onImport(url) }),
                )
                Button(onClick = { onImport(url) }, enabled = canImport, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(MR.strings.import_extensions_action))
                }
                if (onScan != null) {
                    OutlinedButton(
                        onClick = { onScan(find) },
                        enabled = !state.isLoading,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(CustomMaterialSymbols.Rounded.QrCode, null, Modifier.size(20.dp))
                        Text(stringResource(MR.strings.sources_scan), Modifier.padding(start = 8.dp))
                    }
                }
                Text(
                    text = stringResource(MR.strings.import_extensions_trust),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                if (state.isLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (state.installed > 0 && progress == null) {
                    Text(
                        text = pluralStringResource(
                            MR.plurals.import_extensions_done,
                            state.installed,
                            state.installed,
                        ),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
        if (progress != null) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val failed = progress.failed
                    if (failed != null) {
                        val installed = progress.total - failed.size
                        Text(
                            text = pluralStringResource(MR.plurals.import_extensions_done, installed, installed),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (failed.isNotEmpty()) {
                            Text(stringResource(MR.strings.shared_library_missing, failed.joinToString()))
                        }
                    } else {
                        Text(
                            text = stringResource(MR.strings.import_extensions_progress, progress.done, progress.total),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        LinearProgressIndicator(
                            progress = { progress.done.toFloat() / progress.total },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
        if (progress?.isFinished != false && state.extensions.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val count = state.extensions.size
                    Text(
                        text = pluralStringResource(MR.plurals.import_extensions_found, count, count),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Button(onClick = onInstall, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(MR.strings.import_extensions_install))
                    }
                }
            }
            items(state.extensions, key = { it.pkgName }) { extension ->
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(extension.iconUrl, contentDescription = null, modifier = Modifier.size(36.dp))
                    Text(
                        text = extension.name,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = extension.lang.uppercase(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        } else if (state.isImported && progress == null) {
            item {
                Text(stringResource(MR.strings.import_extensions_none), modifier = Modifier.padding(16.dp))
            }
        }
    }
}

/** Opens the camera to read the code of [ShareSourcesScreen]. */
@Composable
private fun rememberSourceScanner(): ((onResult: (String) -> Unit) -> Unit)? {
    val context = LocalContext.current
    val prompt = stringResource(MR.strings.sources_scan_prompt)
    val hasCamera = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    var onResult by remember { mutableStateOf<(String) -> Unit>({}) }
    val launcher = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.let { onResult(it) }
    }
    if (!hasCamera) return null
    return { callback ->
        onResult = callback
        launcher.launch(
            ScanOptions()
                .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                .setPrompt(prompt)
                .setBeepEnabled(false)
                .setOrientationLocked(false),
        )
    }
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class ImportExtensionsViewModel(
    private val importer: ExtensionImporter,
) : ViewModel() {

    data class State(
        val extensions: List<Extension.Available> = emptyList(),
        val installed: Int = 0,
        val isLoading: Boolean = false,
        val hasFailed: Boolean = false,
        /** The addresses where nothing was found, when others did have something. */
        val failed: List<String> = emptyList(),
        val isImported: Boolean = false,
    )

    private val mutableState = MutableStateFlow(State())
    val state = mutableState.asStateFlow()

    val progress = importer.progress

    var installsInApp: Boolean?
        get() = importer.installsInApp
        set(value) {
            importer.installsInApp = value
        }

    init {
        importer.clear()
        find()
    }

    fun find() {
        viewModelScope.launch {
            val missing = withContext(Dispatchers.Default) { importer.findMissing() }
            mutableState.update { it.copy(extensions = missing, installed = importer.countInstalled()) }
        }
    }

    fun import(url: String) {
        if (state.value.isLoading) return
        importer.clear()
        mutableState.update { it.copy(isLoading = true, hasFailed = false, isImported = false) }
        viewModelScope.launch {
            // More than one when it comes from another phone
            val links = SourceLinks.fromText(url)
            val failed = links.filter { importer.addStore(it).isFailure }
            val missing = withContext(Dispatchers.Default) { importer.findMissing() }
            val foundAny = failed.size < links.size
            mutableState.value = State(
                extensions = missing,
                installed = importer.countInstalled(),
                hasFailed = !foundAny || failed.isNotEmpty(),
                failed = if (foundAny) failed else emptyList(),
                isImported = foundAny,
            )
        }
    }

    fun install() {
        importer.clear()
        importer.start(state.value.extensions)
    }
}
