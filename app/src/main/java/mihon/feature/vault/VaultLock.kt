package mihon.feature.vault

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mihon.domain.vault.HiddenManga
import okio.ByteString.Companion.decodeBase64
import okio.ByteString.Companion.toByteString
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.time.Clock

sealed interface PinResult {
    data object Open : PinResult
    data object Wrong : PinResult

    /** Too many wrong ones, so none is taken for a while. */
    data class Wait(val seconds: Long) : PinResult
}

/** The PIN of private mode. It only exists on this device, and only as a hash. */
@Inject
@SingleIn(AppScope::class)
class VaultLock(
    preferenceStore: PreferenceStore,
    private val hiddenManga: HiddenManga,
    private val clock: Clock = Clock.System,
) {
    private val pin = hiddenManga.pin
    private val wrongPins = preferenceStore.getInt(Preference.appStateKey("vault_wrong_pins"), 0)
    private val waitUntil = preferenceStore.getLong(Preference.appStateKey("vault_wait_until"), 0)

    val isOpen get() = hiddenManga.isPrivateMode

    val hasPin: Boolean get() = pin.isSet()

    suspend fun setPin(new: String) {
        val salt = ByteArray(16).also(SecureRandom()::nextBytes)
        pin.set("${salt.toByteString().base64()}:${hash(new, salt).toByteString().base64()}")
        wrongPins.delete()
        waitUntil.delete()
    }

    suspend fun open(entered: String): PinResult {
        if (!hasPin) return PinResult.Wrong
        val now = clock.now().toEpochMilliseconds()
        val wait = waitUntil.get() - now
        if (wait > 0) return PinResult.Wait(wait / 1000 + 1)

        val salt = pin.get().substringBefore(':').decodeBase64()?.toByteArray() ?: return PinResult.Wrong
        val expected = pin.get().substringAfter(':').decodeBase64()?.toByteArray()
        if (MessageDigest.isEqual(expected, hash(entered, salt))) {
            wrongPins.delete()
            waitUntil.delete()
            hiddenManga.setPrivateMode(true)
            return PinResult.Open
        }

        val wrong = wrongPins.get() + 1
        wrongPins.set(wrong)
        if (wrong < FREE_TRIES) return PinResult.Wrong
        val seconds = FIRST_WAIT_SECONDS shl (wrong - FREE_TRIES).coerceAtMost(MAX_DOUBLINGS)
        waitUntil.set(now + seconds * 1000)
        return PinResult.Wait(seconds)
    }

    fun close() {
        hiddenManga.setPrivateMode(false)
    }

    private suspend fun hash(pin: String, salt: ByteArray): ByteArray = withContext(Dispatchers.Default) {
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
            .generateSecret(PBEKeySpec(pin.toCharArray(), salt, 60_000, 256))
            .encoded
    }

    companion object {
        const val PIN_LENGTH = 4
        private const val FREE_TRIES = 5
        private const val FIRST_WAIT_SECONDS = 30L
        private const val MAX_DOUBLINGS = 7
    }
}
