package eu.kanade.presentation.theme

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import eu.kanade.domain.ui.model.AppLayout
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.domain.ui.model.HeaderStyle
import eu.kanade.presentation.theme.colorscheme.BaseColorScheme
import eu.kanade.presentation.theme.colorscheme.CatppuccinColorScheme
import eu.kanade.presentation.theme.colorscheme.GreenAppleColorScheme
import eu.kanade.presentation.theme.colorscheme.LavenderColorScheme
import eu.kanade.presentation.theme.colorscheme.ManhwaChanColorScheme
import eu.kanade.presentation.theme.colorscheme.MidnightDuskColorScheme
import eu.kanade.presentation.theme.colorscheme.MonetColorScheme
import eu.kanade.presentation.theme.colorscheme.MonochromeColorScheme
import eu.kanade.presentation.theme.colorscheme.NordColorScheme
import eu.kanade.presentation.theme.colorscheme.SeedColorScheme
import eu.kanade.presentation.theme.colorscheme.StrawberryColorScheme
import eu.kanade.presentation.theme.colorscheme.TachiyomiColorScheme
import eu.kanade.presentation.theme.colorscheme.TakoColorScheme
import eu.kanade.presentation.theme.colorscheme.TealTurqoiseColorScheme
import eu.kanade.presentation.theme.colorscheme.TidalWaveColorScheme
import eu.kanade.presentation.theme.colorscheme.TokyoNightColorScheme
import eu.kanade.presentation.theme.colorscheme.VividColorScheme
import eu.kanade.presentation.theme.colorscheme.YinYangColorScheme
import eu.kanade.presentation.theme.colorscheme.YotsubaColorScheme
import mihon.app.di.appGraph
import tachiyomi.presentation.core.components.LocalRoundBadges

@Composable
fun TachiyomiTheme(
    appTheme: AppTheme? = null,
    amoled: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val uiPreferences = remember { context.appGraph.uiPreferences }
    val layoutPreferences = remember { context.appGraph.layoutPreferences }
    val layout by remember { layoutPreferences.changes() }
        .collectAsState(remember { layoutPreferences.current() })
    val isPrivateMode by context.appGraph.hiddenManga.isPrivateMode.collectAsState()
    DarkIf(isPrivateMode) {
        BaseTachiyomiTheme(
            appTheme = appTheme ?: uiPreferences.appTheme.get(),
            isAmoled = isPrivateMode || (amoled ?: uiPreferences.themeDarkAmoled.get()),
            customColor = Color(uiPreferences.customThemeColor.get()),
            layout = layout,
            content = content,
        )
    }
}

/** Everything in it looks like the device is set to dark. */
@Composable
private fun DarkIf(isDark: Boolean, content: @Composable () -> Unit) {
    val configuration = LocalConfiguration.current
    val used = remember(configuration, isDark) {
        if (!isDark) return@remember configuration
        Configuration(configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES
        }
    }
    CompositionLocalProvider(LocalConfiguration provides used, content = content)
}

@Composable
fun TachiyomiPreviewTheme(
    appTheme: AppTheme = AppTheme.DEFAULT,
    isAmoled: Boolean = false,
    content: @Composable () -> Unit,
) = BaseTachiyomiTheme(appTheme, isAmoled, Color(0xFF2FA58F), AppLayout(), content)

@Composable
private fun BaseTachiyomiTheme(
    appTheme: AppTheme,
    isAmoled: Boolean,
    customColor: Color,
    layout: AppLayout,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val seed = if (appTheme == AppTheme.CUSTOM) customColor else appTheme.seed?.let(::Color)
    val colorScheme = remember(appTheme, seed, isDark, isAmoled) {
        getThemeColorScheme(
            context = context,
            appTheme = appTheme,
            seed = seed,
            isDark = isDark,
            isAmoled = isAmoled,
        )
    }
    MaterialExpressiveTheme(
        colorScheme = colorScheme,
    ) {
        CompositionLocalProvider(
            LocalAppLayout provides layout,
            LocalHeaderColor provides if (layout.header == HeaderStyle.COLORED) {
                colorScheme.primaryContainer
            } else {
                Color.Unspecified
            },
            LocalRoundBadges provides layout.roundBadges,
            content = content,
        )
    }
}

private fun getThemeColorScheme(
    context: Context,
    appTheme: AppTheme,
    seed: Color?,
    isDark: Boolean,
    isAmoled: Boolean,
): ColorScheme {
    val colorScheme = when {
        seed != null -> SeedColorScheme(seed)
        appTheme == AppTheme.MONET -> MonetColorScheme(context)
        else -> colorSchemes.getOrDefault(appTheme, TachiyomiColorScheme)
    }
    return colorScheme.getColorScheme(
        isDark = isDark,
        isAmoled = isAmoled,
        overrideDarkSurfaceContainers = appTheme != AppTheme.MONET,
    )
}

private val colorSchemes: Map<AppTheme, BaseColorScheme> = mapOf(
    AppTheme.MANHWA_CHAN to ManhwaChanColorScheme,
    AppTheme.DEFAULT to TachiyomiColorScheme,
    AppTheme.CATPPUCCIN to CatppuccinColorScheme,
    AppTheme.TOKYONIGHT to TokyoNightColorScheme,
    AppTheme.GREEN_APPLE to GreenAppleColorScheme,
    AppTheme.LAVENDER to LavenderColorScheme,
    AppTheme.MIDNIGHT_DUSK to MidnightDuskColorScheme,
    AppTheme.MONOCHROME to MonochromeColorScheme,
    AppTheme.NORD to NordColorScheme,
    AppTheme.STRAWBERRY_DAIQUIRI to StrawberryColorScheme,
    AppTheme.TAKO to TakoColorScheme,
    AppTheme.TEALTURQUOISE to TealTurqoiseColorScheme,
    AppTheme.TIDAL_WAVE to TidalWaveColorScheme,
    AppTheme.VIOLET to VividColorScheme.Violet,
    AppTheme.LIME to VividColorScheme.Lime,
    AppTheme.YINYANG to YinYangColorScheme,
    AppTheme.YOTSUBA to YotsubaColorScheme,
)
