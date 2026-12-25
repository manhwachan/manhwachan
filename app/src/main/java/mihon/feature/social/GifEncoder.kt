package mihon.feature.social

import java.io.ByteArrayOutputStream

/** Writes frames of the same size, as packed RGB colors, to a GIF that repeats. */
internal class GifEncoder(private val width: Int, private val height: Int) {

    fun encode(frames: List<IntArray>, delayMillis: Int): ByteArray {
        val palette = Palette(frames)
        val out = ByteArrayOutputStream()
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        out.writeShort(width)
        out.writeShort(height)
        out.write(0xF7) // 256 colors for all of the frames
        out.write(0)
        out.write(0)
        repeat(COLORS) { index ->
            val color = palette.colors.getOrElse(index) { 0 }
            out.write(color shr 16 and 0xFF)
            out.write(color shr 8 and 0xFF)
            out.write(color and 0xFF)
        }
        out.write(byteArrayOf(0x21, 0xFF.toByte(), 11))
        out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        out.write(byteArrayOf(3, 1, 0, 0, 0))

        var shown: ByteArray? = null
        frames.forEach { frame ->
            val indices = ByteArray(frame.size) { palette.indexOf(frame[it]).toByte() }
            val before = shown
            // What didn't change is left see-through, which takes a lot less space
            val pixels = if (before == null) {
                indices
            } else {
                ByteArray(indices.size) { if (indices[it] == before[it]) TRANSPARENT.toByte() else indices[it] }
            }
            out.write(byteArrayOf(0x21, 0xF9.toByte(), 4, 0x05))
            out.writeShort(delayMillis / 10)
            out.write(TRANSPARENT)
            out.write(0)
            out.write(0x2C)
            out.writeShort(0)
            out.writeShort(0)
            out.writeShort(width)
            out.writeShort(height)
            out.write(0)
            out.writeCompressed(pixels)
            shown = indices
        }
        out.write(0x3B)
        return out.toByteArray()
    }

    private fun ByteArrayOutputStream.writeShort(value: Int) {
        write(value and 0xFF)
        write(value shr 8 and 0xFF)
    }

    private fun ByteArrayOutputStream.writeCompressed(pixels: ByteArray) {
        write(8)
        val block = ByteArray(255)
        var used = 0
        var bits = 0
        var bitCount = 0
        fun flush() {
            if (used == 0) return
            write(used)
            write(block, 0, used)
            used = 0
        }
        fun emit(code: Int, size: Int) {
            bits = bits or (code shl bitCount)
            bitCount += size
            while (bitCount >= 8) {
                block[used++] = bits.toByte()
                if (used == block.size) flush()
                bits = bits ushr 8
                bitCount -= 8
            }
        }

        // The code for each known sequence followed by each color, 0 if there's none
        val table = ShortArray(MAX_CODES * COLORS)
        var next = END + 1
        var size = 9
        emit(CLEAR, size)
        var current = pixels[0].toInt() and 0xFF
        for (i in 1 until pixels.size) {
            val color = pixels[i].toInt() and 0xFF
            val known = table[current * COLORS + color].toInt()
            if (known != 0) {
                current = known
                continue
            }
            emit(current, size)
            if (next < MAX_CODES) {
                table[current * COLORS + color] = next.toShort()
                if (next == 1 shl size) size++
                next++
            } else {
                emit(CLEAR, size)
                table.fill(0)
                next = END + 1
                size = 9
            }
            current = color
        }
        emit(current, size)
        emit(END, size)
        if (bitCount > 0) {
            block[used++] = bits.toByte()
        }
        flush()
        write(0)
    }

    /** The colors that stand for all of those in the frames, found by halving the most used range again and again. */
    private class Palette(frames: List<IntArray>) {
        val colors: List<Int>
        private val nearest = ShortArray(1 shl 15)

        init {
            val counts = IntArray(1 shl 15)
            frames.forEach { frame -> frame.forEach { counts[it.reduced()]++ } }
            val boxes = mutableListOf(counts.indices.filter { counts[it] > 0 })
            while (boxes.size < TRANSPARENT) {
                val box = boxes.filter { it.size > 1 }.maxByOrNull { box -> box.sumOf { counts[it].toLong() } } ?: break
                boxes.remove(box)
                val shift = listOf(10, 5, 0).maxBy { shift ->
                    box.maxOf { it shr shift and 31 } - box.minOf { it shr shift and 31 }
                }
                val sorted = box.sortedBy { it shr shift and 31 }
                val half = sorted.sumOf { counts[it].toLong() } / 2
                var sum = 0L
                val cut = sorted.indexOfFirst {
                    sum += counts[it]
                    sum >= half
                }.coerceIn(0, sorted.size - 2)
                boxes += sorted.subList(0, cut + 1)
                boxes += sorted.subList(cut + 1, sorted.size)
            }
            colors = boxes.mapIndexed { index, box ->
                box.forEach { nearest[it] = index.toShort() }
                val total = box.sumOf { counts[it].toLong() }
                fun average(shift: Int): Int {
                    val level = box.sumOf { (it shr shift and 31).toLong() * counts[it] } / total.toDouble()
                    return (level * 255 / 31).toInt()
                }
                (average(10) shl 16) or (average(5) shl 8) or average(0)
            }
        }

        fun indexOf(color: Int): Int = nearest[color.reduced()].toInt()

        private fun Int.reduced() = (this shr 19 and 31 shl 10) or (this shr 11 and 31 shl 5) or (this shr 3 and 31)
    }

    private companion object {
        const val COLORS = 256
        const val TRANSPARENT = 255
        const val CLEAR = 256
        const val END = 257
        const val MAX_CODES = 4096
    }
}
