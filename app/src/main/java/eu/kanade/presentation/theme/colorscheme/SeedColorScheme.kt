package eu.kanade.presentation.theme.colorscheme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

private val Ink = Color(0xFF141318)
private val Night = Color(0xFF161518)

/** Contrast that small text needs to be readable (WCAG AA). */
private const val TEXT_CONTRAST = 4.5f

/**
 * A theme made from one color. It can be any color, so whatever is drawn on top of it is chosen by contrast.
 */
internal class SeedColorScheme(private val seed: Color) : BaseColorScheme() {

    override val lightScheme = run {
        val background = lerp(Color.White, seed, 0.03f)
        val selection = lerp(Color(0xFFF1F0F3), seed, 0.3f)
        val accent = seed.readableOn(selection, towards = Color.Black)
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = seed, // Resume & continue reading buttons
            onPrimaryContainer = contentOn(seed),
            inversePrimary = seed.readableOn(Ink, towards = Color.White),
            secondary = accent, // Unread badge
            onSecondary = Color.White, // Unread badge text
            secondaryContainer = selection, // Navigation bar selector pill
            onSecondaryContainer = contentOn(selection),
            tertiary = Color(0xFF1F6B60), // Downloaded badge
            onTertiary = Color.White, // Downloaded badge text
            tertiaryContainer = Color(0xFFC4EBE4),
            onTertiaryContainer = Color(0xFF07352E),
            background = background,
            onBackground = Ink,
            surface = background,
            onSurface = Ink,
            surfaceVariant = lerp(Color(0xFFF1F0F3), seed, 0.12f),
            onSurfaceVariant = Color(0xFF55525A),
            surfaceTint = accent,
            inverseSurface = Color(0xFF2B2930),
            inverseOnSurface = Color(0xFFF6F4F8),
            outline = Color(0xFF7C7982),
            outlineVariant = lerp(Color(0xFFDFDDE3), seed, 0.12f),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = lerp(Color.White, seed, 0.03f),
            surfaceContainer = lerp(Color(0xFFF7F6F9), seed, 0.08f), // Navigation bar background
            surfaceContainerHigh = lerp(Color(0xFFF7F6F9), seed, 0.08f),
            surfaceContainerHighest = lerp(Color(0xFFF1F0F3), seed, 0.12f),
        )
    }

    override val darkScheme = run {
        val accent = seed.readableOn(Color(0xFF332F36), towards = Color.White)
        val container = lerp(seed, Night, 0.55f).readableOn(Color.White, towards = Color.Black)
        darkColorScheme(
            primary = accent,
            onPrimary = contentOn(accent),
            primaryContainer = container, // Resume & continue reading buttons
            onPrimaryContainer = Color.White,
            inversePrimary = seed.readableOn(Color.White, towards = Color.Black),
            secondary = accent, // Unread badge
            onSecondary = contentOn(accent), // Unread badge text
            secondaryContainer = container, // Navigation bar selector pill
            onSecondaryContainer = Color.White,
            tertiary = Color(0xFF8FD3C8), // Downloaded badge
            onTertiary = Color(0xFF07352E), // Downloaded badge text
            tertiaryContainer = Color(0xFF1F6B60),
            onTertiaryContainer = Color(0xFFC4EBE4),
            background = Night,
            onBackground = Color(0xFFF1EFF3),
            surface = Night,
            onSurface = Color(0xFFF1EFF3),
            surfaceVariant = Color(0xFF2A272D),
            onSurfaceVariant = Color(0xFFCAC6CE),
            surfaceTint = accent,
            inverseSurface = Color(0xFFF1EFF3),
            inverseOnSurface = Color(0xFF2B2930),
            outline = Color(0xFF969199),
            outlineVariant = Color(0xFF454148),
            surfaceContainerLowest = Color(0xFF111013),
            surfaceContainerLow = Color(0xFF1C1A1F),
            surfaceContainer = Color(0xFF201E23), // Navigation bar background
            surfaceContainerHigh = Color(0xFF2A272D),
            surfaceContainerHighest = Color(0xFF332F36),
        )
    }
}

internal fun contrast(a: Color, b: Color): Float {
    val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
    return (light + 0.05f) / (dark + 0.05f)
}

/** Text color for on top of [color]. For a few mid-tones only true black has enough contrast. */
internal fun contentOn(color: Color): Color = when {
    contrast(color, Ink) >= TEXT_CONTRAST -> Ink
    contrast(color, Color.White) >= TEXT_CONTRAST -> Color.White
    else -> Color.Black
}

/** The closest color to this one, in the direction of [towards], that text on [background] can have. */
private fun Color.readableOn(background: Color, towards: Color): Color =
    (0..20).map { lerp(this, towards, it / 20f) }.firstOrNull { contrast(it, background) >= TEXT_CONTRAST } ?: towards
