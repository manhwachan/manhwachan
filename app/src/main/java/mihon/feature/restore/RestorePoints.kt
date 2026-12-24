package mihon.feature.restore

import android.content.Context
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.data.backup.create.BackupCreator
import eu.kanade.tachiyomi.data.backup.create.BackupOptions
import eu.kanade.tachiyomi.data.backup.restore.BackupRestoreWorker
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import logcat.LogPriority
import mihon.app.di.AppGraph
import mihon.core.metro.metroGraph
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.manga.interactor.GetFavorites
import java.io.File

/** A copy of the library as it was at [time], in milliseconds. */
data class RestorePoint(val time: Long, val mangaCount: Int, val file: File)

/** Copies of the library kept on this device, to get back what was deleted by mistake. */
@Inject
@SingleIn(AppScope::class)
class RestorePoints(
    private val context: Context,
    private val backupCreatorFactory: BackupCreator.Factory,
    private val getFavorites: GetFavorites,
) {
    private val folder = File(context.noBackupFilesDir, "restore_points")
    private val mutex = Mutex()

    private val _points = MutableStateFlow<List<RestorePoint>>(emptyList())

    /** Newest first. */
    val points = _points.asStateFlow()

    suspend fun load() = withContext(Dispatchers.IO) { _points.value = read() }

    fun isDue(now: Long = System.currentTimeMillis()): Boolean {
        val newest = read().firstOrNull() ?: return true
        // Also when the clock was set back
        return now - newest.time !in 0 until INTERVAL
    }

    /**
     * @param prune false while a point is about to be restored, as it could be the one that makes room.
     * @return whether there's a new one. An empty library isn't kept, as there'd be nothing to get back.
     */
    suspend fun save(prune: Boolean = true): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            val count = getFavorites.await().size
            if (count == 0) return@withLock false
            folder.mkdirs()
            folder.listFiles { file -> file.name.endsWith(UNFINISHED) }?.forEach { it.delete() }

            val now = System.currentTimeMillis()
            val unfinished = File(folder, "$now$UNFINISHED").apply { createNewFile() }
            backupCreatorFactory.create(isAutoBackup = false).backup(
                Uri.fromFile(unfinished),
                BackupOptions(appSettings = false, sourceSettings = false),
            )
            if (!unfinished.renameTo(File(folder, fileName(now, count)))) return@withLock false

            if (prune) {
                val all = read()
                val keep = RestorePointRules.keep(all.map { it.time }, now)
                all.filter { it.time !in keep }.forEach { it.file.delete() }
            }
            _points.value = read()
            true
        }
    }

    private fun read(): List<RestorePoint> = folder.listFiles().orEmpty()
        .mapNotNull { file ->
            val (time, count) = parseFileName(file.name) ?: return@mapNotNull null
            RestorePoint(time, count, file)
        }
        .sortedByDescending { it.time }

    companion object {
        private const val INTERVAL = 12 * 60 * 60 * 1000L
        private const val UNFINISHED = ".unfinished"
        private val FILE_NAME = """(\d+)_(\d+)\.tachibk""".toRegex()

        fun fileName(time: Long, count: Int) = "${time}_$count.tachibk"

        fun parseFileName(name: String): Pair<Long, Int>? {
            val (time, count) = FILE_NAME.matchEntire(name)?.destructured ?: return null
            return (time.toLongOrNull() ?: return null) to (count.toIntOrNull() ?: return null)
        }
    }
}

object RestorePointRules {
    private const val DAY = 24 * 60 * 60 * 1000L

    /** Everything from the last 3 days, then the last one of each day for 2 weeks, then of each week for 8 weeks. */
    fun keep(times: List<Long>, now: Long): Set<Long> = times
        .sortedDescending()
        .distinctBy { time ->
            when (now - time) {
                in Long.MIN_VALUE until 3 * DAY -> "time $time"
                in 3 * DAY until 14 * DAY -> "day ${time / DAY}"
                in 14 * DAY until 56 * DAY -> "week ${time / (7 * DAY)}"
                else -> "old"
            }
        }
        // The newest is kept however old it is
        .filterIndexed { index, time -> index == 0 || now - time < 56 * DAY }
        .toSet()
}

/** Saves a restore point when the last one has been a while. */
class RestorePointWorker(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    private val graph: AppGraph = context.metroGraph()

    @Inject private lateinit var restorePoints: RestorePoints

    override suspend fun doWork(): Result {
        graph.inject(this)
        if (!restorePoints.isDue() || BackupRestoreWorker.isRunning(context.workManager)) return Result.success()
        return try {
            restorePoints.save()
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Couldn't save a restore point" }
            Result.failure()
        }
    }

    companion object {
        private const val TAG = "RestorePoint"

        fun start(context: Context) {
            val request = OneTimeWorkRequestBuilder<RestorePointWorker>().addTag(TAG).build()
            context.workManager.enqueueUniqueWork(TAG, ExistingWorkPolicy.KEEP, request)
        }
    }
}
