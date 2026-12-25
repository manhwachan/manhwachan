package mihon.feature.social

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** Opens the phone's own gallery to choose one image there. */
private class OpenGallery : ActivityResultContract<Unit, Uri?>() {
    override fun createIntent(context: Context, input: Unit): Intent =
        Intent(Intent.ACTION_PICK).setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*")

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        intent?.data.takeIf { resultCode == Activity.RESULT_OK }
}

/** @return opens the gallery, or Android's own photo picker on phones without one. */
@Composable
internal fun rememberGallery(onPicked: (Uri) -> Unit): () -> Unit {
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri -> uri?.let(onPicked) }
    val gallery = rememberLauncherForActivityResult(OpenGallery()) { uri -> uri?.let(onPicked) }
    return remember(picker, gallery) {
        {
            try {
                gallery.launch(Unit)
            } catch (_: ActivityNotFoundException) {
                picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
            }
        }
    }
}
