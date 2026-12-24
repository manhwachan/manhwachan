package mihon.feature.sync

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import dev.icerock.moko.resources.StringResource
import logcat.LogPriority
import logcat.asLog
import logcat.logcat
import tachiyomi.i18n.MR

class GoogleSignInException(val text: StringResource, cause: Exception) : Exception(cause)

/** Lets someone choose one of the device's Google accounts. Returns its ID token, or null if they changed their mind. */
suspend fun chooseGoogleAccount(activity: Activity, clientId: String): String? {
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(GetSignInWithGoogleOption.Builder(clientId).build())
        .build()
    return try {
        val credential = CredentialManager.create(activity).getCredential(activity, request).credential
        GoogleIdTokenCredential.createFrom(credential.data).idToken
    } catch (e: GetCredentialCancellationException) {
        logcat("GoogleSignIn", LogPriority.WARN) { "Cancelled: ${e.asLog()}" }
        // Google says this too when it refuses, such as for a build that isn't registered with the project
        if (e.message.orEmpty().startsWith("[16]")) throw GoogleSignInException(MR.strings.account_error_google, e)
        null
    } catch (e: NoCredentialException) {
        throw GoogleSignInException(MR.strings.account_error_no_google, e)
    } catch (e: GetCredentialException) {
        throw GoogleSignInException(MR.strings.account_error_google, e)
    } catch (e: GoogleIdTokenParsingException) {
        throw GoogleSignInException(MR.strings.account_error_google, e)
    }
}
