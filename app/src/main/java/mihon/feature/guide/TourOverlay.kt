package mihon.feature.guide

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.LocalAppLayout
import eu.kanade.tachiyomi.ui.home.name
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** Where the spots are now. While pages change, the same button is there twice for a moment. */
private val spots = mutableStateMapOf<TourSpot, Pair<Any, Rect>>()

/** Lets the tour point at this. */
@Composable
fun Modifier.tourSpot(spot: TourSpot): Modifier {
    val owner = remember { Any() }
    DisposableEffect(spot) {
        onDispose { if (spots[spot]?.first === owner) spots.remove(spot) }
    }
    return onGloballyPositioned { spots[spot] = owner to it.boundsInWindow() }
}

/** Darkens the page except for what the tour is at, and says what that is. */
@Composable
internal fun TourOverlay(
    state: Tour.State,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onFinish: () -> Unit,
    onAddSources: () -> Unit,
) {
    val stop = state.stop
    var origin by remember { mutableStateOf(Offset.Zero) }
    val rect = stop.spot?.let { spots[it]?.second }?.takeIf { !it.isEmpty }?.translate(-origin)

    BackHandler { if (state.number > 0) onBack() else onFinish() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInWindow() }
            // Nothing below can be tapped by accident
            .pointerInput(Unit) {
                awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
            },
    ) {
        val ring = MaterialTheme.colorScheme.primary
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            drawRect(Color.Black.copy(alpha = 0.72f))
            if (rect != null) {
                val hole = rect.inflate(4.dp.toPx())
                val radius = CornerRadius(16.dp.toPx())
                drawRoundRect(Color.Black, hole.topLeft, hole.size, radius, blendMode = BlendMode.Clear)
                drawRoundRect(ring, hole.topLeft, hole.size, radius, Stroke(3.dp.toPx()))
            }
        }
        val isAtTop = rect != null && rect.center.y < constraints.maxHeight / 2f
        val gap = with(LocalDensity.current) {
            when {
                rect == null -> 0.dp
                isAtTop -> rect.bottom.toDp()
                else -> (constraints.maxHeight - rect.top).toDp()
            }
        }.coerceAtLeast(0.dp)
        TourCard(
            state = state,
            onNext = onNext,
            onBack = onBack,
            onFinish = onFinish,
            onAddSources = onAddSources,
            modifier = Modifier
                .align(
                    when {
                        rect == null -> Alignment.Center
                        isAtTop -> Alignment.TopCenter
                        else -> Alignment.BottomCenter
                    },
                )
                .padding(top = if (isAtTop) gap else 0.dp, bottom = if (rect != null && !isAtTop) gap else 0.dp)
                .then(if (rect == null) Modifier.safeDrawingPadding() else Modifier)
                .padding(16.dp),
        )
    }
}

@Composable
private fun TourCard(
    state: Tour.State,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onFinish: () -> Unit,
    onAddSources: () -> Unit,
    modifier: Modifier,
) {
    val stop = state.stop
    Surface(
        modifier = modifier.widthIn(max = 420.dp).fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(start = 24.dp, top = 20.dp, end = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(end = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(MR.strings.tour_progress, state.number + 1, state.stops.size),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = stop.titleText(),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(stringResource(stop.text), style = MaterialTheme.typography.bodyLarge)
            }
            if (stop.isAboutSources) {
                FilledTonalButton(onClick = onAddSources, modifier = Modifier.fillMaxWidth().padding(end = 8.dp)) {
                    Text(stringResource(MR.strings.import_extensions))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!state.isLast) {
                    TextButton(onClick = onFinish) { Text(stringResource(MR.strings.onboarding_action_skip)) }
                }
                Spacer(Modifier.weight(1f))
                if (state.number > 0) {
                    TextButton(onClick = onBack) { Text(stringResource(MR.strings.tour_back)) }
                }
                Button(onClick = onNext, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text(
                        stringResource(
                            if (state.isLast) MR.strings.tour_finish else MR.strings.onboarding_action_next,
                        ),
                    )
                }
            }
        }
    }
}

/** Pages are called what the layout calls them. */
@Composable
private fun TourStop.titleText(): String {
    val page = (spot as? TourSpot.Page)?.page ?: return stringResource(title)
    return stringResource(page.name(LocalAppLayout.current.names) ?: title)
}
