package mihon.presentation.widget.reading

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontStyle
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.widget.R
import tachiyomi.presentation.widget.util.appWidgetInnerRadius
import java.time.LocalDate
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/** Something from the library to read, with a different one every day. */
@SuppressLint("RestrictedApi")
class NextUpWidget : ReadingWidget<NextUpWidget.Data>() {

    data class Data(val day: Long, val mangaId: Long?, val title: String, val cover: Bitmap?)

    override suspend fun load(context: Context, source: ReadingSource): Data {
        val day = LocalDate.now().toEpochDay()
        val manga = ReadingWidgetData.suggestion(
            library = source.getLibraryManga.await(),
            reading = source.historyRepository.getLastHistory()?.mangaId,
            day = day,
            leftBefore = Clock.System.now() - 14.days,
        )?.manga ?: return Data(day, null, "", null)
        return Data(day, manga.id, manga.title, cover(context, manga.asMangaCover()))
    }

    @Composable
    override fun Content(data: Data, layout: WidgetLayout, modifier: GlanceModifier) {
        val context = LocalContext.current
        val color = COLORS[Math.floorMod(data.day, COLORS.size)]
        val intent = data.mangaId?.let { openManga(context, it) } ?: openApp(context)
        val container = modifier.background(color).clickable(actionStartActivity(intent)).padding(12.dp)
        if (data.mangaId == null) {
            Bubble(context.stringResource(MR.strings.widget_next_empty), 14, container)
            return
        }
        val line = context.stringResource(LINES[Math.floorMod(data.day, LINES.size)])
        when (layout) {
            WidgetLayout.WIDE -> Row(modifier = container, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
                    Bubble(line, 17, GlanceModifier.fillMaxWidth().defaultWeight())
                    Spacer(GlanceModifier.height(6.dp))
                    Title(data.title, 15, GlanceModifier.fillMaxWidth())
                }
                Spacer(GlanceModifier.width(12.dp))
                Cover(data.cover, GlanceModifier.width(84.dp).fillMaxHeight().appWidgetInnerRadius())
            }
            WidgetLayout.SMALL -> Column(modifier = container) {
                Bubble(line, 13, GlanceModifier.fillMaxWidth().defaultWeight())
                Spacer(GlanceModifier.height(4.dp))
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Cover(data.cover, GlanceModifier.size(36.dp, 52.dp).appWidgetInnerRadius())
                    Spacer(GlanceModifier.width(8.dp))
                    Title(data.title, 13, GlanceModifier.defaultWeight())
                }
            }
            WidgetLayout.TINY -> Column(modifier = container) {
                Cover(data.cover, GlanceModifier.fillMaxWidth().defaultWeight().appWidgetInnerRadius())
                Spacer(GlanceModifier.height(6.dp))
                Title(data.title, 13, GlanceModifier.fillMaxWidth())
            }
        }
    }

    @Composable
    private fun Bubble(text: String, size: Int, modifier: GlanceModifier) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .background(ImageProvider(R.drawable.widget_bubble))
                    // More at the bottom, where the tail is
                    .padding(start = 10.dp, top = 4.dp, end = 10.dp, bottom = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = text.uppercase(),
                    style = TextStyle(
                        color = ColorProvider(R.color.widget_ink),
                        fontSize = size.sp,
                        fontWeight = FontWeight.Bold,
                        fontStyle = FontStyle.Italic,
                        textAlign = TextAlign.Center,
                    ),
                    maxLines = 2,
                )
            }
        }
    }

    @Composable
    private fun Title(title: String, size: Int, modifier: GlanceModifier) {
        Text(
            text = title,
            style = TextStyle(
                color = ColorProvider(R.color.widget_ink),
                fontSize = size.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 2,
            modifier = modifier,
        )
    }

    private companion object {
        val COLORS = listOf(
            R.color.widget_yellow,
            R.color.widget_cyan,
            R.color.widget_green,
            R.color.widget_pink,
            R.color.widget_orange,
        )
        val LINES = listOf(
            MR.strings.widget_next_line_1,
            MR.strings.widget_next_line_2,
            MR.strings.widget_next_line_3,
            MR.strings.widget_next_line_4,
        )
    }
}

class NextUpWidgetReceiver : ReadingWidgetReceiver() {
    override val glanceAppWidget = NextUpWidget()
}
