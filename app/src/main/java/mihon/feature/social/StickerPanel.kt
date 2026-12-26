package mihon.feature.social

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Close
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import java.io.File

/** What can be sent with one tap: what the user kept, then the app's own stickers. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StickerPanel(
    kept: List<File>,
    isBusy: Boolean,
    onSticker: (Int) -> Unit,
    onKept: (File) -> Unit,
    onRemove: (File) -> Unit,
) {
    var removing by remember { mutableStateOf<File?>(null) }
    val item = Modifier.size(76.dp).clip(MaterialTheme.shapes.medium)

    LazyVerticalGrid(
        columns = GridCells.Adaptive(76.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(264.dp)
            .background(MaterialTheme.colorScheme.surfaceContainer),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                text = stringResource(
                    if (kept.isEmpty()) MR.strings.social_stickers_hint else MR.strings.social_stickers_kept,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        items(kept, key = { it.name }) { file ->
            AsyncImage(
                model = file,
                contentDescription = stringResource(MR.strings.social_sticker),
                contentScale = ContentScale.Fit,
                modifier = item.combinedClickable(
                    enabled = !isBusy,
                    onLongClick = { removing = file },
                    onClick = { onKept(file) },
                ).padding(6.dp),
            )
        }
        items(Stickers) { id ->
            Image(
                painter = painterResource(id),
                contentDescription = stringResource(MR.strings.social_sticker),
                contentScale = ContentScale.Fit,
                modifier = item.combinedClickable(enabled = !isBusy, onClick = { onSticker(id) }).padding(6.dp),
            )
        }
    }

    removing?.let { file ->
        AlertDialog(
            onDismissRequest = { removing = null },
            text = { Text(stringResource(MR.strings.social_sticker_remove)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        removing = null
                        onRemove(file)
                    },
                ) { Text(stringResource(MR.strings.action_remove)) }
            },
            dismissButton = {
                TextButton(onClick = { removing = null }) { Text(stringResource(MR.strings.action_cancel)) }
            },
        )
    }
}

/** A picture over the whole screen, to look at closely or to keep. */
@Composable
internal fun PictureViewer(picture: ByteArray, onKeep: () -> Unit, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        PictureViewerContent(picture, onKeep, onClose)
    }
}

@Composable
internal fun PictureViewerContent(picture: ByteArray, onKeep: () -> Unit, onClose: () -> Unit) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val state = rememberTransformableState { zoomChange, panChange, _ ->
        zoom = (zoom * zoomChange).coerceIn(1f, 5f)
        offset = if (zoom == 1f) Offset.Zero else offset + panChange
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AsyncImage(
            model = picture,
            contentDescription = stringResource(MR.strings.social_picture),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .transformable(state)
                .graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                    translationX = offset.x
                    translationY = offset.y
                },
        )
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp)) {
            IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd)) {
                Icon(MaterialSymbols.Rounded.Close, stringResource(MR.strings.action_close), tint = Color.White)
            }
            Button(onClick = onKeep, modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)) {
                Text(stringResource(MR.strings.social_sticker_keep))
            }
        }
    }
}
