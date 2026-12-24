package mihon.feature.sync

import android.content.Context
import android.util.AtomicFile
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.io.File

/** Keeps the [SyncState] of each account that has been used on this device. */
@Inject
@SingleIn(AppScope::class)
class SyncStateStore(
    private val context: Context,
    private val json: Json,
) {
    private fun file(userId: String) =
        AtomicFile(File(File(context.filesDir, "account_sync").apply { mkdirs() }, "$userId.json"))

    // An unreadable state only means the next sync merges everything, as the first one does
    suspend fun load(userId: String): SyncState = withContext(Dispatchers.IO) {
        val file = file(userId)
        try {
            if (!file.baseFile.exists()) return@withContext SyncState()
            json.decodeFromString<SyncState>(file.readFully().decodeToString())
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Failed to read sync state" }
            SyncState()
        }
    }

    suspend fun save(userId: String, state: SyncState) = withContext(Dispatchers.IO) {
        val file = file(userId)
        val stream = file.startWrite()
        try {
            stream.write(json.encodeToString(state).encodeToByteArray())
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
    }
}
