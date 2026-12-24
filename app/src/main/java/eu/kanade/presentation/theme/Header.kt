package eu.kanade.presentation.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import eu.kanade.domain.ui.model.AppLayout
import eu.kanade.domain.ui.model.CoverCorners

val LocalAppLayout = staticCompositionLocalOf { AppLayout() }

/** Color behind the top of the pages, unspecified in layouts with plain headers. */
val LocalHeaderColor = staticCompositionLocalOf { Color.Unspecified }

val HeaderSheetHeight = 20.dp

val CoverCorners.shape: Shape
    @Composable
    get() = when (this) {
        CoverCorners.SQUARE -> RectangleShape
        CoverCorners.SMALL -> MaterialTheme.shapes.extraSmall
        CoverCorners.LARGE -> MaterialTheme.shapes.large
    }

/** The header color with a few rings on top. */
fun Modifier.header(color: Color): Modifier = clipToBounds().drawBehind {
    drawRect(color)
    val rings = if (color.luminance() > 0.8f) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.22f)
    val stroke = Stroke(3.dp.toPx())
    drawCircle(rings, 90.dp.toPx(), Offset(size.width - 60.dp.toPx(), 20.dp.toPx()), style = stroke)
    drawCircle(rings, 60.dp.toPx(), Offset(size.width - 140.dp.toPx(), 110.dp.toPx()), style = stroke)
    drawCircle(rings, 70.dp.toPx(), Offset(30.dp.toPx(), 10.dp.toPx()), style = stroke)
}

/** Rounded top of the page's content, for the bottom of a header. */
@Composable
fun HeaderSheet(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(HeaderSheetHeight)
            .background(
                color = MaterialTheme.colorScheme.background,
                shape = RoundedCornerShape(topStart = HeaderSheetHeight, topEnd = HeaderSheetHeight),
            ),
    )
}
