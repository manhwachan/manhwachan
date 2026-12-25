package mihon.feature.vault

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import logcat.LogPriority
import mihon.domain.source.interactor.UpdateMangaFromRemote
import mihon.domain.vault.HiddenManga
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.manga.model.Manga
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Sorts what sources offer that have things for adults and for everyone. Their lists rarely tell which is which, so the
 * details of each manga are looked up, once. Until that's done it isn't offered in the main app.
 */
@Inject
@SingleIn(AppScope::class)
class TitleCheck(
    private val hiddenManga: HiddenManga,
    private val updateMangaFromRemote: UpdateMangaFromRemote,
) {
    /** What was found out since the app was started, by id. */
    private val found = MutableStateFlow<Map<Long, Found>>(emptyMap())

    private val slots = Semaphore(AT_ONCE)
    private val slotsOfSource = ConcurrentHashMap<Long, Semaphore>()

    /** @property details null if they couldn't be loaded. */
    internal data class Found(val source: Long, val details: Manga?)

    /** What decides at one moment. */
    class Verdicts internal constructor(
        private val rules: HiddenManga.Rules,
        private val found: Map<Long, Found>,
    ) {
        fun isOffered(manga: Manga): Boolean {
            val latest = latest(manga)
            // One that couldn't be loaded might be for adults
            return rules.isOffered(latest) && (!rules.isUnsure(latest) || latest.id in found)
        }

        fun isUnsure(manga: Manga): Boolean = manga.id !in found && rules.isUnsure(manga)

        private fun latest(manga: Manga) = found[manga.id]?.details ?: manga
    }

    fun verdicts() = Verdicts(hiddenManga.rules(), found.value)

    /** Again whenever something changes for one of the [sources], or any if that's null, but not at each single one. */
    fun verdictsAsFlow(source: Long? = null): Flow<Verdicts> = combine(
        hiddenManga.rulesAsFlow(),
        found
            .map { all -> if (source == null) all else all.filterValues { it.source == source } }
            .distinctUntilChanged()
            .conflate()
            .transform {
                emit(it)
                delay(PAUSE)
            },
        ::Verdicts,
    )

    /** Those that couldn't be loaded are looked up again when they come by the next time. */
    fun retryFailed() = found.update { all -> all.filterValues { it.details != null } }

    /** Looks up those of [manga] that can't be told otherwise, and returns once that's done. */
    suspend fun look(manga: List<Manga>) = coroutineScope { lookAll(manga).awaitAll() }

    /** Without waiting for it. */
    fun CoroutineScope.lookAll(manga: List<Manga>) = verdicts().let { verdicts ->
        manga.filter(verdicts::isUnsure).map { async { look(it) } }
    }

    /** Those of [manga] to show, again as more is found out, after looking up the first ones. */
    fun offered(manga: List<Manga>, atMost: Int): Flow<List<Manga>> = channelFlow {
        val before = verdicts()
        val sure = manga.filter(before::isOffered)
        val unsure = manga.filter(before::isUnsure).take(atMost)
        if (sure.isNotEmpty() || unsure.isEmpty()) send(sure)
        if (unsure.isEmpty()) return@channelFlow
        val shown = launch {
            verdictsAsFlow().map { manga.filter(it::isOffered) }.filter { it.size > sure.size }.collect(::send)
        }
        look(unsure)
        shown.cancel()
        send(manga.filter(verdicts()::isOffered))
    }.distinctUntilChanged()

    private suspend fun look(manga: Manga) {
        slotsOfSource.getOrPut(manga.source) { Semaphore(OF_SOURCE_AT_ONCE) }.withPermit {
            slots.withPermit {
                if (manga.id in found.value) return
                val details = try {
                    withTimeoutOrNull(MAX_WAIT) { updateMangaFromRemote.details(manga) }
                } catch (e: Throwable) {
                    currentCoroutineContext().ensureActive()
                    // Extensions can throw anything
                    logcat(LogPriority.WARN, e) { "Couldn't look up manga ${manga.id}" }
                    null
                }
                found.update { it + (manga.id to Found(manga.source, details)) }
            }
        }
    }

    private companion object {
        const val AT_ONCE = 12
        const val OF_SOURCE_AT_ONCE = 4
        val MAX_WAIT = 20.seconds
        val PAUSE = 600.milliseconds
    }
}
