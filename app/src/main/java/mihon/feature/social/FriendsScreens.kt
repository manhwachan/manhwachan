package mihon.feature.social

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.content.MediaType
import androidx.compose.foundation.content.ReceiveContentListener
import androidx.compose.foundation.content.consume
import androidx.compose.foundation.content.contentReceiver
import androidx.compose.foundation.content.hasMediaType
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.launch
import mihon.feature.sharing.ShareLibraryScreen
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowForward
import mihon.icons.materialsymbols.rounded.Chat
import mihon.icons.materialsymbols.rounded.GifBox
import mihon.icons.materialsymbols.rounded.Mic
import mihon.icons.materialsymbols.rounded.Photo
import mihon.icons.materialsymbols.rounded.Share
import mihon.icons.materialsymbols.rounded.Sticker
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import kotlin.time.Clock
import kotlin.time.Instant

/** Friends and those who ask to be one, and what they are reading. */
class FriendsScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = metroViewModel<SocialViewModel>()
        val circle by viewModel.circle.collectAsStateWithLifecycle()
        val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
        var handle by rememberSaveable { mutableStateOf("") }

        SocialPage(
            title = stringResource(MR.strings.label_friends),
            viewModel = viewModel,
            load = viewModel::loadCircle,
            isLoading = circle == null,
            actions = {
                IconButton(onClick = { navigator.push(MessagesScreen()) }) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Chat,
                        contentDescription = stringResource(MR.strings.social_messages),
                    )
                }
                IconButton(onClick = { navigator.push(ShareLibraryScreen()) }) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Share,
                        contentDescription = stringResource(MR.strings.share_library),
                    )
                }
            },
        ) { contentPadding ->
            val shown = circle ?: return@SocialPage
            val canAdd = !isBusy && Profile.HANDLE.matches(handle)
            fun add() {
                viewModel.add(handle)
                handle = ""
            }
            LazyColumn(modifier = Modifier.fillMaxSize().imePadding(), contentPadding = contentPadding) {
                item {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = handle,
                            onValueChange = { handle = it.trim().removePrefix("@").lowercase().take(20) },
                            modifier = Modifier.weight(1f),
                            label = { Text(stringResource(MR.strings.social_add_hint)) },
                            prefix = { Text("@") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { if (canAdd) add() }),
                        )
                        Button(onClick = ::add, enabled = canAdd) { Text(stringResource(MR.strings.action_add)) }
                    }
                }
                if (shown.contacts.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(MR.strings.social_no_friends),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                contacts(MR.strings.social_requests, shown.contacts.filter { it.relation == Relation.ASKS_ME }) {
                    PersonRow(
                        person = it.person,
                        subtitle = it.person.profile.bio,
                        onClick = { navigator.push(PersonScreen(it.person.id)) },
                    ) {
                        TextButton(onClick = { viewModel.unfriend(it.person.id) }, enabled = !isBusy) {
                            Text(stringResource(MR.strings.social_decline))
                        }
                        Button(onClick = { viewModel.befriend(it.person.id) }, enabled = !isBusy) {
                            Text(stringResource(MR.strings.social_accept))
                        }
                    }
                }
                contacts(MR.strings.label_friends, shown.contacts.filter { it.relation == Relation.FRIENDS }) {
                    val reading = it.person.profile.reading
                    PersonRow(
                        person = it.person,
                        subtitle = if (reading.isEmpty()) {
                            it.person.profile.bio
                        } else {
                            stringResource(MR.strings.social_is_reading, reading)
                        },
                        onClick = { navigator.push(PersonScreen(it.person.id)) },
                    )
                }
                contacts(MR.strings.social_asked, shown.contacts.filter { it.relation == Relation.ASKED }) {
                    PersonRow(it.person, "", onClick = {}) {
                        TextButton(onClick = { viewModel.unfriend(it.person.id) }, enabled = !isBusy) {
                            Text(stringResource(MR.strings.action_cancel))
                        }
                    }
                }
                if (shown.blocked.isNotEmpty()) {
                    header(MR.strings.social_blocked)
                    items(shown.blocked, key = { "blocked-${it.id}" }) {
                        PersonRow(it, "", onClick = {}) {
                            TextButton(onClick = { viewModel.unblock(it.id) }, enabled = !isBusy) {
                                Text(stringResource(MR.strings.social_unblock))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.header(title: StringResource) {
    item(key = "header-${title.resourceId}") {
        Text(
            text = stringResource(title),
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

private fun LazyListScope.contacts(
    title: StringResource,
    contacts: List<Contact>,
    row: @Composable (Contact) -> Unit,
) {
    if (contacts.isEmpty()) return
    header(title)
    items(contacts, key = { "contact-${it.person.id}" }) { row(it) }
}

@Composable
private fun PersonRow(
    person: Person,
    subtitle: String,
    onClick: () -> Unit,
    isHighlighted: Boolean = false,
    buttons: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CharacterPicture(person.profile, 52.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = person.displayName(),
                fontWeight = if (isHighlighted) FontWeight.Bold else null,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    fontWeight = if (isHighlighted) FontWeight.SemiBold else null,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isHighlighted) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        buttons()
    }
}

/** Every conversation, the latest first. */
class MessagesScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = metroViewModel<SocialViewModel>()
        val circle by viewModel.circle.collectAsStateWithLifecycle()
        val email by viewModel.email.collectAsState()
        val seen by viewModel.seen.collectAsState()

        // Again after coming back from a conversation
        LifecycleStartEffect(email) {
            if (email.isNotEmpty() && circle != null) viewModel.loadCircle()
            onStopOrDispose {}
        }

        SocialPage(
            title = stringResource(MR.strings.social_messages),
            viewModel = viewModel,
            load = viewModel::loadCircle,
            isLoading = circle == null,
        ) { contentPadding ->
            MessagesContent(
                conversations = circle?.conversations ?: return@SocialPage,
                seen = seen,
                onOpen = { navigator.push(ChatScreen(it.id)) },
                onOpenFriends = { navigator.push(FriendsScreen()) },
                contentPadding = contentPadding,
            )
        }
    }
}

@Composable
internal fun MessagesContent(
    conversations: List<Conversation>,
    seen: Set<String>,
    onOpen: (Person) -> Unit,
    onOpenFriends: () -> Unit,
    contentPadding: PaddingValues,
) {
    if (conversations.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(contentPadding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(MaterialSymbols.Rounded.Chat, contentDescription = null, modifier = Modifier.size(48.dp))
            Text(stringResource(MR.strings.social_no_messages), textAlign = TextAlign.Center)
            Button(onClick = onOpenFriends) { Text(stringResource(MR.strings.label_friends)) }
        }
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) {
        items(conversations, key = { it.person.id }) {
            val isUnread = it.isUnread(seen)
            PersonRow(
                person = it.person,
                subtitle = if (it.isMine) stringResource(MR.strings.social_you, it.last) else it.last,
                onClick = { onOpen(it.person) },
                isHighlighted = isUnread,
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = timeAgo(it.updatedAt),
                        color = if (isUnread) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        style = MaterialTheme.typography.labelSmall,
                    )
                    if (isUnread) Badge(containerColor = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

private fun timeAgo(time: String): String {
    val then = Instant.parseOrNull(time)?.toEpochMilliseconds() ?: return ""
    val now = Clock.System.now().toEpochMilliseconds()
    return DateUtils.getRelativeTimeSpanString(
        then,
        now.coerceAtLeast(then),
        DateUtils.MINUTE_IN_MILLIS,
        DateUtils.FORMAT_ABBREV_RELATIVE,
    ).toString()
}

class ChatScreen(private val id: String) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = metroViewModel<SocialViewModel>()
        val state by viewModel.person.collectAsStateWithLifecycle()
        val messages by viewModel.messages.collectAsStateWithLifecycle()
        val me by viewModel.me.collectAsStateWithLifecycle()
        val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
        val person = state?.person ?: Person(id, Profile())
        val isFriend = state?.relation == Relation.FRIENDS

        val email by viewModel.email.collectAsState()
        // Only looks for new messages while they can be seen
        LifecycleStartEffect(id, email) {
            if (email.isNotEmpty()) viewModel.openChat(id)
            onStopOrDispose { viewModel.closeChat() }
        }

        SocialPage(
            title = person.displayName(),
            viewModel = viewModel,
            load = {
                viewModel.loadPerson(id)
                if (messages == null) viewModel.openChat(id)
            },
            isLoading = state == null || messages == null,
            onDone = { navigator.pop() },
            actions = { if (state != null) PersonActions(viewModel, person, isFriend) },
        ) { contentPadding ->
            val shown = messages.orEmpty()
            // Someone who isn't a friend can only be greeted once
            val canWrite = isFriend || shown.none { it.from == me }
            val player = rememberVoicePlayer()
            var opened by remember { mutableStateOf<ByteArray?>(null) }
            Column(modifier = Modifier.fillMaxSize().padding(contentPadding).imePadding()) {
                val listState = rememberLazyListState()
                LaunchedEffect(shown.size) { listState.animateScrollToItem(0) }
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    state = listState,
                    reverseLayout = true,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(shown.asReversed(), key = { it.id }) { message ->
                        val file by produceState<ByteArray?>(null, message.id) {
                            if (message.image) value = viewModel.file(id, message)
                        }
                        Bubble(
                            message = message,
                            isMine = message.from == me,
                            file = file,
                            isPlaying = player.playing == message.id,
                            progress = { if (player.current == message.id) player.progress else 0f },
                            onPlay = { player.toggle(message.id, it) },
                            onOpen = { opened = it },
                        )
                    }
                }
                if (canWrite) {
                    ChatInput(viewModel, id, isFriend, onRecord = player::stop)
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(MR.strings.social_befriend_to_chat),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        PersonButtons(state?.relation ?: Relation.NONE, isBusy, { viewModel.befriend(id) }, {})
                    }
                }
            }

            opened?.let {
                PictureViewer(
                    picture = it,
                    onKeep = {
                        opened = null
                        viewModel.keep(it)
                    },
                    onClose = { opened = null },
                )
            }
        }
    }
}

/** Everything a message can be made of. Those who aren't friends can only send text. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatInput(viewModel: SocialViewModel, id: String, isFriend: Boolean, onRecord: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val isSending by viewModel.isBusy.collectAsStateWithLifecycle()
    val kept by viewModel.kept.collectAsStateWithLifecycle()
    var isPreparing by remember { mutableStateOf(false) }
    val isBusy = isSending || isPreparing
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    var showsStickers by rememberSaveable { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }

    fun prepare(make: suspend () -> ChatFile?) {
        if (isPreparing) return
        isPreparing = true
        scope.launch {
            val file = make()
            isPreparing = false
            viewModel.sendFile(id, file)
        }
    }

    fun record() {
        onRecord()
        showsStickers = false
        isRecording = true
    }

    val pickPicture = rememberGallery { picked = it.toString() }
    val pickGif = rememberLauncherForActivityResult(PickVisualMedia()) { uri -> uri?.let { picked = it.toString() } }
    val askForMicrophone = rememberLauncherForActivityResult(RequestPermission()) { isAllowed ->
        if (isAllowed) record() else context.toast(MR.strings.social_voice_denied, Toast.LENGTH_LONG)
    }

    BackHandler(enabled = showsStickers) { showsStickers = false }
    LaunchedEffect(showsStickers) { if (showsStickers) viewModel.loadStickers() }
    // There's no room for both
    val isTyping = WindowInsets.isImeVisible
    LaunchedEffect(isTyping) { if (isTyping) showsStickers = false }

    if (isBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (isRecording) {
        VoiceRecording(
            isBusy = isBusy,
            onSend = {
                isRecording = false
                viewModel.sendFile(id, it, failed = MR.strings.social_voice_failed)
            },
            onCancel = { isRecording = false },
        )
    } else {
        MessageInput(
            isBusy = isBusy,
            tools = MessageTools(
                onPicture = pickPicture,
                onGif = { pickGif.launch(PickVisualMediaRequest(PickVisualMedia.SingleMimeType("image/gif"))) },
                onStickers = {
                    showsStickers = !showsStickers
                    if (showsStickers) keyboard?.hide()
                },
                onRecord = {
                    val permission = Manifest.permission.RECORD_AUDIO
                    if (context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
                        record()
                    } else {
                        askForMicrophone.launch(permission)
                    }
                },
                onImage = { uri -> prepare { chatImage(context, uri) } },
                showsStickers = showsStickers,
            ).takeIf { isFriend },
        ) { text, onSent -> viewModel.send(id, text, isFriend, onSent) }
    }
    if (showsStickers && isFriend) {
        StickerPanel(
            kept = kept,
            isBusy = isBusy,
            onSticker = { prepare { sticker(context, it) } },
            onKept = { viewModel.send(id, it) },
            onRemove = viewModel::remove,
        )
    }
    picked?.let { uri ->
        AlertDialog(
            onDismissRequest = { picked = null },
            text = {
                AsyncImage(
                    model = uri,
                    contentDescription = null,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        picked = null
                        prepare { chatImage(context, uri.toUri()) }
                    },
                ) { Text(stringResource(MR.strings.social_send)) }
            },
            dismissButton = {
                TextButton(onClick = { picked = null }) { Text(stringResource(MR.strings.action_cancel)) }
            },
        )
    }
}

/** @param file what comes along with the message, null while it's loading or when it can't be shown. */
@Composable
internal fun Bubble(
    message: Message,
    isMine: Boolean,
    file: ByteArray? = null,
    isPlaying: Boolean = false,
    progress: () -> Float = { 0f },
    onPlay: (ByteArray) -> Unit = {},
    onOpen: (ByteArray) -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        val attachment = message.attachment
        if (attachment == Attachment.Picture) {
            ChatPicture(file, onClick = { file?.let(onOpen) })
            return@Box
        }
        if (attachment == Attachment.Sticker) {
            AsyncImage(
                model = file,
                contentDescription = stringResource(MR.strings.social_sticker),
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(140.dp).clickable(enabled = file != null) { file?.let(onOpen) },
            )
            return@Box
        }
        Surface(
            shape = MaterialTheme.shapes.large,
            color = if (isMine) colors.primaryContainer else colors.surfaceVariant,
            contentColor = if (isMine) colors.onPrimaryContainer else colors.onSurfaceVariant,
        ) {
            if (attachment is Attachment.Voice) {
                VoiceMessage(attachment.seconds, isPlaying, progress, file?.let { { onPlay(it) } })
            } else {
                Text(
                    text = message.text,
                    modifier = Modifier.widthIn(max = 280.dp).padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
    }
}

/** @param picture null while it's loading, or when it can't be shown. */
@Composable
internal fun ChatPicture(picture: ByteArray?, onClick: () -> Unit) {
    val modifier = Modifier
        .widthIn(max = 240.dp)
        .clip(MaterialTheme.shapes.large)
        .clickable(enabled = picture != null, onClick = onClick)
    if (picture == null) {
        Box(modifier.size(160.dp).background(MaterialTheme.colorScheme.surfaceVariant), Alignment.Center) {
            Icon(
                imageVector = MaterialSymbols.Rounded.Photo,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        AsyncImage(
            model = picture,
            contentDescription = stringResource(MR.strings.social_picture),
            contentScale = ContentScale.FillWidth,
            modifier = modifier.fillMaxWidth().heightIn(min = 80.dp, max = 400.dp),
        )
    }
}

/**
 * What can be sent besides text.
 *
 * @property onImage gets what's chosen in the keyboard, which has GIFs and stickers of its own.
 */
internal class MessageTools(
    val onPicture: () -> Unit,
    val onGif: () -> Unit,
    val onStickers: () -> Unit,
    val onRecord: () -> Unit,
    val onImage: (Uri) -> Unit,
    val showsStickers: Boolean,
)

/** @param tools null where only text can be sent. */
@Composable
internal fun MessageInput(
    isBusy: Boolean,
    tools: MessageTools? = null,
    onSend: (text: String, onSent: () -> Unit) -> Unit,
) {
    val state = rememberTextFieldState()
    val currentOnImage by rememberUpdatedState(tools?.onImage)
    val receiver = remember {
        ReceiveContentListener { content ->
            val take = currentOnImage
            if (take == null || !content.hasMediaType(MediaType.Image)) return@ReceiveContentListener content
            content.consume { item ->
                val uri = item.uri
                if (uri != null) take(uri)
                uri != null
            }
        }
    }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                state = state,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp)
                    .then(if (tools != null) Modifier.contentReceiver(receiver) else Modifier),
                placeholder = {
                    Text(stringResource(if (tools != null) MR.strings.social_write else MR.strings.social_say_hi))
                },
                shape = MaterialTheme.shapes.extraLarge,
                inputTransformation = InputTransformation.maxLengthTrim(Social.MESSAGE_LENGTH),
                lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 4),
            )
            if (tools != null && state.text.isBlank()) {
                IconButton(onClick = tools.onRecord, enabled = !isBusy) {
                    Icon(MaterialSymbols.Rounded.Mic, stringResource(MR.strings.social_voice_record))
                }
            } else {
                IconButton(
                    onClick = { onSend(state.text.toString()) { state.clearText() } },
                    enabled = !isBusy && state.text.isNotBlank(),
                ) {
                    Icon(MaterialSymbols.AutoMirroredRounded.ArrowForward, stringResource(MR.strings.social_send))
                }
            }
        }
        if (tools != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = tools.onPicture, enabled = !isBusy) {
                    Icon(MaterialSymbols.Rounded.Photo, stringResource(MR.strings.social_send_picture))
                }
                IconButton(onClick = tools.onGif, enabled = !isBusy) {
                    Icon(MaterialSymbols.Rounded.GifBox, stringResource(MR.strings.social_send_gif))
                }
                IconButton(onClick = tools.onStickers) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Sticker,
                        contentDescription = stringResource(MR.strings.social_stickers),
                        tint = if (tools.showsStickers) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            LocalContentColor.current
                        },
                    )
                }
            }
        }
    }
}
