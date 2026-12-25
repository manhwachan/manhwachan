package mihon.feature.social

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.history.model.ReadChapter
import tachiyomi.domain.manga.model.MangaCover
import kotlin.time.Instant

class ShowcaseTest {

    private fun read(title: String, id: Long, chapters: Int) = List(chapters) {
        ReadChapter(title, emptyList(), MangaCover(id, 1, true, null, null), Instant.DISTANT_PAST, 0)
    }

    @Test
    fun `pinned ones come first, then the most read`() {
        val read = read("A", 1, 2) + read("B", 2, 9) + read("C", 3, 5)
        shelf(read, emptyList()).map { it.title }.shouldContainExactly("B", "C", "A")
        shelf(read, listOf("A", "Gone")).map { it.title to it.chapters }
            .shouldContainExactly("A" to 2, "B" to 9, "C" to 5)
        shelf((1L..30L).flatMap { read("M$it", it, 1) }, emptyList()).size shouldBe Showcase.MAX_ITEMS
    }

    @Test
    fun `a showcase with less than it says still shows`() {
        Showcase(titles = listOf("A", "B"), counts = listOf(3), covers = "x", pinned = 1).items() shouldBe listOf(
            ShowcaseItem("A", 3, "x", isPinned = true),
            ShowcaseItem("B", 0, "", isPinned = false),
        )
    }
}
