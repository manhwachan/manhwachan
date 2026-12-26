package mihon.feature.recap

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.manga.components.MangaCover
import java.text.Normalizer
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import tachiyomi.domain.manga.model.MangaCover as Cover

/**
 * A letter or digit cut out of a newspaper.
 *
 * @property height how tall it is next to the others.
 * @property aspect how wide it is for its height.
 * @property turn how askew it lies, in degrees.
 * @property drop how far below the line it lies, for the size of the text.
 */
internal class Cut(
    @param:DrawableRes val image: Int,
    val height: Float,
    val aspect: Float,
    val turn: Float,
    val drop: Float,
) {
    val width = height * aspect
}

/** Drawn as two dots, for times. */
private val COLON = Cut(0, 1f, 0.28f, 0f, 0f)

private const val OVERLAP = 0.03f
private const val SPACE = 0.3f

/** The words of [text] in cut-outs, or null when it has letters there are none of. */
private fun cutWords(text: String): List<List<Cut>>? {
    // Accents are left off, as in many a headline
    val plain = Normalizer.normalize(text.uppercase(Locale.ROOT), Normalizer.Form.NFD)
    if (plain.any { it.isLetterOrDigit() && it !in CUTS }) return null
    val uses = mutableMapOf<Char, Int>()
    return plain
        .map { if (it.isWhitespace() || it == '-') ' ' else it }
        .joinToString("")
        .split(' ')
        .map { word ->
            word.mapNotNull { char ->
                if (char == ':') return@mapNotNull COLON
                CUTS[char]?.let { cuts ->
                    val use = uses.getOrDefault(char, 0)
                    uses[char] = use + 1
                    cuts[use % cuts.size]
                }
            }
        }
        .filter { it.isNotEmpty() }
        .ifEmpty { null }
}

/** Widths here are for a text size of 1. */
private fun List<Cut>.width() = sumOf { it.width.toDouble() }.toFloat() - OVERLAP * (size - 1)

private fun List<List<Cut>>.lineWidth() = sumOf { it.width().toDouble() }.toFloat() + SPACE * (size - 1)

private fun lines(words: List<List<Cut>>, width: Float): List<List<List<Cut>>> {
    val lines = mutableListOf(mutableListOf<List<Cut>>())
    words.forEach { word ->
        if (lines.last().isNotEmpty() && (lines.last() + listOf(word)).lineWidth() > width) lines.add(mutableListOf())
        lines.last() += word
    }
    return lines
}

/** [text] in letters cut out of newspapers, as large as fits on [maxLines] lines, or in type for other scripts. */
@Composable
internal fun CutText(text: String, size: Dp, ink: Color, modifier: Modifier = Modifier, maxLines: Int = 1) {
    val words = remember(text) { cutWords(text) }
    if (words == null) {
        Display(text, (size.value * 0.8f).roundToInt(), ink, modifier, maxLines, TextAlign.Center)
        return
    }
    val resources = LocalResources.current
    val images = remember(words) {
        words.flatten().map { it.image }.filter { it != 0 }.distinct()
            .associateWith { ImageBitmap.imageResource(resources, it) }
    }
    val entrance by rememberEntrance(millis = 700)
    BoxWithConstraints(modifier = modifier.clearAndSetSemantics { contentDescription = text }) {
        val (fitted, lines) = remember(words, maxWidth, maxHeight, size, maxLines) {
            generateSequence(size) { it * 0.96f }
                .map { it to lines(words, maxWidth / it) }
                .first { (size, lines) ->
                    val fits = lines.size <= maxLines &&
                        size * lines.size <= maxHeight &&
                        lines.all { size * it.lineWidth() <= maxWidth }
                    fits || size < 12.dp
                }
        }
        val count = words.sumOf { it.size }
        val width = if (constraints.hasBoundedWidth) maxWidth else fitted * lines.maxOf { it.lineWidth() }
        Canvas(Modifier.width(width).height(fitted * lines.size)) {
            val unit = fitted.toPx()
            var index = 0
            lines.forEachIndexed { row, line ->
                var left = (this.size.width - line.lineWidth() * unit) / 2
                line.forEach { word ->
                    word.forEach { cut ->
                        val center = Offset(left + cut.width * unit / 2, (row + 0.5f + cut.drop) * unit)
                        // One after the other is stuck on
                        val shown = (entrance * 1.6f - 0.6f * index++ / count).coerceIn(0f, 1f)
                        cut(cut, images[cut.image], center, unit, shown, ink)
                        left += (cut.width - OVERLAP) * unit
                    }
                    left += (SPACE + OVERLAP) * unit
                }
            }
        }
    }
}

private fun DrawScope.cut(cut: Cut, image: ImageBitmap?, center: Offset, unit: Float, shown: Float, ink: Color) {
    if (shown == 0f) return
    if (image == null) {
        listOf(-0.16f, 0.16f).forEach { drawCircle(ink, unit * 0.075f * shown, center + Offset(0f, it * unit)) }
        return
    }
    val size = Size(cut.width * unit, cut.height * unit)
    val corner = center - Offset(size.width / 2, size.height / 2)
    val shadow = Offset(unit * 0.02f, unit * 0.045f)
    scale(1f + 0.6f * (1f - shown), center) {
        rotate(cut.turn + 14f * (1f - shown), center) {
            fun paper(at: Offset, alpha: Float, filter: ColorFilter?) = drawImage(
                image = image,
                dstOffset = IntOffset(at.x.roundToInt(), at.y.roundToInt()),
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                alpha = alpha * shown,
                colorFilter = filter,
                filterQuality = FilterQuality.Medium,
            )
            paper(corner + shadow, 0.3f, ColorFilter.tint(Color.Black))
            paper(corner, 1f, null)
        }
    }
}

/** Beams from [center], a little lighter than what is behind them. */
internal fun DrawScope.rays(center: Offset, turn: Float = 0f, count: Int = 16) {
    val reach = size.width + size.height
    val step = 2 * PI.toFloat() / count
    val beams = Path().apply {
        repeat(count) { index ->
            val angle = index * step + turn * step
            moveTo(center.x, center.y)
            lineTo(center.x + reach * cos(angle), center.y + reach * sin(angle))
            lineTo(center.x + reach * cos(angle + step / 2), center.y + reach * sin(angle + step / 2))
            close()
        }
    }
    drawPath(beams, Color.White.copy(alpha = 0.12f))
}

/** The background most cards have. */
@Composable
internal fun Rays(at: Float = 0.52f) {
    val drift by rememberDrift(9000)
    Canvas(Modifier.fillMaxSize()) { rays(Offset(size.width / 2, size.height * at), drift * 0.5f) }
}

/** Paper torn off along its top, from [top] down. */
internal fun DrawScope.tornPaper(top: Float, color: Color) {
    fun sheet(down: Float, rough: Float, color: Color) {
        val steps = 41
        val path = Path().apply {
            moveTo(0f, size.height)
            repeat(steps) { step ->
                val y = down + rough * sin(step * 2.5f) + 6 * sin(step * 1.1f)
                lineTo(size.width * step / (steps - 1), top + y.dp.toPx())
            }
            lineTo(size.width, size.height)
            close()
        }
        drawPath(path, color)
    }
    sheet(0f, 5f, Color.White)
    sheet(8f, 4f, color)
}

/** One of the drawings, which have a white edge of their own. */
@Composable
internal fun Art(@DrawableRes image: Int, modifier: Modifier = Modifier) {
    Image(painterResource(image), contentDescription = null, modifier = modifier)
}

/** A cover printed with a white edge, lying askew. */
@Composable
internal fun Print(cover: Cover, tilt: Float, modifier: Modifier = Modifier, entrance: () -> Float = { 1f }) {
    MangaCover.Book(
        data = cover,
        modifier = modifier
            .graphicsLayer {
                val shown = entrance()
                rotationZ = tilt - 14f * (1f - shown)
                scaleX = 0.6f + 0.4f * shown
                scaleY = scaleX
            }
            .drawBehind {
                val shadow = Offset(3.dp.toPx(), 6.dp.toPx())
                drawRoundRect(Color.Black.copy(alpha = 0.25f), shadow, cornerRadius = CornerRadius(4.dp.toPx()))
            }
            .background(Color.White, RoundedCornerShape(4.dp))
            .padding(6.dp),
        shape = RoundedCornerShape(2.dp),
    )
}

/** A drawing that goes up and down a little. */
@Composable
internal fun Floating(@DrawableRes image: Int, modifier: Modifier = Modifier) {
    val drift by rememberDrift(1800)
    val entrance by rememberEntrance(millis = 800)
    Art(
        image,
        modifier.graphicsLayer {
            translationY = (1f - entrance) * 300.dp.toPx() - 8.dp.toPx() * drift
            alpha = entrance
        },
    )
}

/** Paper with a dark edge, as the site has. */
internal fun Modifier.paper(color: Color, shape: Shape) = this
    .clip(shape)
    .background(color)
    .border(2.5.dp, RecapColors.Black, shape)

@Composable
internal fun PaperRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .paper(Color.White, RoundedCornerShape(16.dp))
            .padding(start = 10.dp, end = 16.dp, top = 7.dp, bottom = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
