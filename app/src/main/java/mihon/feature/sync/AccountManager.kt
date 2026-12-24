package mihon.feature.sync

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import mihon.feature.sync.cloud.AuthApi
import mihon.feature.sync.cloud.AuthSession
import mihon.feature.sync.cloud.CloudException
import mihon.feature.sync.cloud.FirestoreApi
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@Inject
@SingleIn(AppScope::class)
class AccountManager(
    private val authApi: AuthApi,
    private val preferences: SyncPreferences,
) {
    private class Token(val userId: String, val value: String, val expiresAt: Instant)

    private val mutex = Mutex()
    private var token: Token? = null

    val isSignedIn: Boolean
        get() = preferences.refreshToken.get().isNotEmpty()

    /** Whether the library on this device was last synced with some other account than the signed in one. */
    val isLibraryFromOtherAccount: Boolean
        get() = preferences.libraryOwner.get().let { it.isNotEmpty() && it != preferences.userId.get() }

    suspend fun signIn(email: String, password: String) = start(authApi.signIn(email, password), email)

    suspend fun signUp(email: String, password: String) = start(authApi.signUp(email, password), email)

    suspend fun signInWithGoogle(googleIdToken: String) =
        start(authApi.signInWithGoogle(googleIdToken), email = "Google")

    suspend fun sendPasswordReset(email: String) = authApi.sendPasswordReset(email)

    private suspend fun start(session: AuthSession, email: String) = mutex.withLock {
        preferences.userId.set(session.userId)
        preferences.email.set(session.email ?: email)
        preferences.refreshToken.set(session.refreshToken)
        preferences.lastSync.set(0)
        preferences.lastError.set("")
        token = session.toToken()
    }

    suspend fun signOut() = mutex.withLock { clear() }

    private fun clear() {
        token = null
        preferences.refreshToken.delete()
        preferences.userId.delete()
        preferences.email.delete()
        preferences.lastSync.delete()
    }

    suspend fun session(forceRefresh: Boolean): FirestoreApi.Session = mutex.withLock {
        val refreshToken = preferences.refreshToken.get()
        if (refreshToken.isEmpty()) throw CloudException.SignedOut()

        val current = token?.takeIf { !forceRefresh && it.expiresAt > Clock.System.now() }
            ?: try {
                val session = authApi.refresh(refreshToken)
                preferences.refreshToken.set(session.refreshToken)
                session.toToken().also { token = it }
            } catch (e: CloudException.Auth) {
                if (e.code !in ENDED_SESSION) throw e
                // Password changed, or the account was disabled or deleted
                clear()
                throw CloudException.SignedOut()
            }
        FirestoreApi.Session(current.userId, current.value)
    }

    private fun AuthSession.toToken() =
        Token(userId, idToken, Clock.System.now() + expiresInSeconds.seconds - EXPIRY_MARGIN)

    private companion object {
        val EXPIRY_MARGIN = 60.seconds
        val ENDED_SESSION = setOf(
            "TOKEN_EXPIRED",
            "USER_DISABLED",
            "USER_NOT_FOUND",
            "INVALID_REFRESH_TOKEN",
            "MISSING_REFRESH_TOKEN",
        )
    }
}
