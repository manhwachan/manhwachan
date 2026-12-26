package mihon.feature.sharing

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.more.settings.screen.data.RestoreBackupScreen
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.backup.restore.BackupRestoreWorker
import eu.kanade.tachiyomi.data.backup.restore.RestoreOptions
import eu.kanade.tachiyomi.util.system.toShareIntent
import eu.kanade.tachiyomi.util.system.toast
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import mihon.feature.extensions.InstallChoiceDialog
import mihon.feature.restore.rememberBackupPicker
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Add
import mihon.icons.materialsymbols.rounded.Security
import mihon.icons.materialsymbols.rounded.Share
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.LazyColumnWithAction
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen

/** Sends the library to someone else, or adds theirs. */
class ShareLibraryScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = metroViewModel<ShareLibraryViewModel>()
        val state by viewModel.state.collectAsState()
        val pick = rememberBackupPicker { navigator.push(SharedLibraryScreen(it.toString(), isPicked = true)) }

        LaunchedEffect(Unit) { viewModel.count() }

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(MR.strings.share_library),
                    navigateUp = navigator::pop,
                    scrollBehavior = it,
                )
            },
        ) { contentPadding ->
            ShareLibraryContent(state, onShare = viewModel::share, onAdd = pick, contentPadding = contentPadding)
        }
    }
}

@Composable
internal fun ShareLibraryContent(
    state: ShareLibraryViewModel.State,
    onShare: () -> Unit,
    onAdd: () -> Unit,
    contentPadding: PaddingValues,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(MR.strings.share_library_title),
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(stringResource(MR.strings.share_library_info), style = MaterialTheme.typography.bodyLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
                imageVector = MaterialSymbols.Rounded.Security,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(MR.strings.share_library_private),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (state.manga != null) {
            Text(
                text = if (state.manga == 0) {
                    stringResource(MR.strings.share_library_empty)
                } else {
                    pluralStringResource(MR.plurals.library_num_manga, state.manga, state.manga) + ", " +
                        pluralStringResource(MR.plurals.share_num_extensions, state.extensions, state.extensions)
                },
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Button(
            onClick = onShare,
            enabled = !state.isBusy && (state.manga ?: 0) > 0,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(MaterialSymbols.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(MR.strings.action_share), Modifier.padding(start = 8.dp))
        }
        OutlinedButton(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
            Icon(MaterialSymbols.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(MR.strings.share_library_add), Modifier.padding(start = 8.dp))
        }
    }
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class ShareLibraryViewModel(
    private val context: Context,
    private val sharing: LibrarySharing,
) : ViewModel() {

    /** @property manga null while it's being counted. */
    data class State(val manga: Int? = null, val extensions: Int = 0, val isBusy: Boolean = false)

    private val mutableState = MutableStateFlow(State())
    val state = mutableState.asStateFlow()

    fun count() {
        viewModelScope.launch {
            val (manga, extensions) = sharing.count()
            mutableState.update { it.copy(manga = manga, extensions = extensions) }
        }
    }

    fun share() {
        if (state.value.isBusy) return
        mutableState.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            try {
                context.startActivity(sharing.createFile().toShareIntent(context, LibrarySharing.FILE_TYPE))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
                context.toast(MR.strings.share_library_failed)
            } finally {
                mutableState.update { it.copy(isBusy = false) }
            }
        }
    }
}

/**
 * Shows what's in a file someone sent before it's added. Any other backup goes on to where those are restored.
 *
 * @param isPicked whether it was chosen here to be added, rather than opened from another app.
 */
class SharedLibraryScreen(private val uri: String, private val isPicked: Boolean = false) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = assistedMetroViewModel<SharedLibraryViewModel, SharedLibraryViewModel.Factory> { create(uri) }
        val state by viewModel.state.collectAsState()

        var isChoosing by rememberSaveable { mutableStateOf(false) }

        val received = (state as? SharedLibraryState.Ready)?.library
        LaunchedEffect(received) {
            if (received?.isShared == false) {
                navigator.replace(RestoreBackupScreen(received.file.toString(), combine = isPicked))
            }
        }

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(MR.strings.shared_library),
                    navigateUp = navigator::pop,
                    scrollBehavior = it,
                )
            },
        ) { contentPadding ->
            SharedLibraryContent(
                state = state,
                onChangeInstall = viewModel::setInstall,
                onAdd = { if (viewModel.hasToChoose()) isChoosing = true else viewModel.add() },
                onDone = navigator::pop,
                contentPadding = contentPadding,
            )
        }

        if (isChoosing) {
            InstallChoiceDialog(
                onChoose = {
                    isChoosing = false
                    viewModel.choose(it)
                    viewModel.add()
                },
                onDismiss = { isChoosing = false },
            )
        }
    }
}

sealed interface SharedLibraryState {
    data object Loading : SharedLibraryState
    data object Invalid : SharedLibraryState
    data class Ready(val library: ReceivedLibrary, val install: Boolean = true) : SharedLibraryState

    data class Installing(val done: Int, val total: Int) : SharedLibraryState
    data class Done(val failed: List<String>) : SharedLibraryState
}

private const val MAX_TITLES = 100

@Composable
internal fun SharedLibraryContent(
    state: SharedLibraryState,
    onChangeInstall: (Boolean) -> Unit,
    onAdd: () -> Unit,
    onDone: () -> Unit,
    contentPadding: PaddingValues,
) {
    when (state) {
        SharedLibraryState.Loading -> LoadingScreen(Modifier.padding(contentPadding))
        SharedLibraryState.Invalid -> EmptyScreen(MR.strings.shared_library_invalid, Modifier.padding(contentPadding))
        is SharedLibraryState.Ready -> {
            val library = state.library
            if (!library.isShared) return
            LazyColumnWithAction(
                contentPadding = contentPadding,
                actionLabel = stringResource(MR.strings.combine_backup_action),
                actionEnabled = library.titles.isNotEmpty() || (state.install && library.missing.isNotEmpty()),
                onClickAction = onAdd,
            ) {
                item {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val total = library.titles.size + library.owned
                        Text(
                            text = pluralStringResource(MR.plurals.library_num_manga, total, total),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Text(
                            text = stringResource(MR.strings.shared_library_new, library.titles.size, library.owned),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            text = stringResource(MR.strings.shared_library_info),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                if (library.missing.isNotEmpty()) {
                    item {
                        val stores = library.missing.map { it.storeUrl }.filter { it.isNotBlank() }.distinct()
                            .joinToString()
                            .ifEmpty { stringResource(MR.strings.shared_library_unknown_store) }
                        SwitchPreferenceWidget(
                            title = stringResource(MR.strings.shared_library_extensions),
                            subtitle = library.missing.joinToString { it.name } + "\n" +
                                stringResource(MR.strings.shared_library_extensions_info, stores),
                            checked = state.install,
                            onCheckedChanged = onChangeInstall,
                        )
                    }
                }
                items(library.titles.take(MAX_TITLES)) { title ->
                    Text(
                        text = title,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (library.titles.size > MAX_TITLES) {
                    item {
                        Text(
                            text = stringResource(MR.strings.shared_library_more, library.titles.size - MAX_TITLES),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
        is SharedLibraryState.Installing -> Column(
            modifier = Modifier.padding(contentPadding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(MR.strings.import_extensions_progress, state.done, state.total),
                style = MaterialTheme.typography.titleMedium,
            )
            LinearProgressIndicator(
                progress = { state.done.toFloat() / state.total },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        is SharedLibraryState.Done -> Column(
            modifier = Modifier.padding(contentPadding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(MR.strings.shared_library_done),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineSmall,
            )
            if (state.failed.isNotEmpty()) {
                Text(stringResource(MR.strings.shared_library_missing, state.failed.joinToString()))
            }
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(MR.strings.action_ok))
            }
        }
    }
}

@AssistedInject
class SharedLibraryViewModel(
    @Assisted private val uri: String,
    private val context: Context,
    private val sharing: LibrarySharing,
) : ViewModel() {

    private val mutableState = MutableStateFlow<SharedLibraryState>(SharedLibraryState.Loading)
    val state = mutableState.asStateFlow()

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(uri: String): SharedLibraryViewModel
    }

    init {
        viewModelScope.launch {
            mutableState.value = try {
                SharedLibraryState.Ready(sharing.open(uri.toUri()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.WARN, e)
                SharedLibraryState.Invalid
            }
        }
    }

    fun setInstall(install: Boolean) {
        mutableState.update { if (it is SharedLibraryState.Ready) it.copy(install = install) else it }
    }

    /** Whether the user has yet to say how the sources that come with it are installed. */
    fun hasToChoose(): Boolean {
        val ready = state.value as? SharedLibraryState.Ready ?: return false
        return ready.install && ready.library.missing.isNotEmpty() && sharing.installsInApp == null
    }

    fun choose(inApp: Boolean) {
        sharing.installsInApp = inApp
    }

    fun add() {
        val ready = state.value as? SharedLibraryState.Ready ?: return
        val extensions = ready.library.missing.takeIf { ready.install }.orEmpty()
        mutableState.value = SharedLibraryState.Installing(0, extensions.size.coerceAtLeast(1))
        viewModelScope.launch {
            if (BackupRestoreWorker.isRunning(context.workManager)) {
                context.toast(MR.strings.restore_in_progress)
                mutableState.value = ready
                return@launch
            }
            if (ready.library.titles.isNotEmpty()) addManga(ready.library.file)
            val failed = if (extensions.isEmpty()) {
                emptyList()
            } else {
                sharing.install(extensions) {
                    mutableState.value = SharedLibraryState.Installing(it, extensions.size)
                }
            }
            mutableState.value = SharedLibraryState.Done(failed.map { it.name })
        }
    }

    private fun addManga(file: Uri) =
        BackupRestoreWorker.start(context.workManager, file, RestoreOptions.combining(isShared = true))
}
