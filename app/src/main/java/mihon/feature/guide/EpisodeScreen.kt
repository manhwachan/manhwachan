package mihon.feature.guide

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.R
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A short episode of a made-up manhwa, to read before anything is set up.
 *
 * @param first whether it's the first thing the app shows, with the setup after it.
 */
class EpisodeScreen(private val first: Boolean = false) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val window = LocalActivity.current?.window
        DisposableEffect(window) {
            // The episode is dark at the top, whatever the theme is
            val bars = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
            val before = bars?.isAppearanceLightStatusBars
            bars?.isAppearanceLightStatusBars = false
            onDispose { if (before != null) bars.isAppearanceLightStatusBars = before }
        }
        Episode(first = first, onDone = { navigator.pop() })
    }
}

private class Part(val image: Int, val height: Int)

private const val PART_WIDTH = 800

private val Parts = listOf(
    Part(R.drawable.episode_1, 1500),
    Part(R.drawable.episode_2, 1500),
    Part(R.drawable.episode_3, 1500),
    Part(R.drawable.episode_4, 1500),
    Part(R.drawable.episode_5, 1500),
    Part(R.drawable.episode_6, 1500),
    Part(R.drawable.episode_7, 1500),
    Part(R.drawable.episode_8, 1400),
)

private val Night = Color(0xFF0C0B10)
private val Paper = Color(0xFFF6F1E4)

@Composable
internal fun Episode(first: Boolean, onDone: () -> Unit) {
    val list = rememberLazyListState()
    val atEnd by remember { derivedStateOf { !list.canScrollForward && list.canScrollBackward } }
    Box(Modifier.fillMaxSize().background(Night), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            itemsIndexed(Parts) { index, part ->
                AsyncImage(
                    model = part.image,
                    contentDescription = if (index == 0) stringResource(MR.strings.episode_description) else null,
                    // The parts have to touch, also where their height isn't a whole number of pixels
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .aspectRatio(PART_WIDTH / part.height.toFloat()),
                )
            }
            item {
                Button(
                    onClick = onDone,
                    colors = ButtonDefaults.buttonColors(containerColor = Paper, contentColor = Night),
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 32.dp)
                        .widthIn(max = 400.dp)
                        .fillMaxWidth(),
                ) {
                    Text(stringResource(if (first) MR.strings.episode_start else MR.strings.action_close))
                }
            }
        }
        AnimatedVisibility(
            visible = !atEnd,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomEnd).safeDrawingPadding().padding(16.dp),
        ) {
            Button(
                onClick = onDone,
                colors = ButtonDefaults.buttonColors(containerColor = Night, contentColor = Paper),
            ) {
                Text(stringResource(if (first) MR.strings.onboarding_action_skip else MR.strings.action_close))
            }
        }
    }
}
