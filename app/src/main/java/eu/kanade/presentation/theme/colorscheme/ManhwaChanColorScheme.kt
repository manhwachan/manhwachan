package eu.kanade.presentation.theme.colorscheme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/** The bright paper cut-outs of the logo: red, yellow, blue, cyan and green. */
internal object ManhwaChanColorScheme : BaseColorScheme() {

    private val Ink = Color(0xFF141318)
    private val Yellow = Color(0xFFFFE200)
    private val Blue = Color(0xFF2654FF)
    private val Cyan = Color(0xFF4FE0FF)
    private val Green = Color(0xFF22D65C)

    override val lightScheme = lightColorScheme(
        primary = Color(0xFFD9002C),
        onPrimary = Color.White,
        primaryContainer = Yellow, // Resume & continue reading buttons
        onPrimaryContainer = Ink,
        inversePrimary = Color(0xFFFF7C8B),
        secondary = Blue, // Unread badge
        onSecondary = Color.White, // Unread badge text
        secondaryContainer = Cyan, // Navigation bar selector pill
        onSecondaryContainer = Ink,
        tertiary = Color(0xFF0A7A36), // Downloaded badge
        onTertiary = Color.White, // Downloaded badge text
        tertiaryContainer = Color(0xFF7DF2A2),
        onTertiaryContainer = Ink,
        background = Color(0xFFFFFCF6),
        onBackground = Ink,
        surface = Color(0xFFFFFCF6),
        onSurface = Ink,
        surfaceVariant = Color(0xFFF8F1E4),
        onSurfaceVariant = Color(0xFF55525A),
        surfaceTint = Color(0xFFD9002C),
        inverseSurface = Color(0xFF2B2930),
        inverseOnSurface = Color(0xFFFFF8EA),
        outline = Color(0xFF7C7982),
        outlineVariant = Color(0xFFE6DDCD),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFFFFAF0),
        surfaceContainer = Color(0xFFFFF6E6), // Navigation bar background
        surfaceContainerHigh = Color(0xFFFBF3E4),
        surfaceContainerHighest = Color(0xFFF6EDDC),
    )

    override val darkScheme = darkColorScheme(
        primary = Color(0xFFFF7C8B),
        onPrimary = Ink,
        primaryContainer = Yellow, // Resume & continue reading buttons
        onPrimaryContainer = Ink,
        inversePrimary = Color(0xFFD9002C),
        secondary = Cyan, // Unread badge
        onSecondary = Ink, // Unread badge text
        secondaryContainer = Blue, // Navigation bar selector pill
        onSecondaryContainer = Color.White,
        tertiary = Green, // Downloaded badge
        onTertiary = Ink, // Downloaded badge text
        tertiaryContainer = Color(0xFF0A7A36),
        onTertiaryContainer = Color.White,
        background = Color(0xFF161518),
        onBackground = Color(0xFFFFF8EA),
        surface = Color(0xFF161518),
        onSurface = Color(0xFFFFF8EA),
        surfaceVariant = Color(0xFF2A272D),
        onSurfaceVariant = Color(0xFFCFCAC4),
        surfaceTint = Color(0xFFFF7C8B),
        inverseSurface = Color(0xFFFFF8EA),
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
