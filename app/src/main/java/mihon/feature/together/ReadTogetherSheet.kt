package mihon.feature.together

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.AdaptiveSheet
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Share
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

private val Room.status: StringResource
    get() = when {
        !isConnected -> MR.strings.together_reconnecting
        friend == Friend.WAITING -> MR.strings.together_waiting
        friend == Friend.AWAY -> MR.strings.together_away
        else -> MR.strings.together_here
    }

private val Room.statusColor: Color
    get() = if (isConnected && friend == Friend.HERE) Color(0xFF34D17B) else Color(0xFFFFB02E)

/** Invites a friend. Shows [error] in place of the code if there's no [room]. */
@Composable
fun ReadTogetherSheet(
    room: Room?,
    error: StringResource?,
    onDismissRequest: () -> Unit,
    onShare: (Room) -> Unit,
    onStop: () -> Unit,
) {
    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(MR.strings.label_read_together), style = MaterialTheme.typography.headlineSmall)
            when {
                room != null -> {
                    Text(stringResource(MR.strings.together_invite), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = room.code,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.large)
                            .padding(vertical = 20.dp)
                            .align(Alignment.CenterHorizontally),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontSize = 40.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 6.sp,
                        textAlign = TextAlign.Center,
                    )
                    Status(room, MaterialTheme.colorScheme.onSurface)
                    Button(onClick = { onShare(room) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(MaterialSymbols.Rounded.Share, contentDescription = null)
                        Text(stringResource(MR.strings.together_send_code), Modifier.padding(start = 8.dp))
                    }
                    TextButton(onClick = onStop) { Text(stringResource(MR.strings.together_stop)) }
                }
                error != null -> Text(stringResource(error), style = MaterialTheme.typography.bodyLarge)
                else -> CircularProgressIndicator()
            }
        }
    }
}

/** Tells the reader that they're not alone, or that they are again. */
@Composable
fun ReadTogetherPill(room: Room, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(8.dp)
            .background(Color.Black.copy(alpha = 0.72f), CircleShape)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Status(room, Color.White)
    }
}

@Composable
private fun Status(room: Room, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(8.dp).background(room.statusColor, CircleShape))
        Text(stringResource(room.status), color = color, style = MaterialTheme.typography.labelLarge)
    }
}
