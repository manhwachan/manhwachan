package mihon.presentation.widget.reading

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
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
        val last = source.getHistory.awaitLastPublic() ?: return Data(null, null)
        val next = source.getNextChapters.await(last.mangaId, last.chapterId, onlyUnread = false).firstOrNull()
        val chapter = next?.let {
            if (it.chapterNumber >= 0) {
                context.stringResource(MR.strings.display_mode_chapter, NUMBER.format(it.chapterNumber))
            } else {
                it.name
            }
        }
        return Data(Reading(last.mangaId, next?.id, last.title, chapter), cover(context, last.coverData, -5f))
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
        val container = modifier.background(R.color.widget_tomato).clickable(actionStartActivity(intent))
        when {
            reading == null -> Empty(container, showButton = layout != WidgetLayout.TINY)
            layout == WidgetLayout.WIDE -> Wide(reading, data.cover, container)
            else -> Small(reading, data.cover, container, isTiny = layout == WidgetLayout.TINY)
        }
    }

    @Composable
    private fun Small(reading: Reading, cover: Bitmap?, modifier: GlanceModifier, isTiny: Boolean) {
        Box(modifier = modifier.padding(10.dp)) {
            if (cover != null) {
                Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                    Cover(cover, reading.title, GlanceModifier.fillMaxHeight())
                }
            } else {
                // Without a cover nothing else says what it is
                Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.TopStart) {
                    Title(reading.title, 15, GlanceModifier.padding(end = 40.dp))
                }
            }
            Box(
                modifier = GlanceModifier.fillMaxSize(),
                contentAlignment = if (isTiny) Alignment.BottomEnd else Alignment.TopEnd,
            ) {
                PlayButton(if (isTiny) 36 else 40)
            }
            if (!isTiny) {
                Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.BottomEnd) {
                    Chapter(reading)
                }
            }
        }
    }

    @Composable
    private fun Wide(reading: Reading, cover: Bitmap?, modifier: GlanceModifier) {
        val isLow = isLow(LocalSize.current)
        Row(
            modifier = modifier.padding(start = 12.dp, top = 10.dp, end = 14.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Cover(cover, null, GlanceModifier.width(if (isLow) 68.dp else 96.dp).fillMaxHeight())
            Spacer(GlanceModifier.width(12.dp))
            Column(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
                Title(reading.title, if (isLow) 16 else 19, GlanceModifier)
                Spacer(GlanceModifier.height(6.dp))
                Chapter(reading)
                if (!isLow) {
                    Spacer(GlanceModifier.defaultWeight())
                    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                        Sticker(R.drawable.widget_sticker_bolt, 38)
                        Spacer(GlanceModifier.defaultWeight())
                        PlayButton(44)
                    }
                }
            }
            if (isLow) {
                Spacer(GlanceModifier.width(8.dp))
                PlayButton(44)
            }
        }
    }

    @Composable
    private fun Title(title: String, size: Int, modifier: GlanceModifier) {
        Text(
            text = title,
            style = TextStyle(
                color = ColorProvider(R.color.widget_paper),
                fontSize = size.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 2,
            modifier = modifier,
        )
    }

    @Composable
    private fun Chapter(reading: Reading) {
        Box(
            modifier = GlanceModifier
                .background(ImageProvider(R.drawable.widget_pill))
                .padding(horizontal = 10.dp, vertical = 3.dp),
        ) {
            Text(
                text = reading.chapter ?: LocalContext.current.stringResource(MR.strings.widget_up_to_date),
                style = TextStyle(
                    color = ColorProvider(R.color.widget_ink),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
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
            if (showButton) Sticker(R.drawable.widget_sticker_bolt, 44)
            Spacer(GlanceModifier.defaultWeight())
            Text(
                text = LocalContext.current.stringResource(MR.strings.widget_continue_empty),
                style = TextStyle(
                    color = ColorProvider(R.color.widget_paper),
                    fontSize = 16.sp,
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

/** @param cover already [framed][ReadingWidget.framed]. */
@Composable
internal fun Cover(cover: Bitmap?, title: String?, modifier: GlanceModifier) {
    Image(
        provider = if (cover != null) ImageProvider(cover) else ImageProvider(R.drawable.widget_cover_none),
        contentDescription = title,
        modifier = modifier,
        contentScale = ContentScale.Fit,
    )
}

@Composable
internal fun Sticker(@DrawableRes sticker: Int, size: Int) {
    Image(provider = ImageProvider(sticker), contentDescription = null, modifier = GlanceModifier.size(size.dp))
}

class ContinueReadingWidgetReceiver : ReadingWidgetReceiver() {
    override val glanceAppWidget = ContinueReadingWidget()
}
