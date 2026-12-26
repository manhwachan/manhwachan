package mihon.presentation.widget.reading

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.fillMaxSize
import androidx.glance.unit.ColorProvider
import coil3.annotation.ExperimentalCoilApi
import coil3.asDrawable
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.size.Scale
import eu.kanade.tachiyomi.util.system.dpToPx
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import mihon.core.metro.metroGraph
import mihon.presentation.widget.di.PresentationWidgetGraph
import tachiyomi.core.common.Constants
import tachiyomi.domain.manga.model.MangaCover
import tachiyomi.presentation.widget.R
import tachiyomi.presentation.widget.WidgetManager
import tachiyomi.presentation.widget.components.LockedWidget
import tachiyomi.presentation.widget.util.appWidgetBackgroundRadius
import kotlin.math.ceil

enum class WidgetLayout { TINY, SMALL, WIDE }

/** A widget about what the user reads, as a square or wide. */
abstract class ReadingWidget<T : Any> : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(setOf(TINY, SMALL, WIDE, WIDE_TALL))

    protected abstract suspend fun load(context: Context, source: ReadingSource): T

    @Composable
    abstract fun Content(data: T, layout: WidgetLayout, modifier: GlanceModifier)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val source = context.metroGraph<PresentationWidgetGraph>().readingSource
        val isLocked = source.securityPreferences.useAuthenticator.get()
        val first = if (isLocked) null else load(context, source)

        provideContent {
            val modifier = GlanceModifier
                .fillMaxSize()
                .appWidgetBackground()
                .appWidgetBackgroundRadius()
            if (first == null) {
                LockedWidget(
                    foreground = ColorProvider(R.color.widget_paper),
                    modifier = modifier.background(R.color.widget_ink),
                )
                return@provideContent
            }
            val changes = remember {
                source.getHistory.subscribe("")
                    .map { history -> history.firstOrNull()?.let { it.chapterId to it.readAt } }
                    .distinctUntilChanged()
                    .map { load(context, source) }
            }
            val data by changes.collectAsState(initial = first)
            Content(data, layoutFor(LocalSize.current), modifier)
        }
    }

    @OptIn(ExperimentalCoilApi::class)
    protected suspend fun cover(context: Context, cover: MangaCover, tilt: Float): Bitmap? = withContext(
        Dispatchers.Default,
    ) {
        val request = ImageRequest.Builder(context)
            .data(cover)
            .memoryCachePolicy(CachePolicy.DISABLED)
            .allowHardware(false)
            .precision(Precision.EXACT)
            .size(COVER_WIDTH.dpToPx, COVER_HEIGHT.dpToPx)
            .scale(Scale.FILL)
            .build()
        context.imageLoader.execute(request).image?.asDrawable(context.resources)?.toBitmap()?.let { framed(it, tilt) }
    }

    companion object {
        fun isLow(size: DpSize) = size.height < SMALL.height

        fun layoutFor(size: DpSize) = when {
            size.width >= WIDE.width -> WidgetLayout.WIDE
            size.width >= SMALL.width && size.height >= SMALL.height -> WidgetLayout.SMALL
            else -> WidgetLayout.TINY
        }

        /** The cover as a print with a white edge, lying a little askew. */
        fun framed(cover: Bitmap, tilt: Float): Bitmap {
            val edge = cover.width * 0.045f
            val width = cover.width + edge * 2
            val height = cover.height + edge * 2
            val matrix = Matrix().apply { setRotate(tilt) }
            val bounds = RectF(0f, 0f, width, height).also(matrix::mapRect)
            matrix.postTranslate(-bounds.left, -bounds.top)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { color = Color.WHITE }
            return createBitmap(ceil(bounds.width()).toInt(), ceil(bounds.height()).toInt()).applyCanvas {
                concat(matrix)
                drawRoundRect(0f, 0f, width, height, edge, edge, paint)
                drawBitmap(cover, edge, edge, paint)
            }
        }

        private val TINY = DpSize(110.dp, 110.dp)
        private val SMALL = DpSize(140.dp, 140.dp)
        private val WIDE = DpSize(230.dp, 110.dp)
        private val WIDE_TALL = DpSize(230.dp, 140.dp)

        // Launchers refuse widgets with too many pixels in them, and every layout carries its own copy
        private const val COVER_WIDTH = 120
        private const val COVER_HEIGHT = 180
    }
}

abstract class ReadingWidgetReceiver : GlanceAppWidgetReceiver() {
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetManager.onWidgetEnabled(glanceAppWidget)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetManager.onWidgetDisabled(glanceAppWidget)
    }
}

internal fun openApp(context: Context) = Intent(context, Class.forName(Constants.MAIN_ACTIVITY))
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

internal fun openManga(context: Context, mangaId: Long) = openApp(context)
    .setAction(Constants.SHORTCUT_MANGA)
    .putExtra(Constants.MANGA_EXTRA, mangaId)
    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
    // Extras alone don't tell two pending intents apart
    .addCategory(mangaId.toString())

internal fun openChapter(context: Context, mangaId: Long, chapterId: Long) =
    Intent(context, Class.forName(Constants.READER_ACTIVITY))
        .putExtra(Constants.MANGA_EXTRA, mangaId)
        .putExtra(Constants.CHAPTER_EXTRA, chapterId)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        .addCategory("$mangaId-$chapterId")
