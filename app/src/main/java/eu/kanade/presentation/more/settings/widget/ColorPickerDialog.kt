package eu.kanade.presentation.more.settings.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.colorscheme.contentOn
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun ColorPickerDialog(
    initialColor: Color,
    onDismissRequest: () -> Unit,
    onConfirm: (Color) -> Unit,
) {
    val initial = initialColor.toHsv()
    var hue by rememberSaveable { mutableFloatStateOf(initial[0]) }
    var saturation by rememberSaveable { mutableFloatStateOf(initial[1]) }
    var value by rememberSaveable { mutableFloatStateOf(initial[2]) }
    var hex by rememberSaveable { mutableStateOf(initialColor.toHex()) }
    val color = Color.hsv(hue, saturation, value)

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(MR.strings.theme_custom)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .background(color, MaterialTheme.shapes.large)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(MR.strings.label_library),
                        color = contentOn(color),
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                ColorSlider(
                    label = stringResource(MR.strings.color_hue),
                    value = hue,
                    range = 0f..359f,
                    colors = List(7) { Color.hsv(minOf(it * 60f, 359f), 1f, 1f) },
                    onValueChange = {
                        hue = it
                        hex = Color.hsv(hue, saturation, value).toHex()
                    },
                )
                ColorSlider(
                    label = stringResource(MR.strings.color_saturation),
                    value = saturation,
                    range = 0f..1f,
                    colors = listOf(Color.hsv(hue, 0f, value), Color.hsv(hue, 1f, value)),
                    onValueChange = {
                        saturation = it
                        hex = Color.hsv(hue, saturation, value).toHex()
                    },
                )
                ColorSlider(
                    label = stringResource(MR.strings.color_brightness),
                    value = value,
                    range = 0f..1f,
                    colors = listOf(Color.Black, Color.hsv(hue, saturation, 1f)),
                    onValueChange = {
                        value = it
                        hex = Color.hsv(hue, saturation, value).toHex()
                    },
                )
                OutlinedTextField(
                    value = hex,
                    onValueChange = { text ->
                        hex = text
                        parseHex(text)?.toHsv()?.let {
                            hue = it[0]
                            saturation = it[1]
                            value = it[2]
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(MR.strings.color_code)) },
                    isError = parseHex(hex) == null,
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(color) }, enabled = parseHex(hex) != null) {
                Text(stringResource(MR.strings.action_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) { Text(stringResource(MR.strings.action_cancel)) }
        },
    )
}

@Composable
private fun ColorSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    colors: List<Color>,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelLarge)
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp)
                    .height(16.dp)
                    .background(Brush.horizontalGradient(colors), CircleShape)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
            )
            Slider(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.semantics { contentDescription = label },
                valueRange = range,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.onSurface,
                    activeTrackColor = Color.Transparent,
                    inactiveTrackColor = Color.Transparent,
                ),
            )
        }
    }
}

internal fun parseHex(text: String): Color? {
    val digits = text.trim().removePrefix("#")
    if (digits.length != 6 || digits.any { it.digitToIntOrNull(16) == null }) return null
    return Color(0xFF000000 or digits.toLong(16))
}

internal fun Color.toHex(): String = "#%06X".format(java.util.Locale.ROOT, toArgb() and 0xFFFFFF)

/** Hue in degrees, then saturation and value from 0 to 1. */
internal fun Color.toHsv(): FloatArray {
    val max = maxOf(red, green, blue)
    val delta = max - minOf(red, green, blue)
    val hue = when {
        delta == 0f -> 0f
        max == red -> 60f * (((green - blue) / delta) + if (green < blue) 6f else 0f)
        max == green -> 60f * ((blue - red) / delta + 2f)
        else -> 60f * ((red - green) / delta + 4f)
    }
    return floatArrayOf(hue.coerceIn(0f, 359f), if (max == 0f) 0f else delta / max, max)
}
