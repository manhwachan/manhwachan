package mihon.feature.vault

import androidx.paging.PagingState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.repository.SourcePagingSource
import kotlin.time.Duration.Companion.seconds

/**
 * Leaves out what [pages] has for the other side of private mode.
 *
 * What still has to be looked up when a page is returned goes last on it, and has to be left out until that's done.
 *
 * @param scope where looking up goes on after a page was returned.
 */
class SortedPagingSource(
    private val pages: SourcePagingSource,
    private val titles: TitleCheck,
    private val scope: CoroutineScope,
) : SourcePagingSource() {

    private var emptyPages = 0

    override suspend fun load(params: LoadParams<Long>): LoadResult<Long, Manga> {
        if (params is LoadParams.Refresh) titles.retryFailed()
        val page = when (val result = pages.load(params)) {
            is LoadResult.Page -> result
            else -> return result
        }
        val lookups = with(titles) { scope.lookAll(page.data) }
        if (lookups.isNotEmpty()) {
            val all = scope.launch { lookups.awaitAll() }
            withTimeoutOrNull(MAX_WAIT) { all.join() }
            // Without anything to show, the next page would never be asked for
            titles.verdictsAsFlow().first { !all.isActive || page.data.any(it::isOffered) }
        }

        val verdicts = titles.verdicts()
        val (offered, others) = page.data.partition(verdicts::isOffered)
        emptyPages = if (offered.isEmpty()) emptyPages + 1 else 0
        return LoadResult.Page(
            data = offered + others.filter(verdicts::isUnsure),
            prevKey = page.prevKey,
            // Some have hundreds of pages with nothing that belongs here
            nextKey = page.nextKey.takeIf { emptyPages < MAX_EMPTY_PAGES },
        )
    }

    override fun getRefreshKey(state: PagingState<Long, Manga>): Long? = pages.getRefreshKey(state)

    private companion object {
        /** How long a page may take when some of it could be shown already. */
        val MAX_WAIT = 6.seconds
        const val MAX_EMPTY_PAGES = 8
    }
}
