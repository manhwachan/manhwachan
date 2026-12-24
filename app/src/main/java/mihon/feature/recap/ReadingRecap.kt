package mihon.feature.recap

import androidx.compose.runtime.Immutable
import dev.icerock.moko.resources.StringResource
import tachiyomi.domain.history.model.ReadChapter
import tachiyomi.domain.manga.model.MangaCover
import tachiyomi.i18n.MR
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.toJavaInstant

enum class RecapPeriod(val months: Long, val label: StringResource, val intro: StringResource) {
    MONTH(1, MR.strings.recap_month, MR.strings.recap_month_intro),
    THREE_MONTHS(3, MR.strings.recap_three_months, MR.strings.recap_three_months_intro),
    YEAR(12, MR.strings.recap_year, MR.strings.recap_year_intro),
}

enum class ReadingTime(val title: StringResource, val text: StringResource) {
    MORNING(MR.strings.recap_morning, MR.strings.recap_morning_text),
    AFTERNOON(MR.strings.recap_afternoon, MR.strings.recap_afternoon_text),
    EVENING(MR.strings.recap_evening, MR.strings.recap_evening_text),
    NIGHT(MR.strings.recap_night, MR.strings.recap_night_text),
    ;

    companion object {
        fun of(hour: Int) = when (hour) {
            in 5..11 -> MORNING
            in 12..16 -> AFTERNOON
            in 17..20 -> EVENING
            else -> NIGHT
        }
    }
}

@Immutable
data class RecapSeries(
    val title: String,
    val cover: MangaCover,
    val chapters: Int,
    val duration: Duration,
    /** How many different days it was read on. */
    val days: Int,
    val since: LocalDate,
)

/** How faithful the reader was to their series. */
enum class ReadingStatus(val title: StringResource, val text: StringResource) {
    EXCLUSIVE(MR.strings.recap_exclusive, MR.strings.recap_exclusive_text),
    COMMITTED(MR.strings.recap_committed, MR.strings.recap_committed_text),
    TRIANGLE(MR.strings.recap_triangle, MR.strings.recap_triangle_text),
    PLAYING(MR.strings.recap_playing, MR.strings.recap_playing_text),
    FAST(MR.strings.recap_fast, MR.strings.recap_fast_text),
    COMPLICATED(MR.strings.recap_complicated, MR.strings.recap_complicated_text),
}

/** Where the reader's favorite genres would send them. */
enum class ReadingPlace(val title: StringResource, val noun: StringResource, vararg val genres: String) {
    ROOFTOP(
        MR.strings.recap_rooftop,
        MR.strings.recap_rooftop_noun,
        "romance",
        "shoujo",
        "shojo",
        "josei",
        "drama",
        "school life",
    ),
    CASTLE(
        MR.strings.recap_castle,
        MR.strings.recap_castle_noun,
        "fantasy",
        "isekai",
        "magic",
        "adventure",
        "historical",
    ),
    ARENA(MR.strings.recap_arena, MR.strings.recap_arena_noun, "action", "martial arts", "shounen", "shonen", "sports"),
    HOUSE(
        MR.strings.recap_house,
        MR.strings.recap_house_noun,
        "horror",
        "mystery",
        "thriller",
        "psychological",
        "supernatural",
    ),
    STATION(MR.strings.recap_station, MR.strings.recap_station_noun, "sci-fi", "science fiction", "mecha"),
    CAFE(MR.strings.recap_cafe, MR.strings.recap_cafe_noun, "slice of life", "comedy", "cooking"),
    TRAIN(MR.strings.recap_train, MR.strings.recap_train_noun),
    ;

    companion object {
        /** @param genres most read first. */
        fun of(genres: List<String>): ReadingPlace = genres.firstNotNullOfOrNull { genre ->
            entries.firstOrNull { genre.lowercase() in it.genres }
        } ?: TRAIN
    }
}

/** A week or a month of the period and what it was about. */
@Immutable
data class RecapMoment(val start: LocalDate, val series: RecapSeries, val chapters: Int)

@Immutable
data class ReadingRecap(
    val chapters: Int,
    val duration: Duration,
    val seriesCount: Int,
    val topSeries: List<RecapSeries>,
    val topGenres: List<String>,
    val readingTime: ReadingTime,
    val longestStreak: Int,
    val biggestDay: DayOfWeek,
    val firstSeries: RecapSeries,
    val firstDate: LocalDate,
    /** The one day with the most chapters. */
    val peakDate: LocalDate,
    val peakChapters: Int,
    /** Three series of which the first in [topSeries] is one, or none if there aren't as many. */
    val choices: List<RecapSeries>,
    val status: ReadingStatus,
    val place: ReadingPlace,
    /** Chapters read in each hour of the day. */
    val hours: List<Int>,
    val moments: List<RecapMoment>,
)

private const val TOP = 5
private const val CHOICES = 3

/**
 * Sums up [read], or returns null if nothing was.
 *
 * @param byWeek whether [ReadingRecap.moments] are weeks instead of months.
 */
fun readingRecap(read: List<ReadChapter>, zone: ZoneId, byWeek: Boolean = false): ReadingRecap? {
    if (read.isEmpty()) return null
    val times = read.map { it.readAt.toJavaInstant().atZone(zone) }
    val series = read.groupBy { it.cover.mangaId }.values.sortedWith(
        compareByDescending<List<ReadChapter>> { it.size }
            .thenByDescending { chapters -> chapters.sumOf { it.readDuration } }
            .thenBy { it.first().title },
    )
    val topSeries = series.take(TOP).map { it.summary(zone) }
    val dates = times.map { it.toLocalDate() }
    val peakDate = dates.mostCommon { it.toEpochDay() }.let(LocalDate::ofEpochDay)
    val longestStreak = longestStreak(dates)
    val topGenres = topGenres(read)
    val first = read.minBy { it.readAt }
    return ReadingRecap(
        chapters = read.size,
        duration = read.sumOf { it.readDuration }.milliseconds,
        seriesCount = series.size,
        topSeries = topSeries,
        topGenres = topGenres,
        readingTime = times.mostCommon { ReadingTime.of(it.hour) },
        longestStreak = longestStreak,
        biggestDay = times.mostCommon { it.dayOfWeek },
        firstSeries = series.first { it.first().cover.mangaId == first.cover.mangaId }.summary(zone),
        firstDate = first.date(zone),
        peakDate = peakDate,
        peakChapters = dates.count { it == peakDate },
        // By title, which gives nothing away
        choices = topSeries.take(CHOICES).takeIf { it.size == CHOICES }.orEmpty().sortedBy { it.title },
        status = readingStatus(series.map { it.size }, longestStreak, dates.distinct().size),
        place = ReadingPlace.of(topGenres),
        hours = times.groupingBy { it.hour }.eachCount().let { counts -> List(24) { counts[it] ?: 0 } },
        moments = moments(read, zone, byWeek),
    )
}

private fun topGenres(read: List<ReadChapter>): List<String> = read
    // Sources differ in how they write the same genre
    .flatMap { chapter -> chapter.genres.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() } }
    .groupBy { it.lowercase() }
    .entries
    .sortedWith(compareByDescending<Map.Entry<String, List<String>>> { it.value.size }.thenBy { it.key })
    .take(TOP)
    .map { it.value.first() }

private fun ReadChapter.date(zone: ZoneId): LocalDate = readAt.toJavaInstant().atZone(zone).toLocalDate()

private fun List<ReadChapter>.summary(zone: ZoneId): RecapSeries {
    val dates = map { it.date(zone) }
    return RecapSeries(
        title = first().title,
        cover = first().cover,
        chapters = size,
        duration = sumOf { it.readDuration }.milliseconds,
        days = dates.distinct().size,
        since = dates.min(),
    )
}

/** @param chapters read of each series, most first. */
private fun readingStatus(chapters: List<Int>, streak: Int, days: Int): ReadingStatus {
    val all = chapters.sum().toDouble()
    return when {
        chapters.first() / all >= 0.6 -> ReadingStatus.EXCLUSIVE
        streak >= 7 -> ReadingStatus.COMMITTED
        chapters.size >= 3 && chapters.take(3).sum() / all >= 0.75 -> ReadingStatus.TRIANGLE
        chapters.size >= 15 -> ReadingStatus.PLAYING
        all / days >= 10 -> ReadingStatus.FAST
        else -> ReadingStatus.COMPLICATED
    }
}

private fun moments(read: List<ReadChapter>, zone: ZoneId, byWeek: Boolean): List<RecapMoment> = read
    .groupBy {
        val date = it.date(zone)
        if (byWeek) date.minusDays(date.dayOfWeek.value - 1L) else date.withDayOfMonth(1)
    }
    .toSortedMap()
    .map { (start, chapters) ->
        val top = chapters.groupBy { it.cover.mangaId }.values
            .sortedWith(compareByDescending<List<ReadChapter>> { it.size }.thenBy { it.first().title })
            .first()
        RecapMoment(start, top.summary(zone), chapters.size)
    }

private fun <T, K : Comparable<K>> List<T>.mostCommon(key: (T) -> K): K =
    groupingBy(key).eachCount().entries
        .sortedWith(compareByDescending<Map.Entry<K, Int>> { it.value }.thenBy { it.key })
        .first().key

private fun longestStreak(dates: List<LocalDate>): Int {
    var longest = 0
    var current = 0
    var previous: LocalDate? = null
    dates.distinct().sorted().forEach { date ->
        current = if (previous?.plusDays(1) == date) current + 1 else 1
        longest = maxOf(longest, current)
        previous = date
    }
    return longest
}
