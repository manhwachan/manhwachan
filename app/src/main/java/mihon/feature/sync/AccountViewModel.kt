package mihon.feature.sync

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import mihon.feature.sync.cloud.CloudConfig
import mihon.feature.sync.cloud.CloudException
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.i18n.MR
import java.io.IOException

@Immutable
data class AccountStatus(
    val email: String = "",
    val isSyncing: Boolean = false,
    val lastSync: Long = 0,
    val error: StringResource? = null,
    val needsLibraryConfirmation: Boolean = false,
) {
    val isSignedIn = email.isNotEmpty()
}

@Immutable
data class AccountFormState(
    val isBusy: Boolean = false,
    val error: StringResource? = null,
)

sealed interface AccountEvent {
    data class Message(val text: StringResource) : AccountEvent
    data class ShareText(val text: String) : AccountEvent
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class AccountViewModel(
    private val context: Context,
    private val config: CloudConfig,
    private val accountManager: AccountManager,
    private val syncManager: SyncManager,
    private val downloadPreferences: DownloadPreferences,
    val preferences: SyncPreferences,
) : ViewModel() {

    val isConfigured = config.isConfigured
    val offersGoogle = config.googleClientId.isNotBlank()

    val status = combine(
        preferences.email.changes(),
        syncManager.isSyncing,
        preferences.lastSync.changes(),
        preferences.lastError.changes(),
        preferences.libraryOwner.changes(),
    ) { email, isSyncing, lastSync, error, _ ->
        AccountStatus(
            email = email,
            isSyncing = isSyncing,
            lastSync = lastSync,
            error = syncError(error),
            needsLibraryConfirmation = email.isNotEmpty() && accountManager.isLibraryFromOtherAccount,
        )
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AccountStatus(preferences.email.get()))

    private val _form = MutableStateFlow(AccountFormState())
    val form = _form.asStateFlow()

    private val _events = Channel<AccountEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun signIn(email: String, password: String) = submit {
        accountManager.signIn(email.trim(), password)
        startSyncing()
    }

    fun signUp(email: String, password: String) = submit {
        accountManager.signUp(email.trim(), password)
        startSyncing()
    }

    fun signInWithGoogle(activity: Activity) = submit {
        val token = chooseGoogleAccount(activity, config.googleClientId) ?: return@submit
        accountManager.signInWithGoogle(token)
        startSyncing()
    }

    fun resetPassword(email: String) = submit {
        try {
            accountManager.sendPasswordReset(email.trim())
        } catch (e: CloudException.Auth) {
            // Saying so would tell anyone which addresses have an account
            if (e.code != "EMAIL_NOT_FOUND") throw e
        }
        _events.send(AccountEvent.Message(MR.strings.account_reset_sent))
    }

    fun clearFormError() = _form.update { it.copy(error = null) }

    fun signOut() {
        viewModelScope.launch {
            SyncWorker.stop(context)
            accountManager.signOut()
            preferences.offerRedownload.set(0)
            _events.send(AccountEvent.Message(MR.strings.logout_success))
        }
    }

    fun syncNow() = SyncWorker.start(context, manual = true)

    /** Agrees to add this device's library, synced with some other account before, to the signed in one. */
    fun confirmLibrary() {
        preferences.libraryOwner.set(preferences.userId.get())
        startSyncing()
    }

    fun answerRedownload(download: Boolean) {
        preferences.offerRedownload.set(0)
        if (download) viewModelScope.launch { startRedownload() }
    }

    private suspend fun startRedownload() {
        syncManager.requestAllDownloads()
        RedownloadWorker.start(context, downloadPreferences.downloadOnlyOverWifi.get())
    }

    fun downloadEverything() {
        viewModelScope.launch {
            startRedownload()
            _events.send(AccountEvent.Message(MR.strings.account_redownload_started))
        }
    }

    fun shareDownloadList() {
        viewModelScope.launch {
            val text = syncManager.downloadListText()
            _events.send(
                if (text.isBlank()) {
                    AccountEvent.Message(MR.strings.account_download_list_empty)
                } else {
                    AccountEvent.ShareText(text)
                },
            )
        }
    }

    private fun startSyncing() {
        SyncWorker.setupPeriodic(context)
        SyncWorker.start(context, manual = true)
    }

    private fun submit(block: suspend () -> Unit) {
        if (_form.value.isBusy) return
        _form.value = AccountFormState(isBusy = true)
        viewModelScope.launch {
            val error = try {
                block()
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Account request failed" }
                formError(e)
            }
            _form.value = AccountFormState(error = error)
        }
    }

    private fun formError(e: Exception): StringResource = when (e) {
        is CloudException.Auth -> when (e.code) {
            "EMAIL_EXISTS" -> MR.strings.account_error_email_exists
            "INVALID_EMAIL", "MISSING_EMAIL" -> MR.strings.account_error_invalid_email
            "WEAK_PASSWORD" -> MR.strings.account_error_weak_password
            "EMAIL_NOT_FOUND", "INVALID_PASSWORD", "INVALID_LOGIN_CREDENTIALS" ->
                MR.strings.account_error_wrong_credentials
            "TOO_MANY_ATTEMPTS_TRY_LATER" -> MR.strings.account_error_too_many_attempts
            "USER_DISABLED" -> MR.strings.account_error_disabled
            "INVALID_IDP_RESPONSE", "OPERATION_NOT_ALLOWED" -> MR.strings.account_error_google
            else -> MR.strings.account_error_server
        }
        is GoogleSignInException -> e.text
        is CloudException -> MR.strings.account_error_server
        is IOException -> MR.strings.account_error_connection
        else -> MR.strings.account_error_server
    }

    private fun syncError(error: String): StringResource? = when (error) {
        "" -> null
        SyncWorker.ERROR_SIGNED_OUT -> MR.strings.account_error_session_ended
        SyncWorker.ERROR_CONNECTION -> MR.strings.account_error_connection
        else -> MR.strings.account_error_server
    }
}
