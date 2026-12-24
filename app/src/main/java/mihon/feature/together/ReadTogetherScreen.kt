package mihon.feature.together

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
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
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import logcat.LogPriority
import mihon.domain.source.interactor.UpdateMangaFromRemote
import mihon.feature.sync.SyncPreferences
import mihon.feature.sync.cloud.CloudException
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.interactor.GetChapterByUrlAndMangaId
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import java.io.IOException

data class JoinState(
    val isBusy: Boolean = false,
    val error: StringResource? = null,
    /** Goes into [error]. */
    val detail: String = "",
)

data class OpenReader(val mangaId: Long, val chapterId: Long)

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class ReadTogetherViewModel(
    private val readTogether: ReadTogether,
    private val syncPreferences: SyncPreferences,
    private val sourceManager: SourceManager,
    private val networkToLocalManga: NetworkToLocalManga,
    private val getChapterByUrlAndMangaId: GetChapterByUrlAndMangaId,
    private val updateMangaFromRemote: UpdateMangaFromRemote,
) : ViewModel() {

    private val mutableState = MutableStateFlow(JoinState())
    val state = mutableState.asStateFlow()

    private val openChannel = Channel<OpenReader>(Channel.BUFFERED)
    val open = openChannel.receiveAsFlow()

    fun join(code: String) {
        if (mutableState.value.isBusy) return
        if (syncPreferences.email.get().isEmpty()) {
            mutableState.value = JoinState(error = MR.strings.together_sign_in)
            return
        }
        mutableState.value = JoinState(isBusy = true)
        viewModelScope.launch {
            mutableState.value = try {
                find(code)
            } catch (e: CancellationException) {
                throw e
            } catch (e: CloudException.SignedOut) {
                JoinState(error = MR.strings.together_sign_in)
            } catch (e: IOException) {
                logcat(LogPriority.WARN, e)
                JoinState(error = MR.strings.together_error_connection)
            }
        }
    }

    private suspend fun find(code: String): JoinState {
        val room = readTogether.join(code) ?: return JoinState(error = MR.strings.together_error_code)
        if (sourceManager.get(room.manga.source) == null) {
            readTogether.leave()
            return JoinState(error = MR.strings.together_error_source, detail = room.manga.sourceName)
        }
        val manga = networkToLocalManga(
            Manga.create().copy(source = room.manga.source, url = room.manga.url, title = room.manga.title),
        )
        val chapterUrl = readTogether.friendPosition.value?.chapterUrl
        suspend fun chapter() = chapterUrl?.let { getChapterByUrlAndMangaId.await(it, manga.id) }
        val chapter = chapter() ?: run {
            updateMangaFromRemote(manga, fetchDetails = true, fetchChapters = true)
            chapter()
        }
        if (chapter == null) {
            readTogether.leave()
            return JoinState(error = MR.strings.together_error_chapter)
        }
        openChannel.send(OpenReader(manga.id, chapter.id))
        return JoinState()
    }
}

/** Joins a friend who is reading something. */
class ReadTogetherScreen : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = metroViewModel<ReadTogetherViewModel>()
        val state by viewModel.state.collectAsStateWithLifecycle()
        var code by rememberSaveable { mutableStateOf("") }
        val canJoin = code.length == ReadTogether.CODE_LENGTH && !state.isBusy

        LaunchedEffect(viewModel) {
            viewModel.open.collect {
                context.startActivity(ReaderActivity.newIntent(context, it.mangaId, it.chapterId))
            }
        }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(MR.strings.label_read_together),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(contentPadding)
                    .imePadding()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(stringResource(MR.strings.together_join_text), style = MaterialTheme.typography.bodyLarge)
                OutlinedTextField(
                    value = code,
                    onValueChange = { text ->
                        code = text.uppercase().filter { it.isLetterOrDigit() }.take(ReadTogether.CODE_LENGTH)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(MR.strings.together_code)) },
                    supportingText = state.error?.let { { Text(stringResource(it, state.detail)) } },
                    isError = state.error != null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(onGo = { if (canJoin) viewModel.join(code) }),
                )
                Button(onClick = { viewModel.join(code) }, modifier = Modifier.fillMaxWidth(), enabled = canJoin) {
                    Text(
                        stringResource(if (state.isBusy) MR.strings.account_please_wait else MR.strings.together_join),
                    )
                }
                Text(
                    text = stringResource(MR.strings.together_start_text),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
