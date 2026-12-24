package eu.kanade.tachiyomi.data.updater

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import androidx.core.content.getSystemService
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import dev.zacsweers.metro.Inject
import eu.kanade.domain.base.BasePreferences
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.network.ProgressListener
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.util.system.notify
import eu.kanade.tachiyomi.util.system.updaterEnabled
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import mihon.app.di.AppGraph
import mihon.core.metro.metroGraph
import tachiyomi.core.common.Constants
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.release.interactor.GetApplicationRelease
import tachiyomi.i18n.MR
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Looks for a new version while the app is closed, and has it ready to install by the time the user hears of it. */
class AppUpdateWorker(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    private val graph: AppGraph = context.metroGraph()

    @Inject private lateinit var checker: AppUpdateChecker

    @Inject private lateinit var store: AppUpdateStore

    @Inject private lateinit var preferences: BasePreferences

    override suspend fun doWork(): Result {
        graph.inject(this)
        return try {
            when (val result = checker.checkForUpdate()) {
                is GetApplicationRelease.Result.NewUpdate -> offer(result.release.version, result.release.downloadLink)
                else -> store.clear()
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            logcat(LogPriority.WARN, e) { "Couldn't look for an update" }
            if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
        } catch (e: HttpException) {
            // Asking again soon wouldn't help, so this waits for the next time
            logcat(LogPriority.WARN, e) { "GitHub didn't tell the latest version" }
            Result.failure()
        }
    }

    private suspend fun offer(version: String, downloadLink: String) {
        if (version == preferences.skippedAppUpdate.get()) return
        val isMetered = context.getSystemService<ConnectivityManager>()?.isActiveNetworkMetered != false
        if (!store.isReady(downloadLink) && preferences.autoDownloadAppUpdate.get() && !isMetered) {
            try {
                store.download(downloadLink, NoProgress)
            } catch (e: IOException) {
                // They can still be told about it, and download it themself
                logcat(LogPriority.WARN, e) { "Couldn't download the update" }
            }
        }
        val isReady = store.isReady(downloadLink)
        val said = "$version $isReady"
        if (preferences.notifiedAppUpdate.get() == said) return
        preferences.notifiedAppUpdate.set(said)

        val intent = if (isReady) {
            store.installIntent()
        } else {
            Intent(context, MainActivity::class.java)
                .setAction(Constants.SHORTCUT_APP_UPDATE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val name = "${context.stringResource(MR.strings.app_name)} ${version.removePrefix("v")}"
        context.notify(Notifications.ID_APP_UPDATE, Notifications.CHANNEL_APP_UPDATE) {
            setSmallIcon(R.drawable.ic_mihon)
            setContentTitle(
                if (isReady) {
                    context.stringResource(MR.strings.app_update_ready, name)
                } else {
                    context.stringResource(MR.strings.app_update_available, name)
                },
            )
            setContentText(
                context.stringResource(
                    if (isReady) MR.strings.app_update_tap_install else MR.strings.app_update_tap_download,
                ),
            )
            setContentIntent(
                PendingIntent.getActivity(
                    context,
                    0,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            setAutoCancel(true)
        }
    }

    private object NoProgress : ProgressListener {
        override fun update(bytesRead: Long, contentLength: Long, done: Boolean) = Unit
    }

    companion object {
        private const val TAG = "AppUpdate"
        private const val MAX_RETRIES = 3

        fun setup(context: Context) {
            if (!updaterEnabled) return
            val request = PeriodicWorkRequestBuilder<AppUpdateWorker>(12, TimeUnit.HOURS)
                .addTag(TAG)
                .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
                .build()
            context.workManager.enqueueUniquePeriodicWork(TAG, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
