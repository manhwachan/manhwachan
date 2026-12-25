package mihon.feature.social

import io.kotest.matchers.comparables.shouldBeLessThan
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import javax.imageio.ImageIO
import kotlin.math.abs

class GifEncoderTest {

    @Test
    fun `other readers see the same frames`() {
        val width = 97
        val height = 61
        val frames = List(4) { frame ->
            IntArray(width * height) { i ->
                val x = i % width
                val y = i / width
                (0xFF shl 24) or ((x * 2) shl 16) or ((y * 4) shl 8) or (frame * 60)
            }
        }
        val file = GifEncoder(width, height).encode(frames, delayMillis = 100)
        file.decodeToString(0, 6) shouldBe "GIF89a"

        val reader = ImageIO.getImageReadersByFormatName("gif").next()
        reader.input = ImageIO.createImageInputStream(file.inputStream())
        reader.getNumImages(true) shouldBe frames.size
        // What a frame leaves see-through is as it was in the one before
        val shown = IntArray(width * height)
        frames.forEachIndexed { index, frame ->
            val image = reader.read(index)
            image.width shouldBe width
            image.height shouldBe height
            val errors = frame.indices.map { i ->
                val pixel = image.getRGB(i % width, i / width)
                if (pixel ushr 24 != 0) shown[i] = pixel
                val seen = shown[i]
                listOf(16, 8, 0).maxOf { abs((seen shr it and 255) - (frame[i] shr it and 255)) }
            }
            // It only has 255 colors for the thousands in these frames
            errors.average() shouldBeLessThan 16.0
            errors.max() shouldBeLessThan 64
        }
    }

    @Test
    fun `few colors are kept as they are, however large the picture`() {
        val frame = IntArray(400 * 300) { if (it / 7 % 2 == 0) 0xFFFFFF else 0xFF0000 }
        val image = ImageIO.read(GifEncoder(400, 300).encode(listOf(frame), 100).inputStream())
        frame.indices.all { image.getRGB(it % 400, it / 400) and 0xFFFFFF == frame[it] } shouldBe true
    }
}
