package mihon.feature.social

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.history.model.ReadChapter
import tachiyomi.domain.manga.model.MangaCover
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Instant

class ProfileTest {

    private val zone = ZoneId.of("Africa/Harare")
    private val today = LocalDate.of(2026, 12, 24)

    private fun read(manga: Long, at: String) = ReadChapter(
        title = "Manga $manga",
        genres = listOf("Action"),
        cover = MangaCover(manga, 1, true, null, null),
        readAt = Instant.parse(at),
        readDuration = 1000,
    )

    private val read = listOf(read(1, "2026-12-24T08:00:00Z"), read(1, "2026-12-22T08:00:00Z"))

    @Test
    fun `what isn't to be shown is left out, also when it was shown before`() {
        val all = Profile(showGenres = true, showSeries = true, showStats = true, showReading = true)
            .withReading(read, zone, today)
        all.genres.shouldContainExactly("Action")
        all.tags.shouldContainExactly("action")
        all.series.shouldContainExactly("Manga 1")
        all.chapters shouldBe 2
        all.reading shouldBe "Manga 1"

        val none = all.copy(showGenres = false, showSeries = false, showStats = false, showReading = false)
        none.withReading(read, zone, today) shouldBe
            Profile(showGenres = false, showSeries = false, showStats = false, showReading = false)
        // A twin can't be found without genres
        val twin = none.copy(twin = true).withReading(read, zone, today)
        twin.tags.shouldContainExactly("action")
        // But the profile itself doesn't have them
        twin.asShown() shouldBe none.copy(twin = true).withReading(emptyList(), zone, today)
    }

    @Test
    fun `nothing of reading is shown by default but genres and numbers, and the profile is private`() {
        val profile = Profile().withReading(read, zone, today)
        profile.public shouldBe false
        profile.twin shouldBe false
        profile.series shouldBe emptyList()
        profile.reading shouldBe ""
    }

    @Test
    fun `activity ends today and leaves out what's older`() {
        val days = activity(read + read(1, "2026-01-01T08:00:00Z"), zone, today)
        days.length shouldBe Profile.ACTIVITY_DAYS
        days.takeLast(3) shouldBe "101"
        days.count { it != '0' } shouldBe 2
        activity(List(12) { read(1, "2026-12-24T08:00:00Z") }, zone, today).last() shouldBe '4'
    }

    @Test
    fun `twins are ordered by how much they share`() {
        fun person(id: String, vararg genres: String, series: List<String> = emptyList()) =
            Person(id, Profile(genres = genres.toList(), tags = genres.map { it.lowercase() }, series = series))

        val mine = person("me", "Action", "Romance", "Comedy", series = listOf("One")).profile
        val twins = rankTwins(
            mine,
            listOf(
                person("last", "Comedy", "Horror", "Sports"),
                person("none", "Horror"),
                person("same", "Action", "Romance", "Comedy"),
                person("series", "Comedy", "Horror", "Sports", series = listOf("one", "Two")),
            ),
        )
        twins.map { it.person.id }.shouldContainExactly("same", "series", "last")
        twins.first().match shouldBe 99
        twins[1].sharedGenres.shouldContainExactly("Comedy")
        twins[1].sharedSeries.shouldContainExactly("one")
        rankTwins(Profile(), listOf(person("other", "Action"))) shouldBe emptyList()
    }
}
