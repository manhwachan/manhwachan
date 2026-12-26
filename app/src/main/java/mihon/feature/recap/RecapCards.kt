package mihon.feature.recap

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.R
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.KeyboardArrowRight
import mihon.icons.materialsymbols.rounded.Share
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import java.text.NumberFormat
import java.util.Locale
import kotlin.time.Duration
import java.time.format.TextStyle as DayStyle

object RecapColors {
    val Black = Color(0xFF121212)
    val Pink = Color(0xFFFF8CC6)
    val Lime = Color(0xFFC8F542)
    val Violet = Color(0xFF6A35FF)
    val Orange = Color(0xFFFF4B2B)
    val Sky = Color(0xFF7FD6FF)
    val Cream = Color(0xFFFFF3E4)
    val Sun = Color(0xFFFFC92E)
    val Blue = Color(0xFF2B49FF)
    val Navy = Color(0xFF10123A)
}

/** Heavy, tight type that shrinks to stay on [maxLines] lines. */
@Composable
internal fun Display(
    text: String,
    size: Int,
    color: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    align: TextAlign = TextAlign.Unspecified,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.045).em,
            lineHeight = 0.95.em,
            textAlign = align,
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
    align: TextAlign = TextAlign.Unspecified,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontWeight = weight,
            fontSize = size.sp,
            lineHeight = 1.25.em,
            textAlign = align,
        ),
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
            .border(2.5.dp, RecapColors.Black, CircleShape)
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
    Rays(at = 0.5f)
    CardContent {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CutText(stringResource(MR.strings.recap_title), 76.dp, Color.White, maxLines = 3)
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Floating(R.drawable.recap_friends_jump, Modifier.fillMaxSize().padding(vertical = 8.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val colors = listOf(RecapColors.Lime, RecapColors.Pink, RecapColors.Sun)
                colors.zip(RecapPeriod.entries) { color, period ->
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
}

@Composable
internal fun EmptyCard(onRestart: () -> Unit) {
    Rays()
    CardContent {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CutText(stringResource(MR.strings.recap_empty_title), 76.dp, RecapColors.Black, maxLines = 2)
            Label(
                text = stringResource(MR.strings.recap_empty_text),
                size = 20,
                color = RecapColors.Black,
                modifier = Modifier.padding(top = 16.dp),
                align = TextAlign.Center,
            )
            Floating(R.drawable.recap_puffs, Modifier.fillMaxWidth().weight(1f).padding(24.dp))
            PillButton(
                text = stringResource(MR.strings.recap_other_period),
                background = Color.White,
                onClick = onRestart,
                icon = MaterialSymbols.Rounded.KeyboardArrowRight,
            )
        }
    }
}

@Composable
internal fun ChaptersCard(period: RecapPeriod, recap: ReadingRecap) {
    val climb by rememberEntrance(millis = 900)
    Canvas(Modifier.fillMaxSize()) {
        tornPaper(size.height - (size.height * 0.27f) * climb, RecapColors.Blue)
    }
    CardContent {
        Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Label(stringResource(period.intro), 21, RecapColors.Black)
            CutText(
                text = formatted(recap.chapters),
                size = 150.dp,
                ink = RecapColors.Black,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp),
            )
            CutText(
                text = pluralStringResource(MR.plurals.recap_chapters_unit, recap.chapters),
                size = 66.dp,
                ink = RecapColors.Black,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Art(
                R.drawable.recap_robot,
                Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp).graphicsLayer {
                    translationX = -(1f - climb) * size.width
                },
            )
            Label(
                text = stringResource(
                    MR.strings.recap_time_and_series,
                    recap.duration.text(),
                    pluralStringResource(MR.plurals.recap_series, recap.seriesCount, recap.seriesCount),
                ),
                size = 20,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 40.dp, vertical = 8.dp),
                align = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun SeriesCard(recap: ReadingRecap) {
    val entrance = rememberEntrance(millis = 800)
    val first = recap.topSeries.first()
    Rays(at = 0.45f)
    CardContent {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CutText(stringResource(MR.strings.recap_number_one), 66.dp, RecapColors.Black, maxLines = 2)
            Box(modifier = Modifier.weight(1f).padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                Print(first.cover, -5f, Modifier.fillMaxHeight().padding(end = 56.dp)) { entrance.value }
                CutText(
                    text = "1",
                    size = 140.dp,
                    ink = RecapColors.Black,
                    modifier = Modifier.align(Alignment.BottomEnd).width(96.dp).padding(bottom = 24.dp),
                )
                Art(
                    R.drawable.sticker_bolt,
                    Modifier.align(Alignment.TopEnd).height(80.dp).graphicsLayer {
                        rotationZ = 10f
                        alpha = entrance.value
                    },
                )
            }
            Label(first.title, 24, RecapColors.Black, weight = FontWeight.ExtraBold, maxLines = 1)
            Label(chaptersText(first.chapters), 17, RecapColors.Black, Modifier.padding(bottom = 14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                recap.topSeries.drop(1).forEachIndexed { index, series ->
                    val shown by rememberEntrance(delay = 500 + index * 150, millis = 500)
                    PaperRow(
                        modifier = Modifier.height(if (recap.topSeries.size > 4) 54.dp else 62.dp).graphicsLayer {
                            alpha = shown
                            translationX = (1f - shown) * 80.dp.toPx()
                        },
                    ) {
                        Box(Modifier.size(28.dp).background(RecapColors.Black, CircleShape), Alignment.Center) {
                            Label("${index + 2}", 15, Color.White)
                        }
                        MangaCover.Book(series.cover, Modifier.fillMaxHeight(), shape = RoundedCornerShape(5.dp))
                        Label(series.title, 17, RecapColors.Black, Modifier.weight(1f), maxLines = 1)
                        Label(formatted(series.chapters), 17, RecapColors.Black)
                    }
                }
            }
        }
    }
}

@Composable
internal fun GenresCard(recap: ReadingRecap) {
    val sizes = listOf(42, 34, 28, 23, 19)
    val colors = listOf(RecapColors.Sun, RecapColors.Lime, Color.White, RecapColors.Sky, RecapColors.Orange)
    Rays(at = 0.6f)
    CardContent {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CutText(stringResource(MR.strings.recap_genres_title), 58.dp, RecapColors.Black, maxLines = 3)
            Spacer(modifier = Modifier.height(18.dp))
            recap.topGenres.forEachIndexed { index, genre ->
                val shown by rememberEntrance(delay = 300 + index * 130, millis = 500)
                Box(
                    modifier = Modifier
                        .offset(y = (-5 * index).dp)
                        .graphicsLayer {
                            alpha = shown
                            scaleX = 1.5f - 0.5f * shown
                            scaleY = scaleX
                            rotationZ = if (index % 2 == 0) -3f else 2.5f
                        }
                        .paper(colors[index], RoundedCornerShape(4.dp))
                        .padding(horizontal = 18.dp, vertical = 7.dp),
                ) {
                    Display(genre, sizes[index], RecapColors.Black)
                }
            }
            Floating(R.drawable.recap_beat, Modifier.fillMaxWidth().weight(1f))
        }
    }
}

private val ReadingTime.art: Int
    get() = when (this) {
        ReadingTime.MORNING -> R.drawable.recap_sunny
        ReadingTime.AFTERNOON -> R.drawable.recap_puffs
        ReadingTime.EVENING -> R.drawable.recap_calm
        ReadingTime.NIGHT -> R.drawable.recap_blanket
    }

@Composable
internal fun HabitCard(recap: ReadingRecap) {
    val entrance by rememberEntrance(millis = 900)
    Rays(at = 0.55f)
    CardContent {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CutText(stringResource(recap.readingTime.title), 104.dp, Color.White, maxLines = 2)
            Label(
                text = stringResource(recap.readingTime.text),
                size = 20,
                color = Color.White,
                modifier = Modifier.padding(top = 12.dp),
                align = TextAlign.Center,
            )
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.BottomCenter) {
                Canvas(Modifier.fillMaxSize()) {
                    val radius = minOf(size.width * 0.44f, size.height * 0.46f)
                    skyDisc(recap.readingTime, center + Offset(0f, (1f - entrance) * size.height), radius)
                }
                Art(recap.readingTime.art, Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.72f))
            }
            Row(
                modifier = Modifier.padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                val day = recap.biggestDay.getDisplayName(DayStyle.SHORT, Locale.getDefault())
                HabitFigure(formatted(recap.longestStreak), stringResource(MR.strings.recap_streak))
                HabitFigure(day, stringResource(MR.strings.recap_biggest_day))
            }
        }
    }
}

@Composable
private fun RowScope.HabitFigure(value: String, name: String) {
    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.height(78.dp), contentAlignment = Alignment.Center) {
            CutText(value, 74.dp, Color.White)
        }
        Label(name, 15, Color.White, Modifier.padding(top = 6.dp), align = TextAlign.Center)
    }
}

/** The sun, or a moon with its craters. */
private fun DrawScope.skyDisc(time: ReadingTime, center: Offset, radius: Float) {
    drawCircle(Color.White, radius, center)
    drawCircle(if (time == ReadingTime.EVENING) RecapColors.Orange else RecapColors.Sun, radius * 0.94f, center)
    if (time != ReadingTime.NIGHT) return
    val crater = Color(0xFFF0AE12)
    drawCircle(crater, radius * 0.13f, center + Offset(-radius * 0.43f, -radius * 0.42f))
    drawCircle(crater, radius * 0.08f, center + Offset(radius * 0.43f, -radius * 0.52f))
    drawCircle(crater, radius * 0.14f, center + Offset(radius * 0.58f, -radius * 0.1f))
    drawCircle(crater, radius * 0.07f, center + Offset(-radius * 0.57f, radius * 0.1f))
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
                drawRect(RecapColors.Blue)
                rays(center)
                tornPaper(size.height - 22.dp.toPx(), RecapColors.Lime)
            }
            Print(recap.topSeries.first().cover, -5f, Modifier.fillMaxHeight(0.8f))
            Art(R.drawable.sticker_heart, Modifier.align(Alignment.BottomStart).padding(18.dp).height(64.dp))
            Art(R.drawable.sticker_bolt, Modifier.align(Alignment.TopEnd).padding(18.dp).height(64.dp))
        }
        Column(
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CutText(stringResource(MR.strings.label_recap), 44.dp, RecapColors.Black)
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
                Label(stringResource(MR.strings.app_name), 13, RecapColors.Black, Modifier.weight(1f))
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
