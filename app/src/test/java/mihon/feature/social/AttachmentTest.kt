package mihon.feature.social

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AttachmentTest {

    @Test
    fun `The text says what comes along`() {
        Message(text = PICTURE, image = true).attachment shouldBe Attachment.Picture
        Message(text = GIF, image = true).attachment shouldBe Attachment.Picture
        Message(text = STICKER, image = true).attachment shouldBe Attachment.Sticker
        Message(text = voiceText(65), image = true).attachment shouldBe Attachment.Voice(65)
    }

    @Test
    fun `Writing the same words is still only text`() {
        Message(text = STICKER).attachment shouldBe null
        Message(text = voiceText(5)).attachment shouldBe null
    }

    @Test
    fun `Lengths survive being text`() {
        listOf(1, 9, 59, 60, MAX_VOICE_SECONDS).forEach { voiceSeconds(voiceText(it)) shouldBe it }
        voiceText(65) shouldBe "Voice message 1:05"
        voiceSeconds("Voice message 1:5") shouldBe null
        voiceSeconds("Voice message") shouldBe null
    }

    @Test
    fun `Only sound is played`() {
        "0000ftypmp42".toByteArray().isVoice() shouldBe true
        "GIF89a000000".toByteArray().isVoice() shouldBe false
        ByteArray(2).isVoice() shouldBe false
        ("0000ftyp".toByteArray() + ByteArray(MAX_BYTES)).isVoice() shouldBe false
    }
}
