package mihon.feature.sync

import android.content.Intent
import android.text.format.DateUtils
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.flow.collectLatest
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.CloudOff
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.Person
import mihon.icons.materialsymbols.rounded.Share
import mihon.icons.materialsymbols.rounded.Sync
import mihon.icons.materialsymbols.roundedfilled.Visibility
import mihon.icons.materialsymbols.roundedfilled.VisibilityOff
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource

private const val MIN_PASSWORD_LENGTH = 6

class AccountScreen : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val activity = LocalActivity.current
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = metroViewModel<AccountViewModel>()
        val status by viewModel.status.collectAsStateWithLifecycle()
        val form by viewModel.form.collectAsStateWithLifecycle()

        LaunchedEffect(Unit) {
            viewModel.events.collectLatest { event ->
                when (event) {
                    is AccountEvent.Message -> context.toast(event.text)
                    is AccountEvent.ShareText -> {
                        val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, event.text)
                        context.startActivity(Intent.createChooser(intent, null))
                    }
                }
            }
        }

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(MR.strings.label_account),
                    navigateUp = navigator::pop,
                    scrollBehavior = it,
                )
            },
        ) { contentPadding ->
            when {
                status.isSignedIn -> SignedInContent(status, viewModel, contentPadding)
                !viewModel.isConfigured -> NotConfiguredContent(contentPadding)
                else -> SignInContent(
                    form = form,
                    sessionEnded = status.error == MR.strings.account_error_session_ended,
                    onSignIn = viewModel::signIn,
                    onSignUp = viewModel::signUp,
                    onGoogle = activity?.takeIf { viewModel.offersGoogle }?.let { { viewModel.signInWithGoogle(it) } },
                    onResetPassword = viewModel::resetPassword,
                    onModeChange = viewModel::clearFormError,
                    contentPadding = contentPadding,
                )
            }
        }
    }
}

@Composable
private fun NotConfiguredContent(contentPadding: PaddingValues) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Icon(
            imageVector = MaterialSymbols.Rounded.CloudOff,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(MR.strings.account_not_configured),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SignInContent(
    form: AccountFormState,
    sessionEnded: Boolean,
    onSignIn: (String, String) -> Unit,
    onSignUp: (String, String) -> Unit,
    onGoogle: (() -> Unit)?,
    onResetPassword: (String) -> Unit,
    onModeChange: () -> Unit,
    contentPadding: PaddingValues,
) {
    var isCreating by rememberSaveable { mutableStateOf(false) }
    var hidePassword by remember { mutableStateOf(true) }
    val email = rememberTextFieldState()
    // Not saveable, so the password is never written to the saved instance state
    val password = remember { androidx.compose.foundation.text.input.TextFieldState() }

    val canSubmit = !form.isBusy && email.text.isNotBlank() &&
        password.text.length >= if (isCreating) MIN_PASSWORD_LENGTH else 1

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .imePadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 480.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(
                    if (isCreating) MR.strings.account_create_title else MR.strings.account_sign_in_title,
                ),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = stringResource(MR.strings.account_benefits),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            val message = form.error ?: MR.strings.account_error_session_ended.takeIf { sessionEnded }
            if (message != null) {
                Text(
                    text = stringResource(message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (onGoogle != null) {
                OutlinedButton(onClick = onGoogle, enabled = !form.isBusy, modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(R.drawable.ic_google),
                        contentDescription = null,
                        modifier = Modifier.padding(end = 12.dp).size(18.dp),
                    )
                    Text(stringResource(MR.strings.account_google))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f))
                    Text(
                        text = stringResource(MR.strings.account_or),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f))
                }
            }
            OutlinedTextField(
                state = email,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentType = ContentType.EmailAddress + ContentType.Username },
                label = { Text(stringResource(MR.strings.email)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                lineLimits = TextFieldLineLimits.SingleLine,
                isError = form.error != null,
            )
            OutlinedSecureTextField(
                state = password,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        contentType = if (isCreating) ContentType.NewPassword else ContentType.Password
                    },
                label = { Text(stringResource(MR.strings.password)) },
                supportingText = if (isCreating) {
                    { Text(stringResource(MR.strings.account_password_hint)) }
                } else {
                    null
                },
                trailingIcon = {
                    IconButton(onClick = { hidePassword = !hidePassword }) {
                        Icon(
                            imageVector = if (hidePassword) {
                                MaterialSymbols.RoundedFilled.Visibility
                            } else {
                                MaterialSymbols.RoundedFilled.VisibilityOff
                            },
                            contentDescription = stringResource(MR.strings.account_toggle_password),
                        )
                    }
                },
                textObfuscationMode = if (hidePassword) TextObfuscationMode.Hidden else TextObfuscationMode.Visible,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                onKeyboardAction = {
                    if (canSubmit) {
                        (if (isCreating) onSignUp else onSignIn)(email.text.toString(), password.text.toString())
                    }
                },
                isError = form.error != null,
            )
            Button(
                onClick = {
                    (if (isCreating) onSignUp else onSignIn)(email.text.toString(), password.text.toString())
                },
                enabled = canSubmit,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    stringResource(
                        when {
                            form.isBusy -> MR.strings.account_please_wait
                            isCreating -> MR.strings.account_create
                            else -> MR.strings.account_sign_in
                        },
                    ),
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(
                    onClick = {
                        isCreating = !isCreating
                        onModeChange()
                    },
                    enabled = !form.isBusy,
                ) {
                    Text(
                        stringResource(
                            if (isCreating) MR.strings.account_have_account else MR.strings.account_create,
                        ),
                    )
                }
                if (!isCreating) {
                    TextButton(
                        onClick = { onResetPassword(email.text.toString()) },
                        enabled = !form.isBusy && email.text.isNotBlank(),
                    ) {
                        Text(stringResource(MR.strings.account_forgot_password))
                    }
                }
            }
        }
    }
}

@Composable
private fun SignedInContent(status: AccountStatus, viewModel: AccountViewModel, contentPadding: PaddingValues) {
    val autoSync by viewModel.preferences.autoSync.changes().collectAsState(viewModel.preferences.autoSync.get())
    val redownload by viewModel.preferences.redownload.changes()
        .collectAsState(viewModel.preferences.redownload.get())
    var showSignOut by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
    ) {
        TextPreferenceWidget(
            title = status.email,
            subtitle = syncStatusText(status),
            icon = MaterialSymbols.Rounded.Person,
        )
        TextPreferenceWidget(
            title = stringResource(MR.strings.account_sync_now),
            subtitle = stringResource(MR.strings.account_sync_now_summary),
            icon = MaterialSymbols.Rounded.Sync,
            onPreferenceClick = { if (!status.isSyncing) viewModel.syncNow() },
        )
        SwitchPreferenceWidget(
            title = stringResource(MR.strings.account_auto_sync),
            subtitle = stringResource(MR.strings.account_auto_sync_summary),
            checked = autoSync,
            onCheckedChanged = viewModel.preferences.autoSync::set,
        )
        SwitchPreferenceWidget(
            title = stringResource(MR.strings.account_redownload),
            subtitle = stringResource(MR.strings.account_redownload_summary),
            checked = redownload,
            onCheckedChanged = viewModel.preferences.redownload::set,
        )
        TextPreferenceWidget(
            title = stringResource(MR.strings.account_download_everything),
            subtitle = stringResource(MR.strings.account_download_everything_summary),
            icon = MaterialSymbols.Rounded.Download,
            onPreferenceClick = viewModel::downloadEverything,
        )
        TextPreferenceWidget(
            title = stringResource(MR.strings.account_share_download_list),
            subtitle = stringResource(MR.strings.account_share_download_list_summary),
            icon = MaterialSymbols.Rounded.Share,
            onPreferenceClick = viewModel::shareDownloadList,
        )
        TextButton(
            onClick = { showSignOut = true },
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 16.dp),
        ) {
            Text(stringResource(MR.strings.account_sign_out), color = MaterialTheme.colorScheme.error)
        }
    }

    if (status.needsLibraryConfirmation) {
        ConfirmDialog(
            title = stringResource(MR.strings.account_other_library_title),
            text = stringResource(MR.strings.account_other_library_text, status.email),
            confirm = stringResource(MR.strings.account_other_library_confirm),
            dismiss = stringResource(MR.strings.account_sign_out),
            onConfirm = viewModel::confirmLibrary,
            onDismiss = viewModel::signOut,
        )
    } else if (showSignOut) {
        ConfirmDialog(
            title = stringResource(MR.strings.account_sign_out_title),
            text = stringResource(MR.strings.account_sign_out_text),
            confirm = stringResource(MR.strings.account_sign_out),
            dismiss = stringResource(MR.strings.action_cancel),
            onConfirm = {
                showSignOut = false
                viewModel.signOut()
            },
            onDismiss = { showSignOut = false },
        )
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    text: String,
    confirm: String,
    dismiss: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismiss) } },
    )
}

@Composable
fun syncStatusText(status: AccountStatus): String = when {
    status.isSyncing -> stringResource(MR.strings.syncing_library)
    status.error != null -> stringResource(status.error)
    status.lastSync == 0L -> stringResource(MR.strings.account_waiting_for_sync)
    else -> stringResource(
        MR.strings.account_last_synced,
        DateUtils.getRelativeTimeSpanString(status.lastSync).toString(),
    )
}
