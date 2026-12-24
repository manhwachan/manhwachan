package mihon.feature.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.restore.BackupRestoreWorker
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import mihon.app.di.AppGraph
import mihon.core.metro.metroGraph
import mihon.feature.social.Social
import mihon.feature.sync.cloud.CloudException
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.download.service.DownloadPreferences
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

/** Syncs with the account as soon as there's a connection. */
class SyncWorker(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    private val graph: AppGraph = context.metroGraph()

    @Inject private lateinit var syncManager: SyncManager

    @Inject private lateinit var social: Social

    @Inject private lateinit var preferences: SyncPreferences

    @Inject private lateinit var downloadPreferences: DownloadPreferences

    override suspend fun doWork(): Result {
        graph.inject(this)

        if (preferences.refreshToken.get().isEmpty()) return Result.success()
        val isManual = inputData.getBoolean(MANUAL_KEY, false)
        if (!isManual && !preferences.autoSync.get()) return Result.success()
        if (BackupRestoreWorker.isRunning(context.workManager)) return Result.retry()

        running = id
        return try {
            syncManager.sync()
            preferences.lastError.set("")
            refreshProfile()
            RedownloadWorker.start(context, downloadPreferences.downloadOnlyOverWifi.get())
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: CloudException.SignedOut) {
            preferences.lastError.set(ERROR_SIGNED_OUT)
            Result.failure()
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Sync failed" }
            preferences.lastError.set(if (e is CloudException) e.message.orEmpty() else ERROR_CONNECTION)
            if (e is IOException && runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
        } finally {
            if (running == id) running = null
        }
    }

    /** The library being stored doesn't depend on this, and the next sync tries it again. */
    private suspend fun refreshProfile() {
        try {
            social.refresh()
        } catch (e: IOException) {
            logcat(LogPriority.WARN, e) { "Couldn't update the profile" }
        }
    }

    companion object {
        const val ERROR_SIGNED_OUT = "SIGNED_OUT"
        const val ERROR_CONNECTION = "CONNECTION"

        private const val TAG = "AccountSync"
        private const val TAG_PERIODIC = "AccountSync:periodic"
        private const val MANUAL_KEY = "manual"
        private const val MAX_RETRIES = 3

        @Volatile private var running: UUID? = null

        private val constraints = Constraints(requiredNetworkType = NetworkType.CONNECTED)

        fun start(context: Context, manual: Boolean = false) {
            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .addTag(TAG)
                .setConstraints(constraints)
                .setInputData(workDataOf(MANUAL_KEY to manual))
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .build()
            // One asked for by hand shouldn't wait out the retry delay of another
            val policy = when {
                manual -> ExistingWorkPolicy.REPLACE
                // It may be past what was just read, so another goes after it
                running != null -> ExistingWorkPolicy.APPEND_OR_REPLACE
                else -> ExistingWorkPolicy.KEEP
            }
            if (policy == ExistingWorkPolicy.APPEND_OR_REPLACE) running = null
            context.workManager.enqueueUniqueWork(TAG, policy, request)
        }

        fun setupPeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS)
                .addTag(TAG_PERIODIC)
                .setConstraints(constraints)
                .build()
            context.workManager.enqueueUniquePeriodicWork(TAG_PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        fun stop(context: Context) {
            context.workManager.cancelUniqueWork(TAG)
            context.workManager.cancelUniqueWork(TAG_PERIODIC)
            RedownloadWorker.stop(context)
        }
    }
}

/** Queues what's left of the account's download list once there's a connection downloads may use. */
class RedownloadWorker(context: Context, workerParams: WorkerParameters) : CoroutineWorker(context, workerParams) {

    private val graph: AppGraph = context.metroGraph()

    @Inject private lateinit var syncManager: SyncManager

    override suspend fun doWork(): Result {
        graph.inject(this)
        syncManager.queuePendingDownloads()
        return Result.success()
    }

    companion object {
        private const val TAG = "AccountRedownload"

        fun start(context: Context, onlyOverWifi: Boolean) {
            val network = if (onlyOverWifi) NetworkType.UNMETERED else NetworkType.CONNECTED
            val request = OneTimeWorkRequestBuilder<RedownloadWorker>()
                .addTag(TAG)
                .setConstraints(Constraints(requiredNetworkType = network))
                .build()
            context.workManager.enqueueUniqueWork(TAG, ExistingWorkPolicy.REPLACE, request)
        }

        fun stop(context: Context) {
            context.workManager.cancelUniqueWork(TAG)
        }
    }
}
