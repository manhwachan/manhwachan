package eu.kanade.domain.ui.model

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR

/**
 * @property seed the color that the whole theme is made from, if there is one.
 */
enum class AppTheme(val titleRes: StringResource?, val seed: Long? = null) {
    // The colors of the logo
    MANHWA_CHAN(MR.strings.app_name),

    CORAL(MR.strings.theme_coral, seed = 0xFFF97569),
    BLACK(MR.strings.theme_black, seed = 0xFF141318),
    WHITE(MR.strings.theme_white, seed = 0xFFFFFFFF),
    OCEAN(MR.strings.theme_blue, seed = 0xFF3D7BF2),
    ORANGE(MR.strings.theme_orange, seed = 0xFFFF9330),
    PURPLE(MR.strings.theme_purple, seed = 0xFF7B57E0),
    GREEN(MR.strings.theme_green, seed = 0xFF35B27A),
    PINK(MR.strings.theme_pink, seed = 0xFFF48FB6),

    // Come with a layout, but can be used with any
    VIOLET(MR.strings.theme_violet),
    LIME(MR.strings.theme_lime),

    // Made from the color in the preferences
    CUSTOM(MR.strings.theme_custom),

    DEFAULT(MR.strings.label_default),
    MONET(MR.strings.theme_monet),
    CATPPUCCIN(MR.strings.theme_catppuccin),
    GREEN_APPLE(MR.strings.theme_greenapple),
    LAVENDER(MR.strings.theme_lavender),
    MIDNIGHT_DUSK(MR.strings.theme_midnightdusk),
    NORD(MR.strings.theme_nord),
    STRAWBERRY_DAIQUIRI(MR.strings.theme_strawberrydaiquiri),
    TAKO(MR.strings.theme_tako),
    TEALTURQUOISE(MR.strings.theme_tealturquoise),
    TIDAL_WAVE(MR.strings.theme_tidalwave),
    YINYANG(MR.strings.theme_yinyang),
    YOTSUBA(MR.strings.theme_yotsuba),
    TOKYONIGHT(MR.strings.theme_tokyonight),
    MONOCHROME(MR.strings.theme_monochrome),

    // Deprecated
    DARK_BLUE(null),
    HOT_PINK(null),
    BLUE(null),
}
