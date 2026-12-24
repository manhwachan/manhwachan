package eu.kanade.presentation.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.more.settings.widget.parseHex
import eu.kanade.presentation.more.settings.widget.toHex
import eu.kanade.presentation.more.settings.widget.toHsv
import eu.kanade.presentation.theme.colorscheme.ManhwaChanColorScheme
import eu.kanade.presentation.theme.colorscheme.SeedColorScheme
import eu.kanade.presentation.theme.colorscheme.contrast
import io.kotest.assertions.withClue
import io.kotest.matchers.floats.shouldBeGreaterThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SeedColorSchemeTest {

    /** The built-in colors, and a grid over every color that can be picked. */
    private val seeds = AppTheme.entries.mapNotNull { it.seed }.map { Color(it) } +
        (0 until 360 step 15).flatMap { hue ->
            listOf(0f, 0.25f, 0.5f, 0.75f, 1f).flatMap { s ->
                listOf(0f, 0.25f, 0.5f, 0.75f, 1f).map { v -> Color.hsv(hue.toFloat(), s, v) }
            }
        }

    @Test
    fun `text is readable whichever color is picked`() {
        seeds.forEach { seed ->
            val scheme = SeedColorScheme(seed)
            check(seed, "light", scheme.lightScheme)
            check(seed, "dark", scheme.darkScheme)
        }
    }

    @Test
    fun `text is readable in the colors of the logo`() {
        check(Color.Red, "light", ManhwaChanColorScheme.lightScheme)
        check(Color.Red, "dark", ManhwaChanColorScheme.darkScheme)
    }

    private fun check(seed: Color, mode: String, scheme: ColorScheme) = with(scheme) {
        listOf(
            "resume button" to (onPrimaryContainer to primaryContainer),
            "primary button" to (onPrimary to primary),
            "accent" to (primary to background),
            "selection" to (onSecondaryContainer to secondaryContainer),
            "badge" to (onSecondary to secondary),
            "text" to (onBackground to background),
            "secondary text" to (onSurfaceVariant to surfaceContainerHighest),
        ).forEach { (name, colors) ->
            withClue("$name in $mode ${seed.toHex()}") {
                contrast(colors.first, colors.second) shouldBeGreaterThanOrEqual 4.49f
            }
        }
    }

    @Test
    fun `color codes survive the sliders`() {
        listOf("#F97569", "#000000", "#FFFFFF", "#3D7BF2", "#808080", "#00FF80").forEach { code ->
            val (h, s, v) = parseHex(code)!!.toHsv()
            Color.hsv(h, s, v).toHex() shouldBe code
        }
        parseHex("12345") shouldBe null
        parseHex("#GGGGGG") shouldBe null
    }
}
