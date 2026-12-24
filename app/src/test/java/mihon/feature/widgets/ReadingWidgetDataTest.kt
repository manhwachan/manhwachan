package mihon.feature.widgets

import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import mihon.presentation.widget.reading.ReadingWidgetData
import org.junit.jupiter.api.Test
import tachiyomi.domain.library.model.LibraryManga
import java.time.LocalDate
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class ReadingWidgetDataTest {

    private val today = LocalDate.of(2026, 3, 2)
    private val now = Instant.parse("2026-03-02T12:00:00Z")

    private fun daysAgo(vararg days: Long) = days.map { today.minusDays(it) }

    @Test
    fun `A streak counts back from today`() {
        ReadingWidgetData.streak(daysAgo(0, 1, 2, 4).toSet(), today) shouldBe 3
    }

    @Test
    fun `A streak isn't lost before today is over`() {
        ReadingWidgetData.streak(daysAgo(1, 2).toSet(), today) shouldBe 2
    }

    @Test
    fun `A missed day ends a streak`() {
        ReadingWidgetData.streak(daysAgo(2, 3).toSet(), today) shouldBe 0
        ReadingWidgetData.streak(emptySet(), today) shouldBe 0
    }

    @Test
    fun `The week ends today and leaves out older days`() {
        ReadingWidgetData.week(daysAgo(0, 0, 1, 6, 7), today) shouldBe listOf(1, 0, 0, 0, 0, 1, 2)
    }

    @Test
    fun `The suggestion is something unread that isn't being read`() {
        val library = listOf(manga(1, unread = 0), manga(2, unread = 5), manga(3, unread = 5))
        (0L..20L).map { suggest(library, it, reading = 2) }.toSet() shouldBe setOf(3L)
    }

    @Test
    fun `The suggestion prefers what was never started or was left a while ago`() {
        val library = listOf(
            manga(1, unread = 5, lastRead = now - 1.days),
            manga(2, unread = 5, lastRead = now - 30.days),
            manga(3, unread = 5),
        )
        (0L..50L).map { suggest(library, it) }.toSet() shouldBe setOf(2L, 3L)
    }

    @Test
    fun `The suggestion falls back to what was read lately, and to nothing`() {
        suggest(listOf(manga(1, unread = 5, lastRead = now - 1.days))) shouldBe 1L
        suggest(listOf(manga(1, unread = 0))) shouldBe null
        suggest(emptyList()) shouldBe null
    }

    @Test
    fun `The suggestion stays the same all day, however the library is ordered`() {
        val library = (1L..30L).map { manga(it, unread = 1) }
        suggest(library.reversed()) shouldBe suggest(library)
    }

    private fun suggest(library: List<LibraryManga>, day: Long = 0, reading: Long? = null) =
        ReadingWidgetData.suggestion(library, reading, day, leftBefore = now - 14.days)?.id

    private fun manga(id: Long, unread: Long, lastRead: Instant? = null): LibraryManga {
        val manga = mockk<LibraryManga>()
        every { manga.id } returns id
        every { manga.unreadCount } returns unread
        every { manga.hasStarted } returns (lastRead != null)
        every { manga.lastRead } returns lastRead
        return manga
    }
}
