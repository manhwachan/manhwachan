package eu.kanade.presentation.theme.colorscheme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * One bright color on plain white or near black, without a tint of it anywhere else.
 *
 * @param light the color as text and icons on white.
 * @param dark the color as text and icons on near black.
 * @param button behind the big buttons.
 */
internal class VividColorScheme(light: Color, dark: Color, button: Color) : BaseColorScheme() {

    override val lightScheme = lightColorScheme(
        primary = light,
        onPrimary = contentOn(light),
        primaryContainer = button, // Resume & continue reading buttons
        onPrimaryContainer = contentOn(button),
        inversePrimary = dark,
        secondary = light, // Unread badge
        onSecondary = contentOn(light), // Unread badge text
        secondaryContainer = Color(0xFFEDEDED), // Navigation bar selector pill
        onSecondaryContainer = Color(0xFF1B1B1B),
        tertiary = Color(0xFF0A7A36), // Downloaded badge
        onTertiary = Color.White, // Downloaded badge text
        tertiaryContainer = Color(0xFFD3F3DE),
        onTertiaryContainer = Color(0xFF06341A),
        background = Color.White,
        onBackground = Color(0xFF1B1B1B),
        surface = Color.White,
        onSurface = Color(0xFF1B1B1B),
        surfaceVariant = Color(0xFFF4F4F4),
        onSurfaceVariant = Color(0xFF6A6A6A),
        surfaceTint = light,
        inverseSurface = Color(0xFF1B1B1B),
        inverseOnSurface = Color.White,
        outline = Color(0xFF8A8A8A),
        outlineVariant = Color(0xFFE2E2E2),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFFAFAFA),
        surfaceContainer = Color(0xFFF7F7F7), // Navigation bar background
        surfaceContainerHigh = Color(0xFFF2F2F2),
        surfaceContainerHighest = Color(0xFFEDEDED),
    )

    override val darkScheme = darkColorScheme(
        primary = dark,
        onPrimary = contentOn(dark),
        primaryContainer = button, // Resume & continue reading buttons
        onPrimaryContainer = contentOn(button),
        inversePrimary = light,
        secondary = dark, // Unread badge
        onSecondary = contentOn(dark), // Unread badge text
        secondaryContainer = Color(0xFF333333), // Navigation bar selector pill
        onSecondaryContainer = Color.White,
        tertiary = Color(0xFF6FDC97), // Downloaded badge
        onTertiary = Color(0xFF06341A), // Downloaded badge text
        tertiaryContainer = Color(0xFF0A5A2A),
        onTertiaryContainer = Color.White,
        background = Color(0xFF121212),
        onBackground = Color.White,
        surface = Color(0xFF121212),
        onSurface = Color.White,
        surfaceVariant = Color(0xFF242424),
        onSurfaceVariant = Color(0xFFA6A6A6),
        surfaceTint = dark,
        inverseSurface = Color(0xFFF2F2F2),
        inverseOnSurface = Color(0xFF1B1B1B),
        outline = Color(0xFF7D7D7D),
        outlineVariant = Color(0xFF2E2E2E),
        surfaceContainerLowest = Color(0xFF0D0D0D),
        surfaceContainerLow = Color(0xFF181818),
        surfaceContainer = Color(0xFF1C1C1C), // Navigation bar background
        surfaceContainerHigh = Color(0xFF242424),
        surfaceContainerHighest = Color(0xFF2C2C2C),
    )

    companion object {
        val Violet = VividColorScheme(
            light = Color(0xFFAC35E4),
            dark = Color(0xFFD97BFF),
            button = Color(0xFFAC35E4),
        )
        val Lime = VividColorScheme(
            light = Color(0xFF008540),
            dark = Color(0xFF00DC64),
            button = Color(0xFF00DC64),
        )
    }
}
