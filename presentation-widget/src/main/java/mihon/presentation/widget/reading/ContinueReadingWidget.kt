package mihon.presentation.widget.reading

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.presentation.widget.R
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols

/** The last manga read, and a button for its next chapter. */
@SuppressLint("RestrictedApi")
class ContinueReadingWidget : ReadingWidget<ContinueReadingWidget.Data>() {

    /** @param chapter none once everything is read, and the manga opens instead. */
    data class Reading(val mangaId: Long, val chapterId: Long?, val title: String, val chapter: String?)

    data class Data(val reading: Reading?, val cover: Bitmap?)

    override suspend fun load(context: Context, source: ReadingSource): Data {
        val last = source.historyRepository.getLastHistory() ?: return Data(null, null)
        val next = source.getNextChapters.await(last.mangaId, last.chapterId, onlyUnread = false).firstOrNull()
        val chapter = next?.let {
            if (it.chapterNumber >= 0) {
                context.stringResource(MR.strings.display_mode_chapter, NUMBER.format(it.chapterNumber))
            } else {
                it.name
            }
        }
        return Data(Reading(last.mangaId, next?.id, last.title, chapter), cover(context, last.coverData))
    }

    @Composable
    override fun Content(data: Data, layout: WidgetLayout, modifier: GlanceModifier) {
        val context = LocalContext.current
        val reading = data.reading
        val intent = when {
            reading == null -> openApp(context)
            reading.chapterId == null -> openManga(context, reading.mangaId)
            else -> openChapter(context, reading.mangaId, reading.chapterId)
        }
        val container = modifier.background(R.color.widget_ink).clickable(actionStartActivity(intent))
        when {
            reading == null -> Empty(container, showButton = layout != WidgetLayout.TINY)
            layout == WidgetLayout.WIDE -> Wide(reading, data.cover, container)
            else -> Small(reading, data.cover, container, showButton = layout != WidgetLayout.TINY)
        }
    }

    @Composable
    private fun Small(reading: Reading, cover: Bitmap?, modifier: GlanceModifier, showButton: Boolean) {
        Box(modifier = modifier, contentAlignment = Alignment.BottomStart) {
            Cover(cover, GlanceModifier.fillMaxSize())
            Box(
                modifier = GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_scrim)),
                contentAlignment = Alignment.BottomStart,
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Titles(reading, GlanceModifier.defaultWeight(), 14)
                    if (showButton) {
                        Spacer(GlanceModifier.width(8.dp))
                        PlayButton(40)
                    }
                }
            }
        }
    }

    @Composable
    private fun Wide(reading: Reading, cover: Bitmap?, modifier: GlanceModifier) {
        Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
            Cover(cover, GlanceModifier.width(100.dp).fillMaxHeight())
            Column(modifier = GlanceModifier.defaultWeight().padding(start = 14.dp)) {
                Text(
                    text = LocalContext.current.stringResource(MR.strings.widget_continue),
                    style = TextStyle(color = ColorProvider(R.color.widget_paper_faded), fontSize = 12.sp),
                    maxLines = 1,
                )
                Spacer(GlanceModifier.height(2.dp))
                Titles(reading, GlanceModifier, 18)
            }
            Box(modifier = GlanceModifier.padding(horizontal = 14.dp)) { PlayButton(52) }
        }
    }

    @Composable
    private fun Titles(reading: Reading, modifier: GlanceModifier, size: Int) {
        Column(modifier = modifier) {
            Text(
                text = reading.title,
                style = TextStyle(
                    color = ColorProvider(R.color.widget_paper),
                    fontSize = size.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 2,
            )
            Text(
                text = reading.chapter ?: LocalContext.current.stringResource(MR.strings.widget_up_to_date),
                style = TextStyle(
                    color = ColorProvider(R.color.widget_yellow),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }
    }

    @Composable
    private fun PlayButton(size: Int) {
        Image(
            provider = ImageProvider(R.drawable.widget_play),
            contentDescription = LocalContext.current.stringResource(MR.strings.widget_continue),
            modifier = GlanceModifier.size(size.dp),
        )
    }

    @Composable
    private fun Empty(modifier: GlanceModifier, showButton: Boolean) {
        Column(modifier = modifier.padding(14.dp), verticalAlignment = Alignment.Bottom) {
            if (showButton) PlayButton(40)
            Spacer(GlanceModifier.defaultWeight())
            Text(
                text = LocalContext.current.stringResource(MR.strings.widget_continue_empty),
                style = TextStyle(
                    color = ColorProvider(R.color.widget_paper),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 3,
            )
        }
    }

    private companion object {
        val NUMBER = DecimalFormat("#.###", DecimalFormatSymbols().apply { decimalSeparator = '.' })
    }
}

@Composable
internal fun Cover(cover: Bitmap?, modifier: GlanceModifier) {
    Image(
        provider = if (cover != null) ImageProvider(cover) else ImageProvider(R.drawable.appwidget_cover_error),
        contentDescription = null,
        modifier = modifier,
        contentScale = ContentScale.Crop,
    )
}

class ContinueReadingWidgetReceiver : ReadingWidgetReceiver() {
    override val glanceAppWidget = ContinueReadingWidget()
}
