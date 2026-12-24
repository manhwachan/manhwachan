package mihon.feature.social

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import eu.kanade.presentation.util.Screen
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Public
import mihon.icons.materialsymbols.rounded.Security
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** The account's own profile. */
class ProfileScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = metroViewModel<SocialViewModel>()
        val profile by viewModel.profile.collectAsStateWithLifecycle()
        val isLoaded by viewModel.isLoaded.collectAsStateWithLifecycle()

        SocialPage(
            title = stringResource(MR.strings.label_profile),
            viewModel = viewModel,
            load = viewModel::loadProfile,
            isLoading = profile == null && !isLoaded,
        ) { contentPadding ->
            val person = profile
            if (person == null) {
                Notice(
                    title = stringResource(MR.strings.social_create_title),
                    text = stringResource(MR.strings.social_create_text),
                    button = stringResource(MR.strings.social_create),
                    onClick = { navigator.push(EditProfileScreen()) },
                    contentPadding = contentPadding,
                    character = Character.STAR,
                )
            } else {
                ProfileContent(person, contentPadding) {
                    Visibility(person.profile.public)
                    Button(onClick = { navigator.push(EditProfileScreen()) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(MR.strings.social_edit))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = { navigator.push(FriendsScreen()) },
                            modifier = Modifier.weight(1f),
                        ) { Text(stringResource(MR.strings.label_friends)) }
                        OutlinedButton(
                            onClick = { navigator.push(TwinScreen()) },
                            modifier = Modifier.weight(1f),
                        ) { Text(stringResource(MR.strings.label_twin)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Visibility(isPublic: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (isPublic) MaterialSymbols.Rounded.Public else MaterialSymbols.Rounded.Security,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(if (isPublic) MR.strings.social_is_public else MR.strings.social_is_private),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Someone else's profile. */
class PersonScreen(private val id: String) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = metroViewModel<SocialViewModel>()
        val state by viewModel.person.collectAsStateWithLifecycle()
        val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
        val person = state?.person

        SocialPage(
            title = stringResource(MR.strings.label_profile),
            viewModel = viewModel,
            load = { viewModel.loadPerson(id) },
            isLoading = state == null,
            onDone = { navigator.pop() },
            actions = {
                if (person != null) PersonActions(viewModel, person, state?.relation == Relation.FRIENDS)
            },
        ) { contentPadding ->
            if (person == null) {
                Notice(stringResource(MR.strings.social_hidden), contentPadding)
            } else {
                ProfileContent(person, contentPadding) {
                    PersonButtons(
                        relation = state?.relation ?: Relation.NONE,
                        isBusy = isBusy,
                        onBefriend = { viewModel.befriend(id) },
                        onMessage = { navigator.push(ChatScreen(id)) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun PersonButtons(relation: Relation, isBusy: Boolean, onBefriend: () -> Unit, onMessage: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            onClick = if (relation == Relation.FRIENDS) onMessage else onBefriend,
            enabled = !isBusy && relation != Relation.ASKED,
            modifier = Modifier.weight(1f),
        ) {
            Text(
                stringResource(
                    when (relation) {
                        Relation.NONE -> MR.strings.social_add
                        Relation.ASKED -> MR.strings.social_asked
                        Relation.ASKS_ME -> MR.strings.social_accept
                        Relation.FRIENDS -> MR.strings.social_message
                    },
                ),
            )
        }
    }
}

class EditProfileScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = metroViewModel<SocialViewModel>()
        val stored by viewModel.profile.collectAsStateWithLifecycle()
        val isLoaded by viewModel.isLoaded.collectAsStateWithLifecycle()

        SocialPage(
            title = stringResource(MR.strings.social_edit),
            viewModel = viewModel,
            load = viewModel::loadProfile,
            isLoading = !isLoaded,
            onDone = { navigator.pop() },
        ) { contentPadding ->
            EditContent(stored?.profile, viewModel, contentPadding)
        }
    }
}

/** Keeps what was typed when the screen turns, or Android closes the app while a photo is being picked. */
private val ProfileSaver = Saver<Profile, String>(
    save = { Json.encodeToString(Profile.serializer(), it) },
    restore = { Json.decodeFromString(Profile.serializer(), it) },
)

@Composable
private fun EditContent(stored: Profile?, viewModel: SocialViewModel, contentPadding: PaddingValues) {
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    var draft by rememberSaveable(stateSaver = ProfileSaver) { mutableStateOf(stored ?: Profile()) }
    var isDeleting by rememberSaveable { mutableStateOf(false) }
    val hasHandle = Profile.HANDLE.matches(draft.handle)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .imePadding()
            .padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CharacterPicture(draft, 144.dp, Modifier.align(Alignment.CenterHorizontally))
        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PhotoButtons(
                hasPhoto = draft.photo.isNotEmpty(),
                onPick = { draft = draft.copy(photo = it) },
                onFailed = viewModel::photoFailed,
            )
            Section(stringResource(MR.strings.social_character)) {
                Choices(
                    options = Character.entries,
                    isSelected = { draft.photo.isEmpty() && it.id == draft.avatar },
                    onSelect = { draft = draft.copy(avatar = it.id, photo = "") },
                ) {
                    CharacterPicture(draft.copy(avatar = it.id, photo = ""), 64.dp)
                }
            }
            Section(stringResource(MR.strings.social_color)) {
                Choices(CharacterColors.indices.toList(), { it == draft.color }, { draft = draft.copy(color = it) }) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(CharacterColors[it]))
                }
            }
            Section(stringResource(MR.strings.social_frame)) {
                Choices(CharacterFrames.indices.toList(), { it == draft.frame }, { draft = draft.copy(frame = it) }) {
                    CharacterPicture(draft.copy(frame = it), 56.dp)
                }
            }
            Input(MR.strings.name, draft.name, Profile.NAME_LENGTH) { draft = draft.copy(name = it) }
            OutlinedTextField(
                value = draft.handle,
                onValueChange = { text ->
                    val handle = text.lowercase().filter { it in 'a'..'z' || it in '0'..'9' || it == '_' }.take(20)
                    draft = draft.copy(handle = handle)
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(MR.strings.social_handle)) },
                prefix = { Text("@") },
                supportingText = { Text(stringResource(MR.strings.social_handle_hint)) },
                singleLine = true,
            )
            Input(MR.strings.social_bio, draft.bio, Profile.BIO_LENGTH) { draft = draft.copy(bio = it) }
            Input(MR.strings.social_likes_input, draft.likes, Profile.TASTE_LENGTH) { draft = draft.copy(likes = it) }
            Input(MR.strings.social_dislikes_input, draft.dislikes, Profile.TASTE_LENGTH) {
                draft = draft.copy(dislikes = it)
            }
        }
        Column {
            Option(MR.strings.social_public, MR.strings.social_public_summary, draft.public) {
                draft = draft.copy(public = it)
            }
            Option(MR.strings.social_twin_option, MR.strings.social_twin_summary, draft.twin) {
                draft = draft.copy(twin = it)
            }
            Text(
                text = stringResource(MR.strings.social_what_to_show),
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Option(MR.strings.social_genres, null, draft.showGenres) { draft = draft.copy(showGenres = it) }
            Option(MR.strings.social_show_stats, null, draft.showStats) { draft = draft.copy(showStats = it) }
            Option(MR.strings.recap_top_series, null, draft.showSeries) { draft = draft.copy(showSeries = it) }
            Option(MR.strings.social_reading_now, MR.strings.social_reading_summary, draft.showReading) {
                draft = draft.copy(showReading = it)
            }
        }
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            Button(
                onClick = { viewModel.save(draft) },
                enabled = !isBusy && hasHandle && draft.name.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(if (isBusy) MR.strings.account_please_wait else MR.strings.action_save))
            }
            if (stored != null) {
                TextButton(onClick = { isDeleting = true }, enabled = !isBusy, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(MR.strings.social_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (isDeleting) {
        AlertDialog(
            onDismissRequest = { isDeleting = false },
            title = { Text(stringResource(MR.strings.social_delete)) },
            text = { Text(stringResource(MR.strings.social_delete_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        isDeleting = false
                        viewModel.deleteProfile()
                    },
                ) { Text(stringResource(MR.strings.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { isDeleting = false }) { Text(stringResource(MR.strings.action_cancel)) }
            },
        )
    }
}

@Composable
private fun PhotoButtons(hasPhoto: Boolean, onPick: (String) -> Unit, onFailed: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isReading by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isReading = true
        scope.launch {
            val photo = profilePhoto(context, uri)
            isReading = false
            if (photo != null) onPick(photo) else onFailed()
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            enabled = !isReading,
        ) {
            Text(
                stringResource(
                    when {
                        isReading -> MR.strings.account_please_wait
                        hasPhoto -> MR.strings.social_photo_change
                        else -> MR.strings.social_photo_upload
                    },
                ),
            )
        }
        if (hasPhoto) {
            TextButton(onClick = { onPick("") }) { Text(stringResource(MR.strings.social_photo_remove)) }
        }
        Text(
            text = stringResource(MR.strings.social_photo_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun <T> Choices(
    options: List<T>,
    isSelected: (T) -> Boolean,
    onSelect: (T) -> Unit,
    content: @Composable (T) -> Unit,
) {
    val label = stringResource(MR.strings.social_choice)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { index, option ->
            val selected = isSelected(option)
            Box(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.medium)
                    .selectable(selected, role = Role.RadioButton) { onSelect(option) }
                    .border(
                        width = 3.dp,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.background
                        },
                        shape = MaterialTheme.shapes.medium,
                    )
                    .semantics { contentDescription = "$label ${index + 1}" }
                    .padding(8.dp),
            ) { content(option) }
        }
    }
}

@Composable
private fun Input(
    label: StringResource,
    value: String,
    max: Int,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.take(max)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(label)) },
        maxLines = 4,
    )
}

@Composable
private fun Option(
    title: StringResource,
    summary: StringResource?,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    SwitchPreferenceWidget(
        title = stringResource(title),
        subtitle = summary?.let { stringResource(it) },
        checked = checked,
        onCheckedChanged = onChange,
    )
}
