package mihon.feature.vault

import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import mihon.domain.vault.HiddenManga
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class VaultLockTest {

    private var now = Instant.fromEpochSeconds(1_000)
    private val clock = object : Clock {
        override fun now() = now
    }
    private val store = InMemoryPreferenceStore()
    private val hidden = HiddenManga(store, mockk())
    private val lock = VaultLock(store, hidden, clock)

    @Test
    fun `only the right PIN opens it`() = runBlocking<Unit> {
        lock.hasPin shouldBe false
        lock.open("") shouldBe PinResult.Wrong
        lock.setPin("4821")
        hidden.pin.get() shouldNotContain "4821"
        lock.isOpen.value shouldBe false
        lock.open("1234") shouldBe PinResult.Wrong
        lock.isOpen.value shouldBe false
        lock.open("4821") shouldBe PinResult.Open
        lock.isOpen.value shouldBe true
        lock.close()
        lock.isOpen.value shouldBe false
    }

    @Test
    fun `guessing takes longer and longer`() = runBlocking<Unit> {
        lock.setPin("4821")
        repeat(4) { lock.open("0000") shouldBe PinResult.Wrong }
        lock.open("0000") shouldBe PinResult.Wait(30)
        // Not even the right one until then
        (lock.open("4821") is PinResult.Wait) shouldBe true
        now += 31.seconds
        lock.open("0000") shouldBe PinResult.Wait(60)
        now += 61.seconds
        lock.open("4821") shouldBe PinResult.Open
        lock.open("0000") shouldBe PinResult.Wrong
    }
}
