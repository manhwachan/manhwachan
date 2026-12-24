package mihon.feature.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.util.system.toast
import mihon.presentation.widget.reading.ContinueReadingWidgetReceiver
import mihon.presentation.widget.reading.NextUpWidgetReceiver
import mihon.presentation.widget.reading.StreakWidgetReceiver
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.plus
import tachiyomi.presentation.widget.R
import tachiyomi.presentation.widget.UpdatesGridGlanceReceiver

/** Shows the home screen widgets and adds them. */
class WidgetsScreen : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val manager = remember { AppWidgetManager.getInstance(context) }
        val canAdd = remember { manager.isRequestPinAppWidgetSupported }

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(MR.strings.widgets),
                    navigateUp = navigator::pop,
                    scrollBehavior = it,
                )
            },
        ) { contentPadding ->
            LazyColumn(
                contentPadding = contentPadding + PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    InfoText(if (canAdd) MR.strings.widgets_info else MR.strings.widgets_manual)
                    InfoText(MR.strings.widgets_locked, Modifier.padding(top = 8.dp))
                }
                items(HomeWidget.entries) { widget ->
                    WidgetCard(
                        widget = widget,
                        canAdd = canAdd,
                        onAdd = {
                            val isAsking = manager.requestPinAppWidget(
                                ComponentName(context, widget.receiver),
                                null,
                                null,
                            )
                            if (!isAsking) context.toast(MR.strings.widgets_manual)
                        },
                    )
                }
            }
        }
    }

    @Composable
    private fun WidgetCard(widget: HomeWidget, canAdd: Boolean, onAdd: () -> Unit) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Image(
                    painter = painterResource(widget.preview),
                    contentDescription = null,
                    modifier = Modifier.height(140.dp),
                )
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(widget.title), style = MaterialTheme.typography.titleMedium)
                    InfoText(widget.description)
                }
                if (canAdd) {
                    Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(MR.strings.widget_add))
                    }
                }
            }
        }
    }

    @Composable
    private fun InfoText(text: StringResource, modifier: Modifier = Modifier) {
        Text(
            text = stringResource(text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier,
        )
    }
}

private enum class HomeWidget(
    val receiver: Class<*>,
    val title: StringResource,
    val description: StringResource,
    @param:DrawableRes val preview: Int,
) {
    CONTINUE(
        ContinueReadingWidgetReceiver::class.java,
        MR.strings.widget_continue,
        MR.strings.widget_continue_description,
        R.drawable.widget_continue_preview,
    ),
    NEXT(
        NextUpWidgetReceiver::class.java,
        MR.strings.widget_next,
        MR.strings.widget_next_description,
        R.drawable.widget_next_preview,
    ),
    STREAK(
        StreakWidgetReceiver::class.java,
        MR.strings.widget_streak,
        MR.strings.widget_streak_description,
        R.drawable.widget_streak_preview,
    ),
    UPDATES(
        UpdatesGridGlanceReceiver::class.java,
        MR.strings.label_recent_updates,
        MR.strings.appwidget_updates_description,
        R.drawable.updates_grid_widget_preview,
    ),
}
