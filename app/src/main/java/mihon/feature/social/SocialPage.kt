package mihon.feature.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.collections.immutable.persistentListOf
import mihon.feature.sync.AccountScreen
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.collectAsState

/** A page that takes an account. Until there is one it says so, and [load] waits. */
@Composable
internal fun SocialPage(
    title: String,
    viewModel: SocialViewModel,
    load: () -> Unit,
    isLoading: Boolean,
    onDone: () -> Unit = {},
    isOverPicture: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val context = LocalContext.current
    val navigator = LocalNavigator.currentOrThrow
    val email by viewModel.email.collectAsState()
    val hasFailed by viewModel.hasFailed.collectAsStateWithLifecycle()

    LaunchedEffect(email) { if (email.isNotEmpty()) load() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SocialEvent.Show -> context.toast(event.text)
                SocialEvent.Done -> onDone()
            }
        }
    }

    Scaffold(
        topBar = {
            AppBar(
                title = title.takeUnless { isOverPicture },
                backgroundColor = Color.Transparent.takeIf { isOverPicture },
                navigateUp = navigator::pop,
                actions = actions,
                scrollBehavior = it,
            )
        },
    ) { contentPadding ->
        when {
            email.isEmpty() -> Notice(
                text = stringResource(MR.strings.social_sign_in),
                button = stringResource(MR.strings.account_sign_in),
                onClick = { navigator.push(AccountScreen()) },
                contentPadding = contentPadding,
            )
            !isLoading -> content(contentPadding)
            hasFailed -> Notice(
                text = stringResource(MR.strings.together_error_connection),
                button = stringResource(MR.strings.action_retry),
                onClick = load,
                contentPadding = contentPadding,
            )
            else -> LoadingScreen(Modifier.padding(contentPadding))
        }
    }
}

/** Says something on an otherwise empty page, with a character to keep it company. */
@Composable
internal fun Notice(
    text: String,
    contentPadding: PaddingValues,
    title: String? = null,
    button: String? = null,
    onClick: () -> Unit = {},
    character: Character = Character.CAT,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(contentPadding).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        CharacterPicture(Profile(avatar = character.id, color = character.ordinal % CharacterColors.size), 128.dp)
        if (title != null) {
            Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (button != null) Button(onClick = onClick) { Text(button) }
    }
}

@Composable
internal fun PersonMenu(
    onReport: () -> Unit,
    onBlock: () -> Unit,
    onUnfriend: (() -> Unit)? = null,
) {
    AppBarActions(
        actions = listOfNotNull(
            onUnfriend?.let { AppBar.OverflowAction(stringResource(MR.strings.social_unfriend), it) },
            AppBar.OverflowAction(stringResource(MR.strings.social_block), onBlock),
            AppBar.OverflowAction(stringResource(MR.strings.social_report), onReport),
        ).let { persistentListOf(*it.toTypedArray()) },
    )
}

@Composable
internal fun BlockDialog(name: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(MR.strings.social_block_title, name)) },
        text = { Text(stringResource(MR.strings.social_block_text)) },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    onConfirm()
                },
            ) { Text(stringResource(MR.strings.social_block)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(MR.strings.action_cancel)) } },
    )
}

private val ReportReason.label: StringResource
    get() = when (this) {
        ReportReason.SPAM -> MR.strings.social_report_spam
        ReportReason.RUDE -> MR.strings.social_report_rude
        ReportReason.INAPPROPRIATE -> MR.strings.social_report_inappropriate
        ReportReason.OTHER -> MR.strings.social_report_other
    }

@Composable
internal fun ReportDialog(
    name: String,
    onDismiss: () -> Unit,
    onConfirm: (reason: ReportReason, text: String, alsoBlock: Boolean) -> Unit,
) {
    var reason by rememberSaveable { mutableStateOf(ReportReason.SPAM) }
    var text by rememberSaveable { mutableStateOf("") }
    var alsoBlock by rememberSaveable { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(MR.strings.social_report_title, name)) },
        text = {
            Column {
                ReportReason.entries.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(reason == option, role = Role.RadioButton) { reason = option }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = reason == option, onClick = null)
                        Text(stringResource(option.label))
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(500) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    label = { Text(stringResource(MR.strings.social_report_details)) },
                    maxLines = 3,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(alsoBlock, role = Role.Checkbox) { alsoBlock = !alsoBlock }
                        .padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = alsoBlock, onCheckedChange = null)
                    Text(stringResource(MR.strings.social_report_block))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    onConfirm(reason, text, alsoBlock)
                },
            ) { Text(stringResource(MR.strings.social_report)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(MR.strings.action_cancel)) } },
    )
}

/** The menu for [person], with the dialogs it opens. */
@Composable
internal fun PersonActions(viewModel: SocialViewModel, person: Person, isFriend: Boolean) {
    var isBlocking by rememberSaveable { mutableStateOf(false) }
    var isReporting by rememberSaveable { mutableStateOf(false) }
    PersonMenu(
        onReport = { isReporting = true },
        onBlock = { isBlocking = true },
        onUnfriend = { viewModel.unfriend(person.id) }.takeIf { isFriend },
    )
    val name = person.displayName()
    if (isBlocking) {
        BlockDialog(name, onDismiss = { isBlocking = false }, onConfirm = { viewModel.block(person) })
    }
    if (isReporting) {
        ReportDialog(name, onDismiss = { isReporting = false }) { reason, text, alsoBlock ->
            viewModel.report(person, reason, text, alsoBlock)
        }
    }
}

@Composable
internal fun Person.displayName(): String = profile.name.ifEmpty { stringResource(MR.strings.social_someone) }
