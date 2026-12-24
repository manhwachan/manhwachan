package mihon.feature.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.util.Screen
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowForward
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** Friends and those who ask to be one, what they are reading, and who wrote. */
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
                if (shown.contacts.isEmpty() && shown.conversations.isEmpty()) {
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
                if (shown.conversations.isNotEmpty()) {
                    header(MR.strings.social_messages)
                    items(shown.conversations, key = { "chat-${it.person.id}" }) {
                        val last = if (it.isMine) stringResource(MR.strings.social_you, it.last) else it.last
                        PersonRow(it.person, last, onClick = { navigator.push(ChatScreen(it.person.id)) })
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
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        buttons()
    }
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
                    items(shown.asReversed()) { Bubble(it, isMine = it.from == me) }
                }
                if (canWrite) {
                    MessageInput(isBusy) { text, onSent -> viewModel.send(id, text, isFriend, onSent) }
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
private fun Bubble(message: Message, isMine: Boolean) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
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

@Composable
internal fun MessageInput(isBusy: Boolean, onSend: (text: String, onSent: () -> Unit) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.take(Social.MESSAGE_LENGTH) },
            modifier = Modifier.weight(1f),
            placeholder = { Text(stringResource(MR.strings.social_say_hi)) },
            maxLines = 4,
        )
        IconButton(onClick = { onSend(text) { text = "" } }, enabled = !isBusy && text.isNotBlank()) {
            Icon(MaterialSymbols.AutoMirroredRounded.ArrowForward, stringResource(MR.strings.social_send))
        }
    }
}
