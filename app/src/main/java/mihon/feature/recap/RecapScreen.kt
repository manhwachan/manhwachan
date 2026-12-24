package mihon.feature.recap

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.util.system.toShareIntent
import kotlinx.coroutines.launch
import mihon.feature.social.TwinScreen
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** What the cards are drawn for. They are scaled to other screens, so the big type always fits the same way. */
private const val CARD_WIDTH = 390f
private const val CARD_MIN_HEIGHT = 780f

private const val CARD_SECONDS = 7f

/** The cards in the order they are shown, with their background. */
enum class RecapCard(val background: Color) {
    START(RecapColors.Violet),
    INTRO(RecapColors.Cream),
    CHAPTERS(RecapColors.Lime),
    PEAK(RecapColors.Violet),
    QUIZ(RecapColors.Orange),
    SERIES(RecapColors.Pink),
    TRADING(RecapColors.Black),
    GENRES(RecapColors.Violet),
    STATUS(RecapColors.Lime),
    HABIT(RecapColors.Orange),
    HOURS(RecapColors.Black),
    MACHINE(RecapColors.Sky),
    PLACE(RecapColors.Pink),
    BOOK(RecapColors.Violet),
    TWIN(RecapColors.Lime),
    RECEIPT(RecapColors.Orange),
    SHARE(RecapColors.Black),
    EMPTY(RecapColors.Sky),
    ;

    val ink: Color = if (background.luminance() < 0.2f) Color.White else RecapColors.Black

    /** Cards with something to press stay until the reader is done with them. */
    val advances: Boolean
        get() = this !in setOf(START, QUIZ, TRADING, TWIN, SHARE, EMPTY)
}

private fun cardsOf(state: RecapState?): List<RecapCard> = when {
    state == null -> listOf(RecapCard.START)
    state.recap == null -> listOf(RecapCard.START, RecapCard.EMPTY)
    else -> RecapCard.entries.filter {
        when (it) {
            RecapCard.EMPTY -> false
            RecapCard.GENRES -> state.recap.topGenres.isNotEmpty()
            RecapCard.QUIZ -> state.recap.choices.isNotEmpty()
            RecapCard.MACHINE -> state.recap.moments.size > 1
            RecapCard.TWIN -> state.hasTwins
            else -> true
        }
    }
}

class RecapScreen : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val viewModel = metroViewModel<RecapViewModel>()
        val state by viewModel.state.collectAsStateWithLifecycle()

        val cards = remember(state) { cardsOf(state) }
        var index by rememberSaveable { mutableIntStateOf(0) }
        val card = cards.getOrElse(index) { RecapCard.START }
        var isHeld by remember { mutableStateOf(false) }
        val shareLayer = rememberGraphicsLayer()

        fun restart() {
            index = 0
            viewModel.close()
        }

        fun move(by: Int) {
            when (val target = index + by) {
                in 1..cards.lastIndex -> index = target
                0 -> restart()
            }
        }

        LaunchedEffect(state) { if (state != null && index == 0) index = 1 }
        BackHandler(enabled = index > 0, onBack = ::restart)
        SystemBarIcons(dark = card.ink != Color.White)

        val progress = cardProgress(card, isHeld) { move(1) }

        val next = stringResource(MR.strings.recap_next)
        val previous = stringResource(MR.strings.recap_previous)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(card.background)
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction(next) { move(1).let { true } },
                        CustomAccessibilityAction(previous) { move(-1).let { true } },
                    )
                }
                .pointerInput(cards) {
                    detectTapGestures(
                        onPress = {
                            isHeld = true
                            tryAwaitRelease()
                            isHeld = false
                        },
                        // Holding only pauses, without also moving on when it ends
                        onLongPress = {},
                        onTap = { if (index > 0) move(if (it.x < size.width / 3f) -1 else 1) },
                    )
                },
        ) {
            val scale = minOf(constraints.maxWidth / CARD_WIDTH, constraints.maxHeight / CARD_MIN_HEIGHT)
            CompositionLocalProvider(LocalDensity provides Density(scale, fontScale = 1f)) {
                AnimatedContent(
                    targetState = card,
                    transitionSpec = {
                        val direction = if (targetState >= initialState) 1 else -1
                        slideInVertically(tween(450, easing = FastOutSlowInEasing)) { it * direction } togetherWith
                            slideOutVertically(tween(450, easing = FastOutSlowInEasing)) { -it / 3 * direction }
                    },
                    label = "card",
                ) { shown ->
                    Card(
                        card = shown,
                        state = state,
                        shareLayer = shareLayer,
                        onPeriod = viewModel::open,
                        onRestart = ::restart,
                        onTwin = { navigator.push(TwinScreen()) },
                        onShare = {
                            scope.launch {
                                val uri = viewModel.saveCard(shareLayer.toImageBitmap().asAndroidBitmap())
                                context.startActivity(uri.toShareIntent(context))
                            }
                        },
                    )
                }
                Box(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                    RecapHeader(
                        cards = if (index == 0) 0 else cards.size - 1,
                        current = index - 1,
                        progress = { progress.value },
                        ink = card.ink,
                        onClose = navigator::pop,
                    )
                }
            }
        }
    }
}

@Composable
private fun Card(
    card: RecapCard,
    state: RecapState?,
    shareLayer: GraphicsLayer,
    onPeriod: (RecapPeriod) -> Unit,
    onRestart: () -> Unit,
    onTwin: () -> Unit,
    onShare: () -> Unit,
) {
    // Kept so that a card on its way out still has something to show
    val recap = remember { state?.recap } ?: state?.recap
    val period = remember { state?.period } ?: state?.period
    Box(modifier = Modifier.fillMaxSize().background(card.background)) {
        when (card) {
            RecapCard.START -> StartCard(onPeriod)
            RecapCard.EMPTY -> EmptyCard(onRestart)
            else -> if (recap != null && period != null) {
                when (card) {
                    RecapCard.INTRO -> IntroCard(recap)
                    RecapCard.CHAPTERS -> ChaptersCard(period, recap)
                    RecapCard.PEAK -> PeakCard(recap)
                    RecapCard.QUIZ -> QuizCard(recap)
                    RecapCard.TRADING -> TradingCard(recap)
                    RecapCard.STATUS -> StatusCard(recap)
                    RecapCard.HOURS -> HoursCard(recap)
                    RecapCard.MACHINE -> MachineCard(period, recap)
                    RecapCard.PLACE -> PlaceCard(recap)
                    RecapCard.BOOK -> BookCard(recap)
                    RecapCard.TWIN -> TwinCard(onTwin)
                    RecapCard.RECEIPT -> ReceiptCard(period, recap)
                    RecapCard.SERIES -> SeriesCard(recap)
                    RecapCard.GENRES -> GenresCard(recap)
                    RecapCard.HABIT -> HabitCard(recap)
                    else -> ShareCard(period, recap, shareLayer, onShare, onRestart)
                }
            }
        }
    }
}

/** How much of the time of [card] has passed. Frames are counted, as with animations turned off cards would fly by. */
@Composable
private fun cardProgress(card: RecapCard, isPaused: Boolean, onEnd: () -> Unit): State<Float> {
    val progress = remember(card) { mutableFloatStateOf(if (card.advances) 0f else 1f) }
    val currentOnEnd by rememberUpdatedState(onEnd)
    LaunchedEffect(card, isPaused) {
        if (!card.advances || isPaused) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (progress.floatValue < 1f) {
            val now = withFrameNanos { it }
            progress.floatValue += (now - last) / 1e9f / CARD_SECONDS
            last = now
        }
        currentOnEnd()
    }
    return progress
}

@Composable
internal fun SystemBarIcons(dark: Boolean) {
    val view = LocalView.current
    val window = LocalActivity.current?.window ?: return
    val controller = remember(window, view) { WindowCompat.getInsetsController(window, view) }
    DisposableEffect(controller) {
        val before = controller.isAppearanceLightStatusBars
        onDispose { controller.isAppearanceLightStatusBars = before }
    }
    LaunchedEffect(dark) { controller.isAppearanceLightStatusBars = dark }
}

@Composable
internal fun rememberAnimationsEnabled(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
}

/** Goes back and forth between 0 and 1, or stays at 0 with animations turned off. */
@Composable
internal fun rememberDrift(millis: Int): State<Float> {
    if (!rememberAnimationsEnabled()) return remember { mutableFloatStateOf(0f) }
    return rememberInfiniteTransition(label = "drift").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(millis, easing = LinearEasing), RepeatMode.Reverse),
        label = "drift",
    )
}

/** Goes from 0 to 1 once, starting after [delay]. */
@Composable
internal fun rememberEntrance(delay: Int = 0, millis: Int = 900): State<Float> {
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entrance.animateTo(1f, tween(millis, delay, FastOutSlowInEasing)) }
    return entrance.asState()
}
