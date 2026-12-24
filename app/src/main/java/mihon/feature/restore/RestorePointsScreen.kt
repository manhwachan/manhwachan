package mihon.feature.restore

import android.content.Context
import android.net.Uri
import android.text.format.DateUtils
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.backup.restore.BackupRestoreWorker
import eu.kanade.tachiyomi.data.backup.restore.RestoreOptions
import eu.kanade.tachiyomi.util.system.toast
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import logcat.LogPriority
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Schedule
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.LazyColumnWithAction
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** Picks a date to bring the library back from. */
class RestorePointsScreen : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = metroViewModel<RestorePointsViewModel>()
        val points by viewModel.points.collectAsStateWithLifecycle()
        val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
        var chosen by remember { mutableStateOf<RestorePoint?>(null) }

        LaunchedEffect(Unit) {
            viewModel.messages.collectLatest { context.toast(it) }
        }

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(MR.strings.restore_points),
                    navigateUp = navigator::pop,
                    scrollBehavior = it,
                )
            },
        ) { contentPadding ->
            LazyColumnWithAction(
                contentPadding = contentPadding,
                actionLabel = stringResource(MR.strings.restore_points_save),
                actionEnabled = !isSaving,
                onClickAction = viewModel::save,
            ) {
                item {
                    Text(
                        text = stringResource(MR.strings.restore_points_info),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                items(points, key = { it.time }) { point ->
                    TextPreferenceWidget(
                        title = dateText(context, point.time),
                        subtitle = pluralStringResource(
                            MR.plurals.restore_point_manga,
                            count = point.mangaCount,
                            point.mangaCount,
                        ),
                        icon = MaterialSymbols.Rounded.Schedule,
                        onPreferenceClick = { chosen = point },
                    )
                }
            }
        }

        chosen?.let { point ->
            AlertDialog(
                onDismissRequest = { chosen = null },
                title = { Text(stringResource(MR.strings.restore_point_title, dateText(context, point.time))) },
                text = { Text(stringResource(MR.strings.restore_point_text)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.restore(point)
                            chosen = null
                        },
                    ) { Text(stringResource(MR.strings.action_restore)) }
                },
                dismissButton = {
                    TextButton(onClick = { chosen = null }) { Text(stringResource(MR.strings.action_cancel)) }
                },
            )
        }
    }

    private fun dateText(context: Context, time: Long): String = DateUtils.formatDateTime(
        context,
        time,
        DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or
            DateUtils.FORMAT_ABBREV_ALL,
    )
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class RestorePointsViewModel(
    private val context: Context,
    private val restorePoints: RestorePoints,
) : ViewModel() {

    val points = restorePoints.points

    private val _isSaving = MutableStateFlow(false)
    val isSaving = _isSaving.asStateFlow()

    private val _messages = Channel<StringResource>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    init {
        viewModelScope.launch { restorePoints.load() }
    }

    fun save() {
        if (_isSaving.value) return
        _isSaving.value = true
        viewModelScope.launch {
            try {
                if (!restorePoints.save()) _messages.send(MR.strings.information_empty_library)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Couldn't save a restore point" }
                _messages.send(MR.strings.restore_points_failed)
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun restore(point: RestorePoint) {
        viewModelScope.launch {
            if (BackupRestoreWorker.isRunning(context.workManager)) {
                _messages.send(MR.strings.restore_in_progress)
                return@launch
            }
            BackupRestoreWorker.start(
                workManager = context.workManager,
                uri = Uri.fromFile(point.file),
                options = RestoreOptions.combining(isShared = false),
            )
            _messages.send(MR.strings.restore_point_started)
        }
    }
}
