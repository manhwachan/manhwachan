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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.manga.components.MangaCover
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
import kotlin.math.roundToInt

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
    val entrance by rememberEntrance(millis = 1000)
    val drift by rememberDrift(3800)
    Canvas(Modifier.fillMaxSize()) {
        rings(
            Offset(size.width * 0.5f, size.height * 0.5f),
            entrance * (1f + 0.05f * drift),
            230.dp to RecapColors.Sky,
            178.dp to RecapColors.Violet,
            128.dp to RecapColors.Orange,
        )
    }
    CardContent {
        Display(
            text = stringResource(MR.strings.recap_started),
            size = 56,
            color = RecapColors.Black,
            modifier = Modifier.padding(horizontal = 24.dp).height(120.dp),
            maxLines = 2,
        )
        MangaCover.Book(
            data = recap.firstSeries.cover,
            modifier = Modifier.align(Alignment.Center).width(170.dp).graphicsLayer {
                rotationZ = 10f * (1f - entrance) + 4f
                scaleX = 0.5f + 0.5f * entrance
                scaleY = scaleX
            },
            shape = RoundedCornerShape(6.dp),
        )
        Column(modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 24.dp)) {
            Display(recap.firstSeries.title, 40, RecapColors.Black, maxLines = 2)
            Label(recap.firstDate.text(), 18, RecapColors.Black, Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
internal fun PeakCard(recap: ReadingRecap) {
    val entrance by rememberEntrance(millis = 1300)
    Canvas(Modifier.fillMaxSize()) {
        // A mountain whose top is that day
        val top = size.height * (1f - 0.58f * entrance)
        fun peak(width: Float, down: Float, color: Color) = drawPath(
            Path().apply {
                moveTo(size.width / 2, top + down)
                lineTo(size.width * (0.5f + width), size.height)
                lineTo(size.width * (0.5f - width), size.height)
                close()
            },
            color,
        )
        peak(1.1f, 0f, RecapColors.Orange)
        peak(0.75f, 90.dp.toPx(), RecapColors.Pink)
        peak(0.42f, 190.dp.toPx(), RecapColors.Lime)
    }
    CardContent {
        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Label(stringResource(MR.strings.recap_peak), 22, Color.White)
            Display(
                text = recap.peakDate.format(DateTimeFormatter.ofPattern("d MMMM", Locale.getDefault())),
                size = 72,
                color = Color.White,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        Column(
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Display(formatted((recap.peakChapters * entrance).roundToInt()), 96, RecapColors.Black)
            Label(
                stringResource(MR.strings.recap_peak_chapters),
                16,
                RecapColors.Black,
                weight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
internal fun QuizCard(recap: ReadingRecap) {
    var picked by remember { mutableIntStateOf(-1) }
    val answer = recap.choices.indexOfFirst { it.cover.mangaId == recap.topSeries.first().cover.mangaId }
    val drift by rememberDrift(3000)
    Canvas(Modifier.fillMaxSize()) {
        rings(
            Offset(size.width * 0.95f, size.height * (0.95f - 0.03f * drift)),
            1f,
            260.dp to RecapColors.Pink,
            190.dp to RecapColors.Cream,
            120.dp to RecapColors.Violet,
        )
    }
    CardContent {
        Column(modifier = Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Display(
                text = stringResource(
                    when (picked) {
                        -1 -> MR.strings.recap_quiz
                        answer -> MR.strings.recap_quiz_right
                        else -> MR.strings.recap_quiz_wrong
                    },
                ),
                size = 52,
                color = RecapColors.Black,
                modifier = Modifier.height(160.dp),
                maxLines = 3,
            )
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
                        .height(108.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(background)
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
        }
    }
}

/** A card to collect for each of the most read series, to swipe through. */
@Composable
internal fun TradingCard(recap: ReadingRecap) {
    val colors = listOf(RecapColors.Lime, RecapColors.Pink, RecapColors.Sky, RecapColors.Orange, RecapColors.Cream)
    val pager = rememberPagerState { recap.topSeries.size }
    val entrance by rememberEntrance(millis = 900)
    CardContent {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Display(
                text = stringResource(MR.strings.recap_trading),
                size = 44,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 24.dp).height(92.dp),
                maxLines = 2,
            )
            HorizontalPager(
                state = pager,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 44.dp),
                pageSpacing = 16.dp,
            ) { page ->
                val series = recap.topSeries[page]
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationY = (1f - entrance) * 90f
                            cameraDistance = 14f * density
                        }
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors[page % colors.size])
                        .border(6.dp, RecapColors.Black.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Display(series.title, 28, RecapColors.Black, Modifier.weight(1f), maxLines = 2)
                        Display("#${page + 1}", 40, RecapColors.Black, Modifier.padding(start = 12.dp).width(56.dp))
                    }
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        MangaCover.Book(
                            series.cover,
                            Modifier.fillMaxHeight(),
                            shape = RoundedCornerShape(10.dp),
                        )
                    }
                    Stat(stringResource(MR.strings.recap_chapters), formatted(series.chapters))
                    Stat(stringResource(MR.strings.recap_time), series.duration.text())
                    Stat(stringResource(MR.strings.recap_days_read), formatted(series.days))
                    Stat(stringResource(MR.strings.recap_since), series.since.text(FormatStyle.MEDIUM))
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

private val ReadingStatus.character: Character
    get() = when (this) {
        ReadingStatus.EXCLUSIVE -> Character.CALM
        ReadingStatus.COMMITTED -> Character.BOOK
        ReadingStatus.TRIANGLE -> Character.STAR
        ReadingStatus.PLAYING -> Character.KITTY
        ReadingStatus.FAST -> Character.BEAT
        ReadingStatus.COMPLICATED -> Character.PUFFS
    }

@Composable
internal fun StatusCard(recap: ReadingRecap) {
    val drift by rememberDrift(2600)
    val entrance by rememberEntrance(millis = 900)
    Canvas(Modifier.fillMaxSize()) {
        rings(
            Offset(size.width / 2, size.height * 0.52f),
            entrance * (1f + 0.04f * drift),
            190.dp to RecapColors.Violet,
        )
    }
    CardContent {
        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Label(stringResource(MR.strings.recap_status), 20, RecapColors.Black)
            Display(stringResource(recap.status.title), 68, RecapColors.Black, Modifier.height(120.dp), maxLines = 2)
        }
        CharacterDisc(
            character = recap.status.character,
            color = RecapColors.Pink,
            modifier = Modifier.align(Alignment.Center).size(290.dp).graphicsLayer {
                scaleX = 0.4f + 0.6f * entrance
                scaleY = scaleX
            },
        )
        Label(
            text = stringResource(recap.status.text),
            size = 22,
            color = RecapColors.Black,
            modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 24.dp),
        )
    }
}

@Composable
internal fun HoursCard(recap: ReadingRecap) {
    val climb by rememberEntrance(millis = 1200)
    val most = recap.hours.max().coerceAtLeast(1)
    val peak = recap.hours.indexOf(recap.hours.max())
    val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    CardContent {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            Label(stringResource(MR.strings.recap_hours_title), 22, Color.White)
            Display(LocalTime.of(peak, 0).format(time), 84, RecapColors.Lime, Modifier.padding(top = 8.dp))
            Canvas(modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 24.dp)) {
                val slot = size.width / 24
                recap.hours.forEachIndexed { hour, count ->
                    // Hours without reading keep a dot, so the day stays readable
                    val height = maxOf(slot * 0.7f, size.height * count / most * climb)
                    drawRoundRect(
                        color = if (hour == peak) RecapColors.Lime else RecapColors.Violet,
                        topLeft = Offset(hour * slot + slot * 0.15f, size.height - height),
                        size = Size(slot * 0.7f, height),
                        cornerRadius = CornerRadius(slot * 0.35f),
                    )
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
    val rowHeight = (520 / moments.size).coerceIn(42, 92)
    CardContent {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            Display(
                text = stringResource(MR.strings.recap_machine),
                size = 48,
                color = RecapColors.Black,
                modifier = Modifier.height(100.dp),
                maxLines = 2,
            )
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
                        .padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val pattern = if (period == RecapPeriod.MONTH) "d MMM" else "MMM"
                    Label(
                        text = moment.start.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault())),
                        size = 16,
                        color = RecapColors.Violet,
                        modifier = Modifier.width(60.dp),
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
                        if (rowHeight >= 56) {
                            Label(chaptersText(moment.chapters), 14, RecapColors.Black, weight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PlaceCard(recap: ReadingRecap) {
    val drift by rememberDrift(5000)
    val entrance by rememberEntrance(millis = 1100)
    CardContent {
        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Label(stringResource(MR.strings.recap_place), 20, RecapColors.Black)
            Display(
                text = stringResource(recap.place.title),
                size = 50,
                color = RecapColors.Black,
                modifier = Modifier.padding(top = 8.dp).height(110.dp),
                maxLines = 2,
            )
        }
        // The view from a window there, at the time they read
        Canvas(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .width(310.dp)
                .height(440.dp)
                .clip(RoundedCornerShape(topStart = 155.dp, topEnd = 155.dp)),
        ) {
            drawRect(if (recap.readingTime == ReadingTime.NIGHT) RecapColors.Black else RecapColors.Orange)
            val sun = Offset(size.width * (0.5f + 0.06f * drift), size.height * (0.75f - 0.4f * entrance))
            sky(recap.readingTime, sun, 64.dp.toPx())
            fun hill(at: Float, radius: Float, up: Float, color: Color) =
                drawCircle(
                    color,
                    size.width * radius,
                    Offset(size.width * at, size.height * (1f + radius * 0.35f - up)),
                )
            hill(0.1f + 0.02f * drift, 0.55f, 0.16f, RecapColors.Violet)
            hill(0.95f - 0.02f * drift, 0.5f, 0.12f, RecapColors.Lime)
        }
        CharacterDisc(
            character = Character.FOREST,
            color = RecapColors.Cream,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 36.dp).size(190.dp),
        )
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
    CardContent {
        Display(
            text = stringResource(MR.strings.recap_book),
            size = 48,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 24.dp).height(100.dp),
            maxLines = 2,
        )
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = 40.dp)
                .size(width = 290.dp, height = 420.dp)
                .graphicsLayer {
                    rotationZ = -14f * (1f - entrance) - 3f
                    translationY = (1f - entrance) * 500.dp.toPx()
                }
                .clip(RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp))
                .background(RecapColors.Cream),
        ) {
            Box(Modifier.width(20.dp).fillMaxHeight().background(RecapColors.Orange))
            Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
                Display(title, 46, RecapColors.Black, Modifier.height(140.dp), maxLines = 3)
                Label(
                    pluralStringResource(MR.plurals.recap_book_chapters, recap.chapters, formatted(recap.chapters)),
                    15,
                    RecapColors.Black,
                    weight = FontWeight.Medium,
                )
                Canvas(Modifier.fillMaxWidth().weight(1f).padding(vertical = 12.dp)) {
                    val radius = size.minDimension / 2
                    drawCircle(RecapColors.Pink, radius)
                    sky(recap.readingTime, center, radius * 0.55f)
                }
                Label(stringResource(MR.strings.recap_starring), 13, RecapColors.Black, weight = FontWeight.Medium)
                Label(
                    recap.topSeries.first().title,
                    17,
                    RecapColors.Black,
                    weight = FontWeight.ExtraBold,
                    maxLines = 2,
                )
            }
        }
    }
}

@Composable
internal fun TwinCard(onTwin: () -> Unit) {
    val drift by rememberDrift(2400)
    val entrance by rememberEntrance(millis = 900)
    CardContent {
        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Display(
                text = stringResource(MR.strings.recap_twin),
                size = 56,
                color = RecapColors.Black,
                modifier = Modifier.height(170.dp),
                maxLines = 3,
            )
            Label(stringResource(MR.strings.recap_twin_text), 18, RecapColors.Black, Modifier.padding(top = 8.dp))
        }
        Row(
            modifier = Modifier.align(Alignment.Center).offset(y = 40.dp),
            horizontalArrangement = Arrangement.spacedBy((-24).dp),
        ) {
            CharacterDisc(
                Character.FOX,
                RecapColors.Violet,
                Modifier.size(196.dp).graphicsLayer {
                    translationX = -(1f - entrance) * 200.dp.toPx()
                    rotationZ = 3f * drift
                },
            )
            CharacterDisc(
                Character.TEAL,
                RecapColors.Pink,
                Modifier.size(196.dp).graphicsLayer {
                    translationX = (1f - entrance) * 200.dp.toPx()
                    rotationZ = -3f * drift
                },
            )
        }
        PillButton(
            text = stringResource(MR.strings.recap_twin_meet),
            background = Color.White,
            onClick = onTwin,
            icon = MaterialSymbols.Rounded.KeyboardArrowRight,
            modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 24.dp),
        )
    }
}

@Composable
internal fun ReceiptCard(period: RecapPeriod, recap: ReadingRecap) {
    val entrance by rememberEntrance(millis = 1400)
    CardContent {
        Paper(
            modifier = Modifier.align(Alignment.TopCenter).width(320.dp).graphicsLayer {
                // Comes out of the top as from a till
                translationY = -(1f - entrance) * size.height
            },
        ) {
            Display(stringResource(MR.strings.recap_receipt), 40, RecapColors.Black)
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
