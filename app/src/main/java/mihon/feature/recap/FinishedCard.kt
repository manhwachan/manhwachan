package mihon.feature.recap

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import eu.kanade.tachiyomi.R
import kotlinx.coroutines.launch
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Share
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlin.time.toJavaInstant
import tachiyomi.domain.manga.model.MangaCover as Cover

/** @property days from the first chapter to the last, counting both. */
@Immutable
data class FinishedManga(
    val title: String,
    val cover: Cover,
    val chapters: Int,
    val duration: Duration,
    val days: Int,
)

/** @param reads when chapters were read and for how many milliseconds, for those that are known. */
fun finishedManga(
    title: String,
    cover: Cover,
    chapters: Int,
    reads: List<Pair<Instant, Long>>,
    today: LocalDate,
    zone: ZoneId,
): FinishedManga {
    val first = reads.minOfOrNull { it.first }?.toJavaInstant()?.atZone(zone)?.toLocalDate() ?: today
    return FinishedManga(
        title = title,
        cover = cover,
        chapters = chapters,
        duration = reads.sumOf { it.second }.milliseconds,
        days = ChronoUnit.DAYS.between(first, today).toInt().coerceAtLeast(0) + 1,
    )
}

/** Fills the screen once the last chapter of a manga that has ended was read. */
@Composable
fun FinishedDialog(finished: FinishedManga, onShare: (ImageBitmap) -> Unit, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize().background(RecapColors.Black)) {
            val scale = minOf(constraints.maxWidth / 390f, constraints.maxHeight / 780f)
            CompositionLocalProvider(LocalDensity provides Density(scale, fontScale = 1f)) {
                Column(
                    modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .width(342.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .drawWithContent {
                                layer.record { this@drawWithContent.drawContent() }
                                drawLayer(layer)
                            }
                            .background(RecapColors.Violet),
                    ) {
                        Finished(finished)
                    }
                    PillButton(
                        text = stringResource(MR.strings.action_share),
                        background = RecapColors.Lime,
                        onClick = { scope.launch { onShare(layer.toImageBitmap()) } },
                        icon = MaterialSymbols.Rounded.Share,
                        modifier = Modifier.padding(top = 20.dp),
                        iconFirst = true,
                    )
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .height(48.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onClose)
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Label(stringResource(MR.strings.action_close), 16, Color.White)
                    }
                }
            }
        }
    }
}

@Composable
internal fun Finished(finished: FinishedManga) {
    val entrance = rememberEntrance(millis = 1000)
    Rays(at = 0.45f)
    Column(modifier = Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CutText(stringResource(MR.strings.finished_title), 92.dp, Color.White)
        Label(stringResource(MR.strings.finished_text), 17, Color.White, Modifier.padding(top = 8.dp))
        Box(modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 14.dp), Alignment.Center) {
            Print(finished.cover, -5f, Modifier.fillMaxHeight(0.96f).padding(end = 40.dp)) { entrance.value }
            Art(
                R.drawable.recap_sunny,
                Modifier.align(Alignment.BottomEnd).fillMaxHeight(0.55f).graphicsLayer {
                    translationY = (1f - entrance.value) * 200.dp.toPx()
                },
            )
        }
        Label(
            text = finished.title,
            size = 24,
            color = Color.White,
            modifier = Modifier.padding(bottom = 12.dp),
            weight = FontWeight.ExtraBold,
            maxLines = 2,
            align = TextAlign.Center,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Number(formatted(finished.chapters), stringResource(MR.strings.recap_chapters), Modifier.weight(1f))
            Number(formatted(finished.days), stringResource(MR.strings.finished_days), Modifier.weight(1f))
            Number(finished.duration.text(), stringResource(MR.strings.recap_time), Modifier.weight(1.4f))
        }
        Label(stringResource(MR.strings.app_name), 13, Color.White, Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun Number(value: String, name: String, modifier: Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Display(value, 30, RecapColors.Lime, Modifier.height(34.dp))
        Label(name, 13, Color.White)
    }
}
