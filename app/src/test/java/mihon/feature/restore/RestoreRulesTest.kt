package mihon.feature.restore

import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupHistory
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupTracking
import eu.kanade.tachiyomi.data.backup.restore.RestoreOptions
import eu.kanade.tachiyomi.data.backup.restore.restorers.CombineRules
import eu.kanade.tachiyomi.data.backup.restore.restorers.MangaRestorer
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.backup.model.RestoredManga
import tachiyomi.domain.backup.repository.RestoreRepository
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.repository.MangaRepository
import kotlin.time.Instant

class RestoreRulesTest {

    private val day = 24 * 60 * 60 * 1000L
    private val now = 20_000 * day

    private fun backup(url: String = "/a", favorite: Boolean = true) = BackupManga(
        source = 1,
        url = url,
        title = url,
        favorite = favorite,
        dateAdded = 5,
        notes = "theirs",
        categories = listOf(0),
        chapters = listOf(BackupChapter("/c", "c", read = true, bookmark = true, lastPageRead = 9)),
        history = listOf(BackupHistory("/c", 100, 200)),
        tracking = listOf(BackupTracking(syncId = 1, libraryId = 1)),
    )

    /** What reaches the database for a manga that's in [mine] here, and in "Theirs" in the backup. */
    private suspend fun restore(mine: List<Category>?, isShared: Boolean, combine: Boolean = true): RestoredManga {
        val theirs = Category(id = 7, name = "Theirs", order = 1, flags = 0)
        val repository = mockk<RestoreRepository>(relaxed = true)
        val getCategories = mockk<GetCategories>()
        val mangaRepository = mockk<MangaRepository>()
        coEvery { getCategories.await() } returns mine.orEmpty() + theirs
        coEvery { getCategories.await(3) } returns mine.orEmpty()
        coEvery { mangaRepository.getMangaByUrlAndSourceId(any(), any()) } returns
            mine?.let { Manga.create().copy(id = 3, favoriteAt = Instant.fromEpochMilliseconds(5)) }

        MangaRestorer(repository, getCategories, mockk(relaxed = true), mangaRepository)
            .restore(listOf(backup()), listOf(BackupCategory("Theirs", 0)), combine, isShared)

        val restored = slot<List<RestoredManga>>()
        coVerify { repository.restoreManga(capture(restored), any()) }
        return restored.captured.single()
    }

    private val mine = Category(id = 4, name = "Mine", order = 0, flags = 0)

    @Test
    fun `combining keeps the categories a manga is already in`() = runTest {
        restore(listOf(mine), isShared = false).categoryIds shouldBe listOf(4L, 7L)
    }

    @Test
    fun `a plain restore still replaces them`() = runTest {
        restore(listOf(mine), isShared = false, combine = false).categoryIds shouldBe listOf(7L)
    }

    @Test
    fun `someone else's backup doesn't move a manga already in the library`() = runTest {
        restore(listOf(mine), isShared = true).categoryIds.shouldBeEmpty()
    }

    @Test
    fun `a new manga goes where the backup had it`() = runTest {
        restore(null, isShared = true).categoryIds shouldBe listOf(7L)
    }

    @Test
    fun `a backup of one's own brings its progress`() = runTest {
        val restored = restore(null, isShared = false)
        restored.chapters.single().read shouldBe true
        restored.history.size shouldBe 1
    }

    @Test
    fun `someone else's progress stays out`() = runTest {
        val restored = restore(null, isShared = true)
        val chapter = restored.chapters.single()
        chapter.read shouldBe false
        chapter.bookmark shouldBe false
        chapter.lastPageRead shouldBe 0
        restored.history.shouldBeEmpty()
        restored.tracks.shouldBeEmpty()
        restored.manga.notes shouldBe ""
    }

    @Test
    fun `only the manga in someone else's library are added, as of now`() {
        val shared = CombineRules.shared(listOf(backup("/a"), backup("/b", favorite = false)), now)
        shared.map { it.url } shouldBe listOf("/a")
        shared.single().dateAdded shouldBe now
    }

    @Test
    fun `combining leaves the settings alone and survives being queued`() {
        val options = RestoreOptions.combining(isShared = true)
        options.appSettings shouldBe false
        options.sourceSettings shouldBe false
        options.extensionStores shouldBe false
        RestoreOptions.fromBooleanArray(options.asBooleanArray()) shouldBe options
        RestoreOptions.fromBooleanArray(BooleanArray(5) { true }) shouldBe RestoreOptions()
    }

    @Test
    fun `everything from the last days is kept`() {
        val times = List(6) { now - it * day / 2 }
        RestorePointRules.keep(times, now) shouldBe times.toSet()
    }

    @Test
    fun `older restore points thin out to one a day, then one a week`() {
        val daily = listOf(now - 5 * day + 1, now - 5 * day + 2)
        val weekly = List(14) { now - (20 + it) * day }
        val kept = RestorePointRules.keep(daily + weekly, now)
        (daily.first() in kept) shouldBe false
        (daily.last() in kept) shouldBe true
        weekly.count { it in kept } shouldBe weekly.distinctBy { it / (7 * day) }.size
    }

    @Test
    fun `the newest is kept however old it is`() {
        RestorePointRules.keep(listOf(now - 100 * day, now - 90 * day), now) shouldBe setOf(now - 90 * day)
    }

    @Test
    fun `file names keep the time and count`() {
        RestorePoints.parseFileName(RestorePoints.fileName(now, 12)) shouldBe (now to 12)
        RestorePoints.parseFileName("$now.unfinished") shouldBe null
    }
}
