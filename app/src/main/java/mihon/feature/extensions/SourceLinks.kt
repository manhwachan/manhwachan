package mihon.feature.extensions

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.net.URLDecoder

/**
 * The addresses of the stores that a user's sources come from, as they are sent to another phone: plain text with one
 * on each line, so that they can also be pasted into other apps that use the same stores.
 */
object SourceLinks {
    private const val MAX_LINKS = 20
    private const val MAX_LENGTH = 2000

    /** Links that open an app like this one, with the address in them. */
    private val APP_LINK = Regex("""^(?:tachiyomi://add-repo|mihon://extension-store)/?\?(?:.*&)?url=([^&]+).*$""")
    private val OTHER_SCHEME = Regex("""^(?!https?:)[a-z][a-z0-9+.-]*:.*$""", RegexOption.IGNORE_CASE)

    fun toText(addresses: List<String>): String = addresses.distinct().joinToString("\n")

    /** What was pasted or scanned, without anything that can't be an address. */
    fun fromText(text: String): List<String> = text.split(Regex("""\s+"""))
        .map { word ->
            val inside = APP_LINK.find(word)?.groupValues?.get(1) ?: return@map word
            try {
                URLDecoder.decode(inside, "UTF-8")
            } catch (_: IllegalArgumentException) {
                ""
            }
        }
        .filter { '.' in it && it.length <= MAX_LENGTH && !OTHER_SCHEME.matches(it) }
        .distinct()
        .take(MAX_LINKS)

    /** Without a margin. Null if it's too much for one code. */
    fun toQrCode(text: String): BitMatrix? {
        if (text.isEmpty()) return null
        return try {
            QRCodeWriter().encode(
                text,
                BarcodeFormat.QR_CODE,
                0,
                0,
                mapOf(
                    EncodeHintType.MARGIN to 0,
                    EncodeHintType.CHARACTER_SET to "UTF-8",
                    EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                ),
            )
        } catch (_: WriterException) {
            null
        }
    }
}
