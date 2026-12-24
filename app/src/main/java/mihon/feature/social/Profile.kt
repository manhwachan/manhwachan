package mihon.feature.social

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import mihon.feature.recap.readingRecap
import tachiyomi.domain.history.model.ReadChapter
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.time.toJavaInstant

/**
 * What an account shows of itself. Everything in here can be read by whoever can see the profile, so what the user
 * chose not to show is never put in: see [withReading].
 */
@Immutable
@Serializable
data class Profile(
    val handle: String = "",
    val name: String = "",
    val bio: String = "",
    val likes: String = "",
    val dislikes: String = "",
    val avatar: String = Character.BOOK.id,
    /** An image chosen by the user in place of [avatar], as text: see [profilePhoto]. */
    val photo: String = "",
    val color: Int = 0,
    val frame: Int = 0,
    val public: Boolean = false,
    val twin: Boolean = false,
    val showGenres: Boolean = true,
    val showSeries: Boolean = false,
    val showStats: Boolean = true,
    val showReading: Boolean = false,
    val genres: List<String> = emptyList(),
    /** [genres] as they are compared with those of others. */
    val tags: List<String> = emptyList(),
    val series: List<String> = emptyList(),
    val chapters: Int = 0,
    val seriesCount: Int = 0,
    val streak: Int = 0,
    /** A digit from 0 to 4 for how much was read on each of the last [ACTIVITY_DAYS] days. */
    val days: String = "",
    val reading: String = "",
    val updatedAt: String = "",
) {
    companion object {
        const val ACTIVITY_DAYS = 112
        const val NAME_LENGTH = 30
        const val BIO_LENGTH = 160
        const val TASTE_LENGTH = 140

        /** Twins and friends are loaded together, so each has to stay small. */
        const val PHOTO_LENGTH = 16_000
        val HANDLE = Regex("[a-z0-9_]{3,20}")
    }
}

/** What others get to see on the profile itself. Twins also compare genres that aren't shown on it. */
fun Profile.asShown(): Profile = if (showGenres) this else copy(genres = emptyList(), tags = emptyList())

/** This profile with what was [read] in the past year, as far as it's to be shown or compared. */
fun Profile.withReading(read: List<ReadChapter>, zone: ZoneId, today: LocalDate): Profile {
    val recap = readingRecap(read, zone)
    // Being found by readers with the same taste takes a taste to compare
    val genres = recap?.topGenres.orEmpty().map { it.take(60) }.takeIf { showGenres || twin }.orEmpty()
    return copy(
        genres = genres,
        tags = genres.map { it.lowercase() },
        series = recap?.topSeries.orEmpty().map { it.title.take(200) }.takeIf { showSeries }.orEmpty(),
        chapters = recap?.chapters?.takeIf { showStats } ?: 0,
        seriesCount = recap?.seriesCount?.takeIf { showStats } ?: 0,
        streak = recap?.longestStreak?.takeIf { showStats } ?: 0,
        days = if (showStats) activity(read, zone, today) else "",
        reading = read.maxByOrNull { it.readAt }?.title?.take(200)?.takeIf { showReading }.orEmpty(),
    )
}

/** The digits of [Profile.days], oldest day first. */
internal fun activity(read: List<ReadChapter>, zone: ZoneId, today: LocalDate): String {
    val counts = IntArray(Profile.ACTIVITY_DAYS)
    read.forEach { chapter ->
        val ago = ChronoUnit.DAYS.between(chapter.readAt.toJavaInstant().atZone(zone).toLocalDate(), today).toInt()
        if (ago in counts.indices) counts[counts.lastIndex - ago]++
    }
    return counts.joinToString("") {
        when (it) {
            0 -> "0"
            in 1..2 -> "1"
            in 3..5 -> "2"
            in 6..11 -> "3"
            else -> "4"
        }
    }
}

@Immutable
data class Person(val id: String, val profile: Profile)

@Immutable
data class Twin(
    val person: Person,
    val match: Int,
    val sharedGenres: List<String>,
    val sharedSeries: List<String>,
)

/** Everyone in [others] who shares a genre with [mine], the closest taste first. */
fun rankTwins(mine: Profile, others: List<Person>): List<Twin> = others
    .mapNotNull { person ->
        val theirs = person.profile
        val shared = mine.tags.filter { it in theirs.tags }
        if (shared.isEmpty()) return@mapNotNull null
        // A genre counts for more the higher it is on both lists
        val genres = shared.sumOf { weight(mine.tags, it) + weight(theirs.tags, it) } /
            (mine.tags.sumOf { weight(mine.tags, it) } + theirs.tags.sumOf { weight(theirs.tags, it) })
        val series = theirs.series.filter { title -> mine.series.any { it.equals(title, ignoreCase = true) } }
        val match = genres + (1 - genres) * 0.25 * series.size
        Twin(
            person = person,
            match = (match * 100).toInt().coerceIn(1, 99),
            sharedGenres = theirs.genres.filter { it.lowercase() in shared },
            sharedSeries = series,
        )
    }
    .sortedWith(compareByDescending<Twin> { it.match }.thenBy { it.person.id })

private fun weight(tags: List<String>, tag: String): Double = (tags.size - tags.indexOf(tag)).toDouble()
