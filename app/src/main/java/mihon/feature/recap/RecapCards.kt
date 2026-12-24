package mihon.feature.recap

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.manga.components.MangaCover
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.KeyboardArrowRight
import mihon.icons.materialsymbols.rounded.Share
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.time.Duration
import java.time.format.TextStyle as DayStyle

object RecapColors {
    val Black = Color(0xFF121212)
    val Pink = Color(0xFFFF4F9A)
    val Lime = Color(0xFFCDF546)
    val Violet = Color(0xFF5B2EFF)
    val Orange = Color(0xFFFF5A1F)
    val Sky = Color(0xFF8FE3FF)
    val Cream = Color(0xFFFFF3E4)
}

/** Heavy, tight type that shrinks to stay on [maxLines] lines. */
@Composable
internal fun Display(text: String, size: Int, color: Color, modifier: Modifier = Modifier, maxLines: Int = 1) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.045).em,
            lineHeight = 0.95.em,
        ),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = size.sp, stepSize = 2.sp),
    )
}

@Composable
internal fun Label(
    text: String,
    size: Int,
    color: Color,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Bold,
    maxLines: Int = Int.MAX_VALUE,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(color = color, fontWeight = weight, fontSize = size.sp, lineHeight = 1.25.em),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun PillButton(
    text: String,
    background: Color,
    onClick: () -> Unit,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    iconFirst: Boolean = false,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(CircleShape)
            .background(background)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (iconFirst) {
            Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
        } else {
            Arrangement.SpaceBetween
        },
    ) {
        if (iconFirst) Icon(icon, contentDescription = null, tint = RecapColors.Black)
        Label(text, 20, RecapColors.Black, weight = FontWeight.ExtraBold, maxLines = 1)
        if (!iconFirst) Icon(icon, contentDescription = null, tint = RecapColors.Black)
    }
}

@Composable
internal fun RecapHeader(cards: Int, current: Int, progress: () -> Float, ink: Color, onClose: () -> Unit) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp).height(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(cards) { card ->
                Canvas(modifier = Modifier.weight(1f).fillMaxHeight().clip(CircleShape)) {
                    drawRect(ink.copy(alpha = 0.3f))
                    val filled = when {
                        card < current -> 1f
                        card == current -> progress().coerceIn(0f, 1f)
                        else -> 0f
                    }
                    drawRect(ink, size = Size(size.width * filled, size.height))
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Label(stringResource(MR.strings.label_recap), 15, ink, Modifier.weight(1f))
            IconButton(onClick = onClose) {
                Icon(MaterialSymbols.Rounded.Close, stringResource(MR.strings.action_close), tint = ink)
            }
        }
    }
}

@Composable
internal fun CardContent(content: @Composable BoxScope.() -> Unit) {
    Box(modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(top = 72.dp, bottom = 24.dp)) { content() }
}

internal fun DrawScope.rings(center: Offset, scale: Float, vararg rings: Pair<Dp, Color>) =
    rings.forEach { (radius, color) -> drawCircle(color, radius.toPx() * scale, center) }

@Composable
internal fun StartCard(onPeriod: (RecapPeriod) -> Unit) {
    val drift by rememberDrift(4000)
    Canvas(Modifier.fillMaxSize()) {
        rings(
            Offset(size.width * (0.85f - 0.1f * drift), size.height * (0.4f + 0.04f * drift)),
            1f + 0.08f * drift,
            250.dp to RecapColors.Pink,
            190.dp to RecapColors.Orange,
            130.dp to RecapColors.Black,
            70.dp to RecapColors.Violet,
        )
    }
    CardContent {
        Display(
            text = stringResource(MR.strings.recap_title),
            size = 80,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 24.dp).height(260.dp),
            maxLines = 3,
        )
        Column(
            modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            listOf(RecapColors.Lime, RecapColors.Pink, RecapColors.Cream).zip(RecapPeriod.entries) { color, period ->
                PillButton(
                    text = stringResource(period.label),
                    background = color,
                    onClick = { onPeriod(period) },
                    icon = MaterialSymbols.Rounded.KeyboardArrowRight,
                )
            }
        }
    }
}

@Composable
internal fun EmptyCard(onRestart: () -> Unit) {
    val drift by rememberDrift(3000)
    Canvas(Modifier.fillMaxSize()) {
        rings(
            Offset(size.width / 2, size.height * 0.52f),
            1f + 0.06f * drift,
            150.dp to RecapColors.Violet,
            100.dp to RecapColors.Pink,
            50.dp to RecapColors.Cream,
        )
    }
    CardContent {
        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Display(stringResource(MR.strings.recap_empty_title), 60, RecapColors.Black, maxLines = 2)
            Label(stringResource(MR.strings.recap_empty_text), 20, RecapColors.Black, Modifier.padding(top = 12.dp))
        }
        PillButton(
            text = stringResource(MR.strings.recap_other_period),
            background = Color.White,
            onClick = onRestart,
            icon = MaterialSymbols.Rounded.KeyboardArrowRight,
            modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 24.dp),
        )
    }
}

@Composable
internal fun ChaptersCard(period: RecapPeriod, recap: ReadingRecap) {
    val climb by rememberEntrance(millis = 1100)
    val count by rememberEntrance(delay = 200, millis = 1600)
    Canvas(Modifier.fillMaxSize()) {
        val steps = 7
        val step = size.width / steps
        repeat(steps) { index ->
            // Each step comes up a little after the one before it
            val up = ((climb * 1.6f) - index * 0.1f).coerceIn(0f, 1f)
            val top = size.height - (size.height * 0.45f - index * 42.dp.toPx()) * up
            drawRect(RecapColors.Pink, Offset(index * step, top), Size(step + 1f, size.height - top))
            val inner = top + 88.dp.toPx() - index * 8.dp.toPx()
            drawRect(RecapColors.Violet, Offset(index * step, inner), Size(step + 1f, size.height))
        }
    }
    CardContent {
        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Label(stringResource(period.intro), 24, RecapColors.Black)
            Display(formatted((recap.chapters * count).roundToInt()), 170, RecapColors.Black, Modifier.height(168.dp))
            Display(pluralStringResource(MR.plurals.recap_chapters_unit, recap.chapters), 62, RecapColors.Black)
        }
        Label(
            text = stringResource(
                MR.strings.recap_time_and_series,
                recap.duration.text(),
                pluralStringResource(MR.plurals.recap_series, recap.seriesCount, recap.seriesCount),
            ),
            size = 26,
            color = Color.White,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 24.dp, bottom = 24.dp).width(200.dp),
        )
    }
}

@Composable
internal fun SeriesCard(recap: ReadingRecap) {
    val drift by rememberDrift(3500)
    val entrance by rememberEntrance(millis = 800)
    val first = recap.topSeries.first()
    Canvas(Modifier.fillMaxSize()) {
        val slant = Path().apply {
            lineTo(size.width, 0f)
            lineTo(size.width, size.height * (0.36f + 0.04f * drift))
            lineTo(0f, size.height * (0.56f - 0.04f * drift))
            close()
        }
        drawPath(slant, RecapColors.Orange)
    }
    CardContent {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            Display(stringResource(MR.strings.recap_number_one), 44, RecapColors.Black)
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MangaCover.Book(
                    data = first.cover,
                    modifier = Modifier.width(184.dp).graphicsLayer {
                        rotationZ = -16f + 11f * entrance
                        scaleX = 0.7f + 0.3f * entrance
                        scaleY = scaleX
                    },
                    shape = RoundedCornerShape(6.dp),
                )
                Display(
                    text = "1",
                    size = 210,
                    color = RecapColors.Lime,
                    modifier = Modifier.height(200.dp).graphicsLayer { translationY = (1f - entrance) * 200.dp.toPx() },
                )
            }
            Display(first.title, 44, RecapColors.Black, Modifier.padding(top = 20.dp).height(48.dp))
            Label(chaptersText(first.chapters), 18, RecapColors.Black)
            Spacer(modifier = Modifier.weight(1f))
            recap.topSeries.drop(1).forEachIndexed { index, series ->
                val shown by rememberEntrance(delay = 500 + index * 150, millis = 500)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .graphicsLayer {
                            alpha = shown
                            translationX = (1f - shown) * 80.dp.toPx()
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Label("${index + 2}", 26, RecapColors.Black, Modifier.width(22.dp), FontWeight.Black)
                    MangaCover.Book(series.cover, Modifier.height(46.dp), shape = RoundedCornerShape(4.dp))
                    Label(series.title, 18, RecapColors.Black, Modifier.weight(1f), FontWeight.ExtraBold, maxLines = 1)
                    Label(formatted(series.chapters), 16, RecapColors.Black)
                }
            }
        }
    }
}

@Composable
internal fun GenresCard(recap: ReadingRecap) {
    val heights = listOf(132, 108, 88, 72, 58)
    val widths = listOf(0.95f, 0.85f, 0.73f, 0.6f, 0.48f)
    val sizes = listOf(66, 54, 40, 30, 22)
    val colors = listOf(RecapColors.Lime, RecapColors.Pink, RecapColors.Orange, RecapColors.Sky, RecapColors.Cream)
    CardContent {
        Display(
            text = stringResource(MR.strings.recap_genres_title),
            size = 50,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 24.dp).height(150.dp),
            maxLines = 3,
        )
        Column(modifier = Modifier.padding(top = 176.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            recap.topGenres.forEachIndexed { index, genre ->
                val shown by rememberEntrance(delay = index * 130, millis = 700)
                Box(
                    modifier = Modifier
                        .fillMaxWidth(widths[index])
                        .height(heights[index].dp)
                        .graphicsLayer { translationX = (shown - 1f) * size.width }
                        .background(colors[index], RoundedCornerShape(topEndPercent = 50, bottomEndPercent = 50))
                        .padding(start = 24.dp, end = (heights[index] / 3).dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Display(genre, sizes[index], RecapColors.Black)
                }
            }
        }
    }
}

@Composable
internal fun HabitCard(recap: ReadingRecap) {
    val drift by rememberDrift(3000)
    val entrance by rememberEntrance(millis = 900)
    Canvas(Modifier.fillMaxSize()) {
        val center = Offset(size.width / 2, size.height * 0.52f)
        val scale = entrance * (1f + 0.05f * drift)
        rings(center, scale, 210.dp to RecapColors.Lime, 160.dp to RecapColors.Pink, 108.dp to RecapColors.Violet)
        sky(recap.readingTime, center, 56.dp.toPx() * scale)
    }
    CardContent {
        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Display(stringResource(recap.readingTime.title), 76, RecapColors.Black)
            Label(stringResource(recap.readingTime.text), 20, RecapColors.Black)
        }
        Row(
            modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Display(formatted((recap.longestStreak * entrance).roundToInt()), 72, RecapColors.Black)
                Label(stringResource(MR.strings.recap_streak), 16, RecapColors.Black)
            }
            Column(modifier = Modifier.weight(1f)) {
                Display(recap.biggestDay.getDisplayName(DayStyle.SHORT, Locale.getDefault()), 72, RecapColors.Black)
                Label(stringResource(MR.strings.recap_biggest_day), 16, RecapColors.Black)
            }
        }
    }
}

/** The sun rising, up, or setting, or a moon. */
internal fun DrawScope.sky(time: ReadingTime, center: Offset, radius: Float) {
    val disc = Path().apply { addOval(Rect(center, radius)) }
    val cut = Path().apply {
        when (time) {
            ReadingTime.NIGHT ->
                addOval(Rect(center + Offset(radius * 0.45f, -radius * 0.3f), radius * 0.88f))
            ReadingTime.MORNING ->
                addRect(Rect(center - Offset(radius, 0f), Size(radius * 2, radius)))
            ReadingTime.EVENING ->
                addRect(Rect(center - Offset(radius, -radius * 0.45f), Size(radius * 2, radius)))
            ReadingTime.AFTERNOON -> Unit
        }
    }
    drawPath(Path.combine(PathOperation.Difference, disc, cut), RecapColors.Cream)
}

@Composable
internal fun ShareCard(
    period: RecapPeriod,
    recap: ReadingRecap,
    layer: GraphicsLayer,
    onShare: () -> Unit,
    onRestart: () -> Unit,
) {
    CardContent {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .width(320.dp)
                    // Square corners in the shared picture, which can't be see-through
                    .clip(RoundedCornerShape(12.dp))
                    .drawWithContent {
                        layer.record { this@drawWithContent.drawContent() }
                        drawLayer(layer)
                    }
                    .background(RecapColors.Lime),
            ) {
                Summary(period, recap)
            }
            PillButton(
                text = stringResource(MR.strings.action_share),
                background = Color.White,
                onClick = onShare,
                icon = MaterialSymbols.Rounded.Share,
                modifier = Modifier.padding(top = 20.dp),
                iconFirst = true,
            )
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onRestart)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Label(stringResource(MR.strings.recap_again), 16, Color.White)
            }
        }
    }
}

@Composable
private fun Summary(period: RecapPeriod, recap: ReadingRecap) {
    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(0.dp)), Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                rings(
                    center,
                    1f,
                    190.dp to RecapColors.Pink,
                    145.dp to RecapColors.Orange,
                    100.dp to RecapColors.Violet,
                )
            }
            MangaCover.Book(
                data = recap.topSeries.first().cover,
                modifier = Modifier.fillMaxHeight(0.78f),
                shape = RoundedCornerShape(4.dp),
            )
        }
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Ranking(
                    stringResource(MR.strings.recap_top_series),
                    recap.topSeries.map {
                        it.title
                    },
                    Modifier.weight(1f),
                )
                if (recap.topGenres.isNotEmpty()) {
                    Ranking(stringResource(MR.strings.recap_top_genres), recap.topGenres, Modifier.weight(1f))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Figure(stringResource(MR.strings.recap_chapters), formatted(recap.chapters), Modifier.weight(1f))
                Figure(stringResource(MR.strings.recap_time), recap.duration.text(), Modifier.weight(1f))
            }
            Row {
                Label(stringResource(MR.strings.label_recap), 13, RecapColors.Black, Modifier.weight(1f))
                Label(stringResource(period.label), 13, RecapColors.Black)
            }
        }
    }
}

@Composable
private fun Ranking(title: String, entries: List<String>, modifier: Modifier) {
    Column(modifier = modifier) {
        Label(title, 13, RecapColors.Black, Modifier.padding(bottom = 4.dp), FontWeight.Medium)
        entries.forEachIndexed { index, entry ->
            Label("${index + 1} $entry", 16, RecapColors.Black, weight = FontWeight.ExtraBold, maxLines = 1)
        }
    }
}

@Composable
private fun Figure(title: String, value: String, modifier: Modifier) {
    Column(modifier = modifier) {
        Label(title, 13, RecapColors.Black, weight = FontWeight.Medium)
        Display(value, 34, RecapColors.Black, Modifier.height(36.dp))
    }
}

@Composable
internal fun chaptersText(count: Int) =
    "${formatted(count)} ${pluralStringResource(MR.plurals.recap_chapters_unit, count)}"

@Composable
internal fun Duration.text(): String {
    val hours = inWholeHours.toInt()
    val minutes = inWholeMinutes.toInt()
    return if (hours > 0) {
        pluralStringResource(MR.plurals.recap_hours, hours, hours)
    } else {
        pluralStringResource(MR.plurals.recap_minutes, minutes, minutes)
    }
}

@Composable
internal fun formatted(number: Int): String = remember(number) { NumberFormat.getIntegerInstance().format(number) }
