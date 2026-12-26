package mihon.feature.recap

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.R
import mihon.feature.social.Character
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.KeyboardArrowRight
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
internal fun CharacterImage(character: Character, modifier: Modifier = Modifier) {
    Image(painterResource(character.image), contentDescription = null, modifier = modifier)
}

/** A character in a round picture with a colored edge. */
@Composable
internal fun CharacterDisc(character: Character, color: Color, modifier: Modifier = Modifier) {
    CharacterImage(character, modifier.clip(CircleShape).background(color).padding(6.dp).clip(CircleShape))
}

private fun LocalDate.text(style: FormatStyle = FormatStyle.LONG): String =
    format(DateTimeFormatter.ofLocalizedDate(style))

@Composable
internal fun IntroCard(recap: ReadingRecap) {
    val entrance = rememberEntrance(millis = 900)
    Rays()
    CardContent {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CutText(stringResource(MR.strings.recap_started), 78.dp, RecapColors.Black, maxLines = 2)
            Box(modifier = Modifier.weight(1f).padding(vertical = 28.dp), contentAlignment = Alignment.Center) {
                Print(recap.firstSeries.cover, 4f, Modifier.fillMaxHeight()) { entrance.value }
                Art(
                    R.drawable.sticker_book,
                    Modifier.align(Alignment.BottomStart).height(92.dp).graphicsLayer {
                        translationX = -28.dp.toPx()
                        rotationZ = -10f
                        alpha = entrance.value
                    },
                )
                Art(
                    R.drawable.sticker_heart,
                    Modifier.align(Alignment.TopEnd).height(76.dp).graphicsLayer {
                        translationX = 28.dp.toPx()
                        rotationZ = 10f
                        alpha = entrance.value
                    },
                )
            }
            Label(
                text = recap.firstSeries.title,
                size = 28,
                color = RecapColors.Black,
                weight = FontWeight.ExtraBold,
                maxLines = 2,
                align = TextAlign.Center,
            )
            Label(recap.firstDate.text(), 18, RecapColors.Black, Modifier.padding(top = 6.dp, bottom = 20.dp))
        }
    }
}

@Composable
internal fun PeakCard(recap: ReadingRecap) {
    val entrance by rememberEntrance(millis = 1100)
    Rays(at = 0.5f)
    Canvas(Modifier.fillMaxSize()) {
        // A mountain whose top is that day
        val top = size.height * (1f - 0.43f * entrance)
        fun peak(down: Float, color: Color) = drawPath(
            Path().apply {
                moveTo(size.width * 0.42f, top + down)
                lineTo(size.width * 0.5f, top + down * 0.9f - 6.dp.toPx())
                lineTo(size.width * 0.58f, top + down)
                lineTo(size.width * 1.35f, size.height + down)
                lineTo(size.width * -0.35f, size.height + down)
                close()
            },
            color,
        )
        peak(0f, Color.White)
        peak(12.dp.toPx(), RecapColors.Lime)
    }
    CardContent {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Label(stringResource(MR.strings.recap_peak), 20, Color.White, align = TextAlign.Center)
            CutText(
                text = recap.peakDate.format(DateTimeFormatter.ofPattern("d MMMM", Locale.getDefault())),
                size = 84.dp,
                ink = Color.White,
                modifier = Modifier.padding(top = 14.dp),
                maxLines = 2,
            )
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.BottomCenter) {
                // Stands on top of it
                Art(
                    R.drawable.recap_forest,
                    Modifier.padding(top = 12.dp, bottom = 82.dp).fillMaxSize().graphicsLayer {
                        translationY = (1f - entrance) * size.height * 1.6f
                    },
                )
            }
            CutText(formatted(recap.peakChapters), 130.dp, RecapColors.Black)
            Label(
                text = stringResource(MR.strings.recap_peak_chapters),
                size = 18,
                color = RecapColors.Black,
                modifier = Modifier.padding(top = 10.dp, bottom = 8.dp),
            )
        }
    }
}

@Composable
internal fun QuizCard(recap: ReadingRecap) {
    var picked by remember { mutableIntStateOf(-1) }
    val answer = recap.choices.indexOfFirst { it.cover.mangaId == recap.topSeries.first().cover.mangaId }
    Rays()
    CardContent {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val title = when (picked) {
                -1 -> MR.strings.recap_quiz
                answer -> MR.strings.recap_quiz_right
                else -> MR.strings.recap_quiz_wrong
            }
            Box(modifier = Modifier.height(172.dp), contentAlignment = Alignment.Center) {
                // Stuck on anew with the answer
                key(title) { CutText(stringResource(title), 62.dp, RecapColors.Black, maxLines = 3) }
            }
            recap.choices.forEachIndexed { index, series ->
                val isShown = picked >= 0
                val background = when {
                    isShown && index == answer -> RecapColors.Lime
                    isShown && index == picked -> RecapColors.Pink
                    else -> Color.White
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .paper(background, RoundedCornerShape(18.dp))
                        .clickable(enabled = !isShown, role = Role.Button) { picked = index }
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MangaCover.Book(
                        series.cover,
                        Modifier.fillMaxHeight(),
                        shape = RoundedCornerShape(6.dp),
                    )
                    Label(series.title, 19, RecapColors.Black, Modifier.weight(1f), FontWeight.ExtraBold, maxLines = 2)
                    if (isShown && (index == answer || index == picked)) {
                        Icon(
                            if (index == answer) MaterialSymbols.Rounded.Check else MaterialSymbols.Rounded.Close,
                            contentDescription = null,
                            tint = RecapColors.Black,
                        )
                    }
                }
            }
            val art = when (picked) {
                -1 -> R.drawable.recap_calm
                answer -> R.drawable.recap_beat
                else -> R.drawable.recap_puffs
            }
            Art(art, Modifier.fillMaxWidth().weight(1f))
        }
    }
}

private val stickers = listOf(
    R.drawable.sticker_heart,
    R.drawable.sticker_flame,
    R.drawable.sticker_crane,
    R.drawable.sticker_ramen,
    R.drawable.sticker_onigiri,
)

/** A card to collect for each of the most read series, to swipe through. */
@Composable
internal fun TradingCard(recap: ReadingRecap) {
    val colors = listOf(RecapColors.Sun, RecapColors.Pink, RecapColors.Lime, RecapColors.Sky, RecapColors.Orange)
    val pager = rememberPagerState { recap.topSeries.size }
    val entrance by rememberEntrance(millis = 900)
    CardContent {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            CutText(
                text = stringResource(MR.strings.recap_trading),
                size = 62.dp,
                ink = Color.White,
                modifier = Modifier.padding(horizontal = 24.dp),
                maxLines = 2,
            )
            HorizontalPager(
                state = pager,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 44.dp),
                pageSpacing = 12.dp,
            ) { page ->
                val series = recap.topSeries[page]
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationY = (1f - entrance) * 90f
                            rotationZ = if (page % 2 == 0) -2f else 2f
                            cameraDistance = 14f * density
                        }
                        .padding(vertical = 10.dp),
                ) {
                    val shape = RoundedCornerShape(22.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 16.dp)
                            .clip(shape)
                            .background(colors[page % colors.size])
                            .border(6.dp, Color.White, shape)
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Label(series.title, 20, RecapColors.Black, Modifier.padding(end = 60.dp), maxLines = 1)
                        MangaCover.Book(
                            series.cover,
                            Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .border(3.dp, RecapColors.Black, RoundedCornerShape(10.dp)),
                            shape = RoundedCornerShape(10.dp),
                        )
                        Stat(stringResource(MR.strings.recap_chapters), formatted(series.chapters))
                        Stat(stringResource(MR.strings.recap_time), series.duration.text())
                        Stat(stringResource(MR.strings.recap_days_read), formatted(series.days))
                        Stat(stringResource(MR.strings.recap_since), series.since.text(FormatStyle.MEDIUM))
                    }
                    CutText(
                        text = "${page + 1}",
                        size = 84.dp,
                        ink = RecapColors.Black,
                        modifier = Modifier.align(Alignment.TopEnd).padding(end = 8.dp).width(64.dp),
                    )
                    Art(
                        stickers[page % stickers.size],
                        Modifier.align(Alignment.CenterStart).height(70.dp).graphicsLayer {
                            translationX = -22.dp.toPx()
                            translationY = 70.dp.toPx()
                            rotationZ = -12f
                        },
                    )
                }
            }
            Label(
                text = "${pager.currentPage + 1} / ${recap.topSeries.size}",
                size = 15,
                color = Color.White,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}

@Composable
private fun Stat(name: String, value: String, size: Int = 16) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Label(name, size, RecapColors.Black, Modifier.weight(1f), FontWeight.Medium, maxLines = 1)
        Label(value, size, RecapColors.Black, weight = FontWeight.ExtraBold, maxLines = 1)
    }
}

private val ReadingStatus.art: Int
    get() = when (this) {
        ReadingStatus.EXCLUSIVE -> R.drawable.recap_calm
        ReadingStatus.COMMITTED -> R.drawable.recap_book
        ReadingStatus.TRIANGLE -> R.drawable.recap_star
        ReadingStatus.PLAYING -> R.drawable.recap_kitty
        ReadingStatus.FAST -> R.drawable.recap_beat
        ReadingStatus.COMPLICATED -> R.drawable.recap_puffs
    }

@Composable
internal fun StatusCard(recap: ReadingRecap) {
    val entrance by rememberEntrance(millis = 900)
    Rays(at = 0.55f)
    CardContent {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Label(stringResource(MR.strings.recap_status), 20, RecapColors.Black)
            CutText(
                text = stringResource(recap.status.title),
                size = 92.dp,
                ink = RecapColors.Black,
                modifier = Modifier.padding(top = 12.dp),
                maxLines = 2,
            )
            Box(modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 14.dp), Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(Color.White, size.minDimension * 0.48f * entrance)
                    drawCircle(RecapColors.Violet, size.minDimension * 0.455f * entrance)
                }
                Floating(recap.status.art, Modifier.fillMaxSize())
            }
            Label(
                text = stringResource(recap.status.text),
                size = 21,
                color = RecapColors.Black,
                modifier = Modifier.padding(horizontal = 16.dp),
                align = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun HoursCard(recap: ReadingRecap) {
    val climb by rememberEntrance(millis = 1200)
    val most = recap.hours.max().coerceAtLeast(1)
    val peak = recap.hours.indexOf(recap.hours.max())
    val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    CardContent {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Label(stringResource(MR.strings.recap_hours_title), 20, Color.White)
            CutText(LocalTime.of(peak, 0).format(time), 100.dp, Color.White, Modifier.padding(top = 12.dp))
            Art(R.drawable.recap_cat_walk, Modifier.padding(top = 20.dp).height(96.dp))
            Canvas(modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp, bottom = 16.dp)) {
                val slot = size.width / 24
                recap.hours.forEachIndexed { hour, count ->
                    // Hours without reading keep a dot, so the day stays readable
                    val height = maxOf(slot * 0.7f, size.height * count / most * climb)
                    val topLeft = Offset(hour * slot + slot * 0.1f, size.height - height)
                    val bar = Size(slot * 0.8f, height)
                    val radius = CornerRadius(slot * 0.25f)
                    drawRoundRect(if (hour == peak) RecapColors.Sun else RecapColors.Blue, topLeft, bar, radius)
                    drawRoundRect(Color.White, topLeft, bar, radius, Stroke(1.5.dp.toPx()))
                }
            }
            Row {
                listOf(0, 6, 12, 18).forEach {
                    Label(LocalTime.of(it, 0).format(time), 13, Color.White, Modifier.weight(1f), maxLines = 1)
                }
            }
        }
    }
}

@Composable
internal fun MachineCard(period: RecapPeriod, recap: ReadingRecap) {
    val moments = recap.moments.takeLast(12)
    val rowHeight = (540 / moments.size).coerceIn(42, 92)
    Rays()
    CardContent {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CutText(stringResource(MR.strings.recap_machine), 58.dp, RecapColors.Black, maxLines = 2)
            Spacer(Modifier.height(16.dp))
            moments.forEachIndexed { index, moment ->
                val shown by rememberEntrance(delay = index * 90, millis = 500)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rowHeight.dp)
                        .graphicsLayer {
                            alpha = shown
                            translationX = (1f - shown) * 60.dp.toPx()
                        }
                        .padding(vertical = 2.dp)
                        .paper(Color.White, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val pattern = if (period == RecapPeriod.MONTH) "d MMM" else "MMM"
                    Label(
                        text = moment.start.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault())),
                        size = 16,
                        color = RecapColors.Violet,
                        modifier = Modifier.width(if (period == RecapPeriod.MONTH) 56.dp else 42.dp),
                        weight = FontWeight.Black,
                        maxLines = 1,
                    )
                    MangaCover.Book(
                        moment.series.cover,
                        Modifier.fillMaxHeight(),
                        shape = RoundedCornerShape(4.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Label(moment.series.title, 16, RecapColors.Black, weight = FontWeight.ExtraBold, maxLines = 1)
                        if (rowHeight >= 60) {
                            Label(chaptersText(moment.chapters), 14, RecapColors.Black, weight = FontWeight.Medium)
                        }
                    }
                    if (rowHeight < 60) Label(formatted(moment.chapters), 15, RecapColors.Black)
                }
            }
        }
    }
}

@Composable
internal fun PlaceCard(recap: ReadingRecap) {
    val drift by rememberDrift(5000)
    val entrance by rememberEntrance(millis = 1100)
    Rays(at = 0.6f)
    CardContent {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Label(stringResource(MR.strings.recap_place), 20, RecapColors.Black, align = TextAlign.Center)
            CutText(
                text = stringResource(recap.place.title),
                size = 60.dp,
                ink = RecapColors.Black,
                modifier = Modifier.padding(top = 12.dp),
                maxLines = 3,
            )
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 20.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                // The view from a window there, at the time they read
                val shape = RoundedCornerShape(topStart = 150.dp, topEnd = 150.dp)
                Canvas(
                    modifier = Modifier
                        .width(300.dp)
                        .fillMaxHeight()
                        .clip(shape)
                        .background(if (recap.readingTime == ReadingTime.NIGHT) RecapColors.Navy else RecapColors.Sky)
                        .border(9.dp, Color.White, shape),
                ) {
                    val sun = Offset(size.width * (0.5f + 0.06f * drift), size.height * (0.7f - 0.42f * entrance))
                    sky(recap.readingTime, sun, 56.dp.toPx())
                    fun hill(at: Float, radius: Float, up: Float, color: Color) =
                        drawCircle(
                            color,
                            size.width * radius,
                            Offset(size.width * at, size.height * (1f - up) + size.width * radius),
                        )
                    hill(0.12f + 0.02f * drift, 0.6f, 0.36f, RecapColors.Violet)
                    hill(0.9f - 0.02f * drift, 0.55f, 0.28f, RecapColors.Lime)
                }
                Art(R.drawable.recap_fox, Modifier.fillMaxWidth().fillMaxHeight(0.6f))
            }
        }
    }
}

@Composable
internal fun BookCard(recap: ReadingRecap) {
    val entrance by rememberEntrance(millis = 1000)
    val title = stringResource(
        when (recap.readingTime) {
            ReadingTime.MORNING -> MR.strings.recap_book_morning
            ReadingTime.AFTERNOON -> MR.strings.recap_book_afternoon
            ReadingTime.EVENING -> MR.strings.recap_book_evening
            ReadingTime.NIGHT -> MR.strings.recap_book_night
        },
        stringResource(recap.place.noun),
    )
    Rays(at = 0.6f)
    CardContent {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CutText(stringResource(MR.strings.recap_book), 58.dp, RecapColors.Black, maxLines = 2)
            Box(modifier = Modifier.weight(1f).padding(top = 28.dp, bottom = 22.dp)) {
                val shape = RoundedCornerShape(topStart = 5.dp, topEnd = 12.dp, bottomEnd = 12.dp, bottomStart = 5.dp)
                Row(
                    modifier = Modifier
                        .width(290.dp)
                        .fillMaxHeight()
                        .graphicsLayer {
                            rotationZ = -14f * (1f - entrance) - 4f
                            translationY = (1f - entrance) * 500.dp.toPx()
                        }
                        .clip(shape)
                        .background(Color.White)
                        .padding(6.dp),
                ) {
                    Box(Modifier.width(18.dp).fillMaxHeight().background(RecapColors.Black))
                    Box(Modifier.fillMaxSize().clipToBounds().background(RecapColors.Sun)) {
                        Canvas(Modifier.fillMaxSize()) { rays(Offset(size.width / 2, size.height * 0.7f), count = 14) }
                        Column(
                            modifier = Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            CutText(title, 48.dp, RecapColors.Black, maxLines = 3)
                            Art(R.drawable.recap_star, Modifier.fillMaxWidth().weight(1f).padding(top = 10.dp))
                        }
                    }
                }
                Art(
                    R.drawable.sticker_crane,
                    Modifier.align(Alignment.BottomEnd).height(76.dp).graphicsLayer {
                        translationX = 22.dp.toPx()
                        translationY = 14.dp.toPx()
                        rotationZ = 8f
                        alpha = entrance
                    },
                )
            }
            Label(
                text = pluralStringResource(MR.plurals.recap_book_chapters, recap.chapters, formatted(recap.chapters)),
                size = 21,
                color = RecapColors.Black,
                align = TextAlign.Center,
            )
            Label(
                text = "${stringResource(MR.strings.recap_starring)} ${recap.topSeries.first().title}",
                size = 16,
                color = RecapColors.Black,
                modifier = Modifier.padding(top = 4.dp),
                maxLines = 2,
                align = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun TwinCard(onTwin: () -> Unit) {
    val entrance by rememberEntrance(millis = 900)
    Rays()
    CardContent {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CutText(stringResource(MR.strings.recap_twin), 64.dp, RecapColors.Black, maxLines = 3)
            Label(
                text = stringResource(MR.strings.recap_twin_text),
                size = 19,
                color = RecapColors.Black,
                modifier = Modifier.padding(top = 14.dp),
                align = TextAlign.Center,
            )
            Row(modifier = Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                listOf(R.drawable.recap_fox to -1, R.drawable.recap_teal to 1).forEach { (image, side) ->
                    Art(
                        image,
                        Modifier.weight(1f).graphicsLayer {
                            translationX = side * (1f - entrance) * 200.dp.toPx()
                            rotationZ = side * 3f
                        },
                    )
                }
            }
            PillButton(
                text = stringResource(MR.strings.recap_twin_meet),
                background = Color.White,
                onClick = onTwin,
                icon = MaterialSymbols.Rounded.KeyboardArrowRight,
            )
        }
    }
}

@Composable
internal fun ReceiptCard(period: RecapPeriod, recap: ReadingRecap) {
    val entrance by rememberEntrance(millis = 1400)
    Rays()
    CardContent {
        Paper(
            modifier = Modifier.align(Alignment.TopCenter).width(320.dp).graphicsLayer {
                // Comes out of the top as from a till
                translationY = -(1f - entrance) * size.height
            },
        ) {
            CutText(stringResource(MR.strings.recap_receipt), 58.dp, RecapColors.Black)
            Label(
                "${stringResource(period.label)} · ${LocalDate.now().text(FormatStyle.MEDIUM)}",
                14,
                RecapColors.Black,
                weight = FontWeight.Medium,
            )
            Rule()
            recap.topSeries.forEach { series ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Label(series.title, 16, RecapColors.Black, Modifier.weight(1f), FontWeight.Medium, maxLines = 1)
                    Label(formatted(series.chapters), 16, RecapColors.Black, weight = FontWeight.ExtraBold)
                }
            }
            val others = recap.chapters - recap.topSeries.sumOf { it.chapters }
            if (others > 0) Stat(stringResource(MR.strings.recap_everything_else), formatted(others))
            Rule()
            Stat(stringResource(MR.strings.recap_total), chaptersText(recap.chapters), size = 18)
            Stat(stringResource(MR.strings.recap_paid), recap.duration.text())
            Stat(stringResource(MR.strings.recap_streak_short), formatted(recap.longestStreak))
            Rule()
            Label(stringResource(MR.strings.recap_thanks), 15, RecapColors.Black, weight = FontWeight.Medium)
            Canvas(Modifier.fillMaxWidth().height(48.dp)) {
                // Lines as wide as the hours of the day were busy
                val most = recap.hours.max().coerceAtLeast(1)
                val slot = size.width / recap.hours.size
                recap.hours.forEachIndexed { index, count ->
                    val width = slot * (0.2f + 0.6f * count / most)
                    drawRect(RecapColors.Black, Offset(index * slot, 0f), Size(width, size.height))
                }
            }
        }
        Art(
            R.drawable.sticker_tea,
            Modifier.align(Alignment.BottomEnd).padding(end = 16.dp).height(96.dp).graphicsLayer {
                rotationZ = 8f
                alpha = entrance
            },
        )
    }
}

@Composable
private fun Rule() {
    Canvas(Modifier.fillMaxWidth().height(1.dp)) { drawRect(RecapColors.Black.copy(alpha = 0.35f)) }
}

/** White paper, torn off at the bottom. */
@Composable
private fun Paper(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(modifier = modifier) {
        Canvas(Modifier.matchParentSize()) {
            val teeth = 20
            val tooth = size.width / teeth
            val edge = size.height - tooth
            val paper = Path().apply {
                lineTo(size.width, 0f)
                lineTo(size.width, edge)
                for (index in teeth downTo 1) {
                    lineTo((index - 0.5f) * tooth, size.height)
                    lineTo((index - 1) * tooth, edge)
                }
                close()
            }
            drawPath(paper, Color.White)
        }
        Column(
            modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}
