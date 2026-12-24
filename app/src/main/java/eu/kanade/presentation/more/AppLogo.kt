package eu.kanade.presentation.more

import androidx.compose.foundation.Image
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.more.settings.widget.toHsv
import eu.kanade.tachiyomi.R
import mihon.app.di.appGraph
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** The name in cut-out letters: in its own colors, or in those of a theme the user picked. */
@Composable
fun AppLogo(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val preferences = remember { context.appGraph.uiPreferences }
    val followsTheme by preferences.logoFollowsTheme.collectAsState()
    val theme by preferences.appTheme.collectAsState()
    val customColor by preferences.customThemeColor.collectAsState()
    val isTinted = followsTheme && theme != AppTheme.MANHWA_CHAN
    val color = when {
        theme == AppTheme.CUSTOM -> Color(customColor)
        else -> theme.seed?.let(::Color) ?: MaterialTheme.colorScheme.primary
    }
    Image(
        painter = painterResource(if (isTinted) R.drawable.logo_wordmark_tint else R.drawable.logo_wordmark),
        contentDescription = stringResource(MR.strings.app_name),
        modifier = modifier,
        colorFilter = if (isTinted) remember(color) { ColorFilter.colorMatrix(logoColors(color)) } else null,
    )
}

/**
 * The red, green and blue of the tintable logo say how much there is of the theme's color, of a second one next to it,
 * and of the paper. Ink is none of them.
 */
internal fun logoColors(theme: Color): ColorMatrix {
    // Neither ink nor paper would show on their own color
    val first = when {
        theme.luminance() < 0.08f -> lerp(theme, Color.White, 0.45f)
        theme.luminance() > 0.8f -> lerp(theme, Color.Black, 0.3f)
        else -> theme
    }
    val (hue, saturation, _) = first.toHsv()
    val second = if (saturation < 0.08f) {
        lerp(first, Color.White, 0.5f)
    } else {
        Color.hsv((hue + 35f) % 360f, saturation * 0.65f, 1f)
    }
    val paper = lerp(Color.White, first, 0.06f)
    return ColorMatrix(
        floatArrayOf(
            first.red, second.red, paper.red, 0f, 0f,
            first.green, second.green, paper.green, 0f, 0f,
            first.blue, second.blue, paper.blue, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
}
