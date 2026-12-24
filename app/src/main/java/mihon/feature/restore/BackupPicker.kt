package mihon.feature.restore

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import eu.kanade.tachiyomi.data.backup.restore.BackupRestoreWorker
import eu.kanade.tachiyomi.util.system.toast
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR

/** Lets the user choose a backup file, unless one is being restored already. */
@Composable
fun rememberBackupPicker(onPick: (Uri) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onPick(uri)
    }
    return {
        scope.launch {
            if (BackupRestoreWorker.isRunning(context.workManager)) {
                context.toast(MR.strings.restore_in_progress)
                return@launch
            }
            try {
                launcher.launch(arrayOf("*/*"))
            } catch (e: ActivityNotFoundException) {
                context.toast(MR.strings.file_picker_error)
            }
        }
    }
}
