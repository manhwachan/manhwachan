package mihon.feature.extensions

import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SourceLinksTest {

    private val links = listOf("https://a.example/repo/index.min.json", "https://b.example/index.pb")

    @Test
    fun `what is sent arrives on the other phone`() {
        SourceLinks.fromText(SourceLinks.toText(links)) shouldBe links
        // Fields of one line turn the lines into spaces
        SourceLinks.fromText(links.joinToString(" ", prefix = " ", postfix = "\n")) shouldBe links
    }

    @Test
    fun `links that open an app are read too`() {
        SourceLinks.fromText("mihon://extension-store?url=https%3A%2F%2Fa.example%2Frepo%2Findex.min.json") shouldBe
            links.take(1)
        SourceLinks.fromText("tachiyomi://add-repo?url=https://a.example/repo/index.min.json") shouldBe links.take(1)
        SourceLinks.fromText("mihon://extension-store?url=%zz.") shouldBe emptyList()
    }

    @Test
    fun `other text is left out`() {
        SourceLinks.fromText("here you go: a.example/repo javascript:alert(1.0) WIFI:S:x.y;; file:///a.b") shouldBe
            listOf("a.example/repo")
        SourceLinks.fromText("") shouldBe emptyList()
        SourceLinks.fromText((1..50).joinToString(" ") { "$it.example" }).size shouldBe 20
    }

    @Test
    fun `the code can be scanned`() {
        val text = SourceLinks.toText(links)
        val code = SourceLinks.toQrCode(text).shouldNotBeNull()
        val cell = 6
        val margin = 4 * cell
        val size = code.width * cell + 2 * margin
        val pixels = IntArray(size * size) {
            val x = (it % size - margin).floorDiv(cell)
            val y = (it / size - margin).floorDiv(cell)
            val isDark = x in 0 until code.width && y in 0 until code.height && code[x, y]
            if (isDark) 0x000000 else 0xFFFFFF
        }
        val image = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(size, size, pixels)))
        SourceLinks.fromText(QRCodeReader().decode(image).text) shouldBe links
    }

    @Test
    fun `too much for a code leaves only the link`() {
        SourceLinks.toQrCode("a".repeat(5000)).shouldBeNull()
        SourceLinks.toQrCode("").shouldBeNull()
    }
}
