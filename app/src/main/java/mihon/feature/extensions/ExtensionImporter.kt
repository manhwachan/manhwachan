package mihon.feature.extensions

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstallStep
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import mihon.core.metro.AppCoroutineScope
import mihon.domain.extension.interactor.AddExtensionStore
import mihon.domain.extension.interactor.GetExtensionStores
import mihon.domain.extension.model.ContentWarning
import java.util.concurrent.atomic.AtomicInteger

/** @property failed the names of those that couldn't be installed, null until all of them were tried. */
data class ImportProgress(val done: Int, val total: Int, val failed: List<String>? = null) {
    val isFinished get() = failed != null
}

/** Installs whole stores of extensions inside of the app, so Android doesn't ask about each one. */
@Inject
@SingleIn(AppScope::class)
class ExtensionImporter(
    @AppCoroutineScope private val scope: CoroutineScope,
    private val extensionManager: ExtensionManager,
    private val preferences: SourcePreferences,
    private val basePreferences: BasePreferences,
    private val getExtensionStores: GetExtensionStores,
    private val addExtensionStore: AddExtensionStore,
) {
    private val mutableProgress = MutableStateFlow<ImportProgress?>(null)

    /** Nothing is installed before the user has said how. */
    var installsInApp: Boolean?
        get() = basePreferences.extensionInstaller.choice
        set(value) {
            basePreferences.extensionInstaller.choice = value
        }

    /** Of [start], which goes on after leaving the page. */
    val progress = mutableProgress.asStateFlow()

    /** Adds the store at [url] and finds what it has. Its signing key comes from there too. */
    suspend fun addStore(url: String): Result<Unit> {
        var result = Result.failure<Unit>(IllegalArgumentException(url))
        for (address in storeAddresses(url)) {
            if (getExtensionStores.get().any { it.indexUrl == address }) {
                result = Result.success(Unit)
            } else {
                result = addExtensionStore(address)
            }
            if (result.isSuccess) break
        }
        if (result.isSuccess) extensionManager.findAvailableExtensions()
        return result
    }

    suspend fun countInstalled(): Int = extensionManager.getLoadedExtensions().size

    /** Those in the user's stores that aren't installed yet, in the languages they read. */
    suspend fun findMissing(): List<Extension.Available> {
        val installed = extensionManager.getLoadedExtensions() + extensionManager.getNotLoadedExtensions()
        return missingExtensions(
            available = extensionManager.availableExtensionsFlow.value,
            installed = installed.mapTo(HashSet()) { it.pkgName },
            languages = preferences.enabledLanguages.get(),
            contentWarnings = preferences.enabledContentWarnings.get(),
        )
    }

    fun start(extensions: List<Extension.Available>) {
        if (extensions.isEmpty() || progress.value?.isFinished == false) return
        mutableProgress.value = ImportProgress(0, extensions.size)
        scope.launch {
            val failed = install(extensions) { mutableProgress.value = ImportProgress(it, extensions.size) }
            mutableProgress.value = ImportProgress(extensions.size, extensions.size, failed.map { it.name })
        }
    }

    /** Forgets about the last import once its result was seen. */
    fun clear() {
        if (progress.value?.isFinished == true) mutableProgress.value = null
    }

    /** @return the ones that couldn't be installed. */
    suspend fun install(
        extensions: List<Extension.Available>,
        onProgress: (done: Int) -> Unit,
    ): List<Extension.Available> = coroutineScope {
        val inApp = installsInApp == true
        // Android asks about them one after the other
        val slots = Semaphore(if (inApp) AT_ONCE else 1)
        val done = AtomicInteger()
        extensions
            .map { extension ->
                async {
                    val step = slots.withPermit {
                        extensionManager.installExtension(extension, privately = inApp).firstOrNull { it.isCompleted() }
                    }
                    onProgress(done.incrementAndGet())
                    extension.takeIf { step != InstallStep.Installed }
                }
            }
            .awaitAll()
            .filterNotNull()
    }

    companion object {
        private const val AT_ONCE = 4

        /** Where the store may be, for an address that was typed or copied without its last part. */
        internal fun storeAddresses(typed: String): List<String> {
            val trimmed = typed.trim()
            if (trimmed.isEmpty()) return emptyList()
            val url = if ("://" in trimmed) trimmed else "https://$trimmed"
            val file = url.substringBefore('?').substringAfterLast('/')
            return if (file.endsWith(".json") || file.endsWith(".pb") || file.endsWith(".gz")) {
                listOf(url)
            } else {
                listOf(url, "${url.trimEnd('/')}/index.min.json")
            }
        }

        internal fun missingExtensions(
            available: List<Extension.Available>,
            installed: Set<String>,
            languages: Set<String>,
            contentWarnings: Set<ContentWarning>,
        ) = available
            .filter { it.pkgName !in installed && it.contentWarning in contentWarnings }
            .filter { extension -> extension.lang in languages || extension.sources.any { it.lang in languages } }
            .distinctBy { it.pkgName }
            .sortedBy { it.name.lowercase() }
    }
}
