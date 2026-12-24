package mihon.presentation.widget.reading

import android.annotation.SuppressLint
import android.content.Context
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
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.presentation.widget.R
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.toJavaInstant
import java.time.format.TextStyle as DayStyle

/** How many days in a row something was read, and how much this week. */
@SuppressLint("RestrictedApi")
class StreakWidget : ReadingWidget<StreakWidget.Data>() {

    /** @param week chapters read on each of the last 7 days, today last. */
    data class Data(val streak: Int, val week: List<Int>, val today: LocalDate)

    override suspend fun load(context: Context, source: ReadingSource): Data {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val dates = source.historyRepository.getReadSince(Clock.System.now() - 400.days)
            .map { it.readAt.toJavaInstant().atZone(zone).toLocalDate() }
        return Data(ReadingWidgetData.streak(dates.toSet(), today), ReadingWidgetData.week(dates, today), today)
    }

    @Composable
    override fun Content(data: Data, layout: WidgetLayout, modifier: GlanceModifier) {
        val container = modifier
            .background(R.color.widget_blue)
            .clickable(actionStartActivity(openApp(LocalContext.current)))
            .padding(12.dp)
        if (layout == WidgetLayout.WIDE) {
            Row(modifier = container) {
                Numbers(
                    data = data,
                    modifier = GlanceModifier.defaultWeight().fillMaxHeight(),
                    showDots = false,
                    isTiny = isLow(LocalSize.current),
                )
                Spacer(GlanceModifier.width(12.dp))
                Bars(data, GlanceModifier.fillMaxHeight())
            }
        } else {
            Numbers(data, container, showDots = layout == WidgetLayout.SMALL, isTiny = layout == WidgetLayout.TINY)
        }
    }

    @Composable
    private fun Numbers(data: Data, modifier: GlanceModifier, showDots: Boolean, isTiny: Boolean = false) {
        val context = LocalContext.current
        Column(modifier = modifier) {
            Text(
                text = data.streak.toString(),
                style = TextStyle(
                    color = ColorProvider(R.color.widget_paper),
                    fontSize = if (isTiny) 34.sp else 46.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Text(
                text = if (data.streak == 0) {
                    context.stringResource(MR.strings.widget_streak_empty)
                } else {
                    context.pluralStringResource(MR.plurals.widget_streak_days, data.streak)
                },
                style = TextStyle(
                    color = ColorProvider(R.color.widget_paper),
                    fontSize = if (isTiny) 13.sp else 14.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 2,
            )
            Spacer(GlanceModifier.defaultWeight())
            if (showDots) {
                Row {
                    data.week.forEach { chapters ->
                        val dot = if (chapters > 0) R.drawable.widget_dot_on else R.drawable.widget_dot
                        // In a box each, as Glance leaves out what's past the 10th in a row
                        Box(modifier = GlanceModifier.padding(end = 4.dp)) {
                            Image(
                                provider = ImageProvider(dot),
                                contentDescription = null,
                                modifier = GlanceModifier.size(12.dp),
                            )
                        }
                    }
                }
            } else if (!isTiny) {
                val chapters = data.week.sum()
                Text(
                    text = context.pluralStringResource(MR.plurals.widget_week_chapters, chapters, chapters),
                    style = TextStyle(color = ColorProvider(R.color.widget_yellow), fontSize = 13.sp),
                    maxLines = 1,
                )
            }
        }
    }

    @Composable
    private fun Bars(data: Data, modifier: GlanceModifier) {
        val most = data.week.max().coerceAtLeast(1)
        Row(modifier = modifier, verticalAlignment = Alignment.Bottom) {
            data.week.forEachIndexed { index, chapters ->
                val day = data.today.minusDays((ReadingWidgetData.WEEK - 1L) - index)
                Column(
                    modifier = GlanceModifier.width(19.dp).fillMaxHeight(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val bar = if (chapters > 0) R.drawable.widget_bar_on else R.drawable.widget_bar
                    Box(
                        modifier = GlanceModifier
                            .width(13.dp)
                            .height((MIN_BAR + (MAX_BAR - MIN_BAR) * chapters / most).dp)
                            .background(ImageProvider(bar)),
                    ) {}
                    Spacer(GlanceModifier.height(4.dp))
                    Text(
                        text = day.dayOfWeek.getDisplayName(DayStyle.NARROW, Locale.getDefault()),
                        style = TextStyle(color = ColorProvider(R.color.widget_paper), fontSize = 11.sp),
                        maxLines = 1,
                    )
                }
            }
        }
    }

    private companion object {
        const val MIN_BAR = 13
        const val MAX_BAR = 62
    }
}

class StreakWidgetReceiver : ReadingWidgetReceiver() {
    override val glanceAppWidget = StreakWidget()
}
