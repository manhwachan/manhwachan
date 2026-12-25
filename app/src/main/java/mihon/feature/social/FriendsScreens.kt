package mihon.feature.social

import android.net.Uri
import android.text.format.DateUtils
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import kotlinx.coroutines.launch
import mihon.feature.sharing.ShareLibraryScreen
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowForward
import mihon.icons.materialsymbols.rounded.Chat
import mihon.icons.materialsymbols.rounded.Photo
import mihon.icons.materialsymbols.rounded.Share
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
                    items(shown.asReversed()) { message ->
                        Bubble(message, isMine = message.from == me) {
                            val picture by produceState<ByteArray?>(null, message.id) {
                                value = viewModel.image(id, message.id)
                            }
                            ChatPicture(picture)
                        }
                    }
                }
                if (canWrite) {
                    val context = LocalContext.current
                    val scope = rememberCoroutineScope()
                    var isPreparing by remember { mutableStateOf(false) }
                    fun sendImage(uri: Uri) {
                        if (isPreparing) return
                        isPreparing = true
                        scope.launch {
                            val image = chatImage(context, uri)
                            isPreparing = false
                            viewModel.sendImage(id, image)
                        }
                    }
                    var picked by rememberSaveable { mutableStateOf<String?>(null) }
                    val pick = rememberGallery { picked = it.toString() }
                    if (isBusy || isPreparing) LinearProgressIndicator(Modifier.fillMaxWidth())
                    MessageInput(
                        isBusy = isBusy || isPreparing,
                        onPick = pick.takeIf { isFriend },
                        onImage = ::sendImage.takeIf { isFriend },
                    ) { text, onSent -> viewModel.send(id, text, isFriend, onSent) }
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
                                        sendImage(uri.toUri())
                                    },
                                ) { Text(stringResource(MR.strings.social_send)) }
                            },
                            dismissButton = {
                                TextButton(onClick = { picked = null }) {
                                    Text(stringResource(MR.strings.action_cancel))
                                }
                            },
                        )
                    }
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
        }
    }
}

@Composable
internal fun Bubble(message: Message, isMine: Boolean, picture: @Composable () -> Unit = {}) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        if (message.image) {
            picture()
            return@Box
        }
        Text(
            text = message.text,
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clip(MaterialTheme.shapes.large)
                .background(
                    if (isMine) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            color = if (isMine) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

/** @param picture null while it's loading, or when it can't be shown. */
@Composable
internal fun ChatPicture(picture: ByteArray?) {
    val modifier = Modifier.widthIn(max = 240.dp).clip(MaterialTheme.shapes.large)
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
 * @param onPick opens the gallery, null where images can't be sent.
 * @param onImage gets what's chosen in the keyboard, which has GIFs and stickers of its own.
 */
@Composable
internal fun MessageInput(
    isBusy: Boolean,
    onPick: (() -> Unit)? = null,
    onImage: ((Uri) -> Unit)? = null,
    onSend: (text: String, onSent: () -> Unit) -> Unit,
) {
    val state = rememberTextFieldState()
    val currentOnImage by rememberUpdatedState(onImage)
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
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onPick != null) {
            IconButton(onClick = onPick, enabled = !isBusy) {
                Icon(MaterialSymbols.Rounded.Photo, stringResource(MR.strings.social_send_picture))
            }
        }
        OutlinedTextField(
            state = state,
            modifier = Modifier
                .weight(1f)
                .then(if (onImage != null) Modifier.contentReceiver(receiver) else Modifier),
            placeholder = {
                Text(stringResource(if (onImage != null) MR.strings.social_write else MR.strings.social_say_hi))
            },
            inputTransformation = InputTransformation.maxLengthTrim(Social.MESSAGE_LENGTH),
            lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 4),
        )
        IconButton(
            onClick = { onSend(state.text.toString()) { state.clearText() } },
            enabled = !isBusy && state.text.isNotBlank(),
        ) {
            Icon(MaterialSymbols.AutoMirroredRounded.ArrowForward, stringResource(MR.strings.social_send))
        }
    }
}
