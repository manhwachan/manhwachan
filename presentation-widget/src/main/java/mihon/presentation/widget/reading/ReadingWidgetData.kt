package mihon.presentation.widget.reading

import tachiyomi.domain.library.model.LibraryManga
import java.time.LocalDate
import kotlin.random.Random
import kotlin.time.Instant

/** What the reading widgets show, worked out from the library and history. */
object ReadingWidgetData {

    const val WEEK = 7

    /** Days in a row with something read, up to today, or up to yesterday while today can still be added. */
    fun streak(days: Set<LocalDate>, today: LocalDate): Int {
        val last = if (today in days) today else today.minusDays(1)
        return generateSequence(last) { it.minusDays(1) }.takeWhile { it in days }.count()
    }

    /** Chapters read on each of the last 7 days, today last. */
    fun week(dates: List<LocalDate>, today: LocalDate): List<Int> {
        val counts = dates.groupingBy { it }.eachCount()
        return List(WEEK) { counts[today.minusDays((WEEK - 1L) - it)] ?: 0 }
    }

    /**
     * Something in the library to read, the same one all [day]. Prefers what was never started or was left a while
     * ago, and never suggests [reading], which the user is in the middle of.
     */
    fun suggestion(library: List<LibraryManga>, reading: Long?, day: Long, leftBefore: Instant): LibraryManga? {
        val unread = library.filter { it.unreadCount > 0 && it.id != reading }.sortedBy { it.id }
        val waiting = unread.filter { !it.hasStarted || it.lastRead.let { read -> read == null || read < leftBefore } }
        return waiting.ifEmpty { unread }.randomOrNull(Random(day))
    }
}
