package mihon.feature.sync

import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupHistory
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.jupiter.api.Test

class SyncRulesTest {

    private fun entry(
        favorite: Boolean = true,
        description: String? = null,
        chapters: List<BackupChapter> = emptyList(),
        categories: List<String> = emptyList(),
        history: List<BackupHistory> = emptyList(),
        hidden: Boolean? = null,
    ) = SyncedManga(
        BackupManga(
            source = 1,
            url = "/a",
            title = "A",
            favorite = favorite,
            description = description,
            chapters = chapters,
            history = history,
        ),
        categories,
        hidden = hidden,
    )

    private fun chapter(url: String, read: Boolean = false, page: Long = 0) =
        BackupChapter(url = url, name = url, read = read, lastPageRead = page)

    private fun state(entry: SyncedManga) =
        MangaState(1, "/a", SyncRules.fingerprint(entry), entry.manga.favorite, "t1")

    @Test
    fun `source updates don't change the fingerprint`() {
        val before = entry(chapters = listOf(chapter("/1", read = true)))
        val after = entry(description = "new", chapters = listOf(chapter("/2"), chapter("/1", read = true)))
        SyncRules.fingerprint(after) shouldBe SyncRules.fingerprint(before)
    }

    @Test
    fun `everything the user does changes the fingerprint`() {
        val prints = listOf(
            entry(),
            entry(favorite = false),
            entry(chapters = listOf(chapter("/1", read = true))),
            entry(chapters = listOf(chapter("/1", page = 3))),
            entry(categories = listOf("Reading")),
            entry(history = listOf(BackupHistory("/1", 1000, 5))),
        ).map(SyncRules::fingerprint)
        prints.toSet().size shouldBe prints.size
    }

    @Test
    fun `only a decision about being private changes the fingerprint`() {
        val prints = listOf(entry(), entry(hidden = true), entry(hidden = false))
        prints.map(SyncRules::fingerprint).toSet().size shouldBe 3
    }

    @Test
    fun `what's private stays that way unless the user changed it elsewhere`() {
        val merge = PullPlan.Merge(favorite = true)
        SyncRules.isHidden(PullPlan.TakeAccount, local = true, account = null) shouldBe true
        SyncRules.isHidden(PullPlan.TakeAccount, local = true, account = false) shouldBe false
        SyncRules.isHidden(merge, local = null, account = true) shouldBe true
        SyncRules.isHidden(merge, local = true, account = false) shouldBe true
        SyncRules.isHidden(merge, local = false, account = false) shouldBe false
        SyncRules.isHidden(merge, local = null, account = null) shouldBe null
    }

    @Test
    fun `category order doesn't matter but contents do`() {
        val print = SyncRules.fingerprint(entry(categories = listOf("a", "b")))
        SyncRules.fingerprint(entry(categories = listOf("b", "a"))) shouldBe print
        SyncRules.fingerprint(entry(categories = listOf("a\ncategory|1:b"))) shouldNotBe print
    }

    @Test
    fun `an unchanged device takes the account's copy, removals included`() {
        val local = entry()
        SyncRules.planPull(state(local), SyncRules.fingerprint(local), true, false) shouldBe PullPlan.TakeAccount
    }

    @Test
    fun `a manga removed here stays removed when it was read elsewhere`() {
        val removed = entry(favorite = false)
        SyncRules.planPull(state(entry()), SyncRules.fingerprint(removed), false, true) shouldBe PullPlan.Merge(false)
    }

    @Test
    fun `a manga removed elsewhere is removed here while keeping progress made here`() {
        val read = entry(chapters = listOf(chapter("/1", read = true)))
        SyncRules.planPull(state(entry()), SyncRules.fingerprint(read), true, false) shouldBe PullPlan.Merge(false)
    }

    @Test
    fun `the first sync never removes from the library`() {
        val local = SyncRules.fingerprint(entry())
        SyncRules.planPull(null, local, true, false) shouldBe PullPlan.Merge(true)
        SyncRules.planPull(null, local, false, true) shouldBe PullPlan.Merge(true)
        SyncRules.planPull(null, null, false, false) shouldBe PullPlan.Merge(false)
    }

    @Test
    fun `a new device can't empty the download list`() {
        SyncRules.mergeDownloads(setOf("1", "2"), emptySet(), emptySet(), true) shouldBe setOf("1", "2")
    }

    @Test
    fun `missing storage can't empty the download list`() {
        SyncRules.mergeDownloads(setOf("1", "2"), setOf("1", "2"), emptySet(), false) shouldBe setOf("1", "2")
    }

    @Test
    fun `downloading again after the storage was lost keeps the rest of the list`() {
        val account = setOf("1", "2")
        val afterLoss = SyncRules.mergeDownloads(account, account, emptySet(), false)
        // What's stored as being on the device is then nothing, as it would otherwise count as deleted here
        SyncRules.mergeDownloads(afterLoss, emptySet(), setOf("1"), true) shouldBe account
    }

    @Test
    fun `deleting a download takes only that one off the list`() {
        SyncRules.mergeDownloads(setOf("1", "2", "3"), setOf("1", "2"), setOf("2", "4"), true) shouldBe
            setOf("2", "3", "4")
    }

    @Test
    fun `payload survives storage`() {
        val original = entry(chapters = List(2000) { chapter("/chapter/$it", read = true) }, categories = listOf("x"))
        val bytes = SyncRules.compress(ProtoBuf.encodeToByteArray(SyncedManga.serializer(), original))
        val read = ProtoBuf.decodeFromByteArray(SyncedManga.serializer(), SyncRules.decompress(bytes))
        SyncRules.fingerprint(read) shouldBe SyncRules.fingerprint(original)
    }

    @Test
    fun `download list text names each manga and chapter`() {
        val text = SyncRules.downloadListText(listOf(DownloadState(7, "/a", "Title", account = setOf("/c/1"))))
        text shouldContain "# Title (1)"
        text shouldContain "7\t/c/1"
    }
}
