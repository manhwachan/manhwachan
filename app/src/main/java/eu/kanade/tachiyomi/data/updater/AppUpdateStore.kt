package eu.kanade.tachiyomi.data.updater

import android.content.Context
import android.content.Intent
import dev.zacsweers.metro.Inject
import eu.kanade.domain.base.BasePreferences
import eu.kanade.tachiyomi.extension.util.ExtensionInstaller
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.ProgressListener
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.network.newCachelessCallWithProgress
import eu.kanade.tachiyomi.util.storage.getUriCompat
import eu.kanade.tachiyomi.util.storage.saveTo
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.time.Duration

/** Keeps the one update that's downloaded until it's installed. */
@Inject
class AppUpdateStore(
    private val context: Context,
    private val network: NetworkHelper,
    private val preferences: BasePreferences,
) {

    private val apkFile: File
        get() = File(context.externalCacheDir, "update.apk")

    fun isReady(downloadLink: String): Boolean = preferences.downloadedAppUpdate.get() == downloadLink &&
        apkFile.exists()

    suspend fun download(downloadLink: String, listener: ProgressListener) {
        // Never a half finished file under the final name, also when it's asked for twice
        val part = File(context.externalCacheDir, "update-${UUID.randomUUID()}.part")
        try {
            // The usual limit of two minutes is for pages, and would never let a slow connection finish this
            val client = network.client.newBuilder().callTimeout(Duration.ZERO).build()
            val response = client.newCachelessCallWithProgress(GET(downloadLink), listener).awaitSuccess()
            response.body.source().saveTo(part)
            preferences.downloadedAppUpdate.set("")
            apkFile.delete()
            if (!part.renameTo(apkFile)) throw IOException("Couldn't store the update")
            preferences.downloadedAppUpdate.set(downloadLink)
        } finally {
            part.delete()
        }
    }

    /** Android asks the user to confirm, and only takes updates signed with the same key. */
    fun installIntent(): Intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(apkFile.getUriCompat(context), ExtensionInstaller.APK_MIME)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
    }

    fun clear() {
        if (preferences.downloadedAppUpdate.get().isEmpty()) return
        preferences.downloadedAppUpdate.set("")
        apkFile.delete()
    }
}
