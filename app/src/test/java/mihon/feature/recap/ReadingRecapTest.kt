package mihon.feature.recap

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.history.model.ReadChapter
import tachiyomi.domain.manga.model.MangaCover
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class ReadingRecapTest {

    private val zone = ZoneId.of("Africa/Harare")

    private fun read(manga: Long, at: String, minutes: Int = 5, genres: List<String> = emptyList()) = ReadChapter(
        title = "Manga $manga",
        genres = genres,
        cover = MangaCover(manga, 1, true, null, null),
        readAt = Instant.parse(at),
        readDuration = minutes.minutes.inWholeMilliseconds,
    )

    @Test
    fun `nothing read gives no recap`() {
        readingRecap(emptyList(), zone) shouldBe null
    }

    @Test
    fun `series are ordered by chapters, then by time spent`() {
        val recap = readingRecap(
            listOf(
                read(1, "2026-12-01T10:00:00Z", minutes = 1),
                read(2, "2026-12-01T10:00:00Z", minutes = 9),
                read(3, "2026-12-01T10:00:00Z", minutes = 1),
                read(3, "2026-12-01T10:00:00Z", minutes = 1),
            ),
            zone,
        )!!
        recap.topSeries.map { it.title to it.chapters }
            .shouldContainExactly("Manga 3" to 2, "Manga 2" to 1, "Manga 1" to 1)
        recap.chapters shouldBe 4
        recap.seriesCount shouldBe 3
        recap.duration shouldBe 12.minutes
    }

    @Test
    fun `only five series are listed but all are counted`() {
        val recap = readingRecap((1L..8L).map { read(it, "2026-12-01T10:00:00Z") }, zone)!!
        recap.topSeries.size shouldBe 5
        recap.seriesCount shouldBe 8
    }

    @Test
    fun `genres are counted by chapter however they are written`() {
        val recap = readingRecap(
            listOf(
                read(1, "2026-12-01T10:00:00Z", genres = listOf("Action", "action ", "")),
                read(2, "2026-12-01T10:00:00Z", genres = listOf("ROMANCE", "Comedy")),
                read(3, "2026-12-01T10:00:00Z", genres = listOf("Romance")),
                read(3, "2026-12-01T10:00:00Z", genres = listOf("Romance")),
            ),
            zone,
        )!!
        recap.topGenres.shouldContainExactly("ROMANCE", "Action", "Comedy")
    }

    @Test
    fun `days and hours are those of the reader's time zone`() {
        val recap = readingRecap(
            listOf(
                // 00:30 on Sunday the 6th in Harare
                read(1, "2026-12-05T22:30:00Z"),
                read(1, "2026-12-07T20:00:00Z"),
                read(1, "2026-12-08T20:00:00Z"),
                read(1, "2026-12-20T21:00:00Z"),
            ),
            zone,
        )!!
        recap.longestStreak shouldBe 3
        recap.biggestDay shouldBe DayOfWeek.SUNDAY
        recap.readingTime shouldBe ReadingTime.NIGHT
    }

    @Test
    fun `the first series and the biggest single day are found`() {
        val recap = readingRecap(
            listOf(
                read(2, "2026-12-03T10:00:00Z"),
                read(1, "2026-12-01T10:00:00Z", minutes = 3),
                read(2, "2026-12-03T11:00:00Z"),
                read(1, "2026-12-09T11:00:00Z", minutes = 4),
                read(2, "2026-12-03T12:00:00Z"),
            ),
            zone,
        )!!
        recap.firstSeries.title shouldBe "Manga 1"
        recap.firstSeries.chapters shouldBe 2
        recap.firstSeries.days shouldBe 2
        recap.firstSeries.duration shouldBe 7.minutes
        recap.firstDate shouldBe LocalDate.of(2026, 12, 1)
        recap.peakDate shouldBe LocalDate.of(2026, 12, 3)
        recap.peakChapters shouldBe 3
        recap.hours.sum() shouldBe 5
        recap.hours[12] shouldBe 2 // 10:00 UTC in Harare
    }

    @Test
    fun `the quiz has the top series among three, or isn't there`() {
        val two = listOf(read(1, "2026-12-01T10:00:00Z"), read(2, "2026-12-01T10:00:00Z"))
        readingRecap(two, zone)!!.choices shouldBe emptyList()
        val recap = readingRecap(two + read(3, "2026-12-01T10:00:00Z") + read(3, "2026-12-01T10:00:00Z"), zone)!!
        recap.choices.map { it.title }.shouldContainExactly("Manga 1", "Manga 2", "Manga 3")
        recap.topSeries.first().title shouldBe "Manga 3"
    }

    @Test
    fun `moments are weeks from Monday, or months`() {
        val read = listOf(
            read(1, "2026-11-30T10:00:00Z"),
            read(2, "2026-12-06T10:00:00Z"),
            read(2, "2026-12-06T11:00:00Z"),
            read(1, "2026-12-07T10:00:00Z"),
        )
        readingRecap(read, zone, byWeek = true)!!.moments.map { Triple(it.start, it.series.title, it.chapters) }
            .shouldContainExactly(
                Triple(LocalDate.of(2026, 11, 30), "Manga 2", 3),
                Triple(LocalDate.of(2026, 12, 7), "Manga 1", 1),
            )
        readingRecap(read, zone)!!.moments.map { Triple(it.start, it.series.title, it.chapters) }
            .shouldContainExactly(
                Triple(LocalDate.of(2026, 11, 1), "Manga 1", 1),
                Triple(LocalDate.of(2026, 12, 1), "Manga 2", 3),
            )
    }

    @Test
    fun `reading status follows how chapters are spread`() {
        fun status(vararg chapters: Int, days: Int = 1) = readingRecap(
            chapters.flatMapIndexed { manga, count ->
                List(count) { read(manga + 1L, "2026-12-%02dT10:00:00Z".format(it % days * 2 + 1)) }
            },
            zone,
        )!!.status
        status(6, 4) shouldBe ReadingStatus.EXCLUSIVE
        status(4, 4, 4, 1) shouldBe ReadingStatus.TRIANGLE
        status(*IntArray(15) { 1 }) shouldBe ReadingStatus.PLAYING
        status(3, 3, 3, 3, 3) shouldBe ReadingStatus.FAST
        status(3, 3, 3, 3, 3, days = 3) shouldBe ReadingStatus.COMPLICATED
        val daily = (1..8).flatMap { day -> List(2) { read(it + 1L, "2026-12-0${day}T10:00:00Z") } }
        readingRecap(daily, zone)!!.status shouldBe ReadingStatus.COMMITTED
    }

    @Test
    fun `the place comes from the first genre that has one`() {
        ReadingPlace.of(listOf("Webtoon", "Sci-Fi", "Romance")) shouldBe ReadingPlace.STATION
        ReadingPlace.of(emptyList()) shouldBe ReadingPlace.TRAIN
    }

    @Test
    fun `a finished manga counts its first and last day`() {
        val cover = MangaCover(1, 1, true, null, null)
        val today = LocalDate.of(2026, 12, 24)
        val reads = listOf(
            Instant.parse("2026-12-23T23:00:00Z") to 60_000L, // Already the 24th in Harare
            Instant.parse("2026-12-20T10:00:00Z") to 120_000L,
        )
        val finished = finishedManga("Manga", cover, 12, reads, today, zone)
        finished.days shouldBe 5
        finished.duration shouldBe 3.minutes
        finishedManga("Manga", cover, 12, emptyList(), today, zone).days shouldBe 1
    }
}
