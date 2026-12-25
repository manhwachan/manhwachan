package mihon.feature.sharing

import eu.kanade.tachiyomi.data.backup.BackupReader
import eu.kanade.tachiyomi.data.backup.BackupWriter
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupHistory
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupSharedExtension
import eu.kanade.tachiyomi.data.backup.models.BackupSharedLibrary
import eu.kanade.tachiyomi.data.backup.models.BackupTracking
import eu.kanade.tachiyomi.data.backup.restore.restorers.CombineRules
import eu.kanade.tachiyomi.extension.model.Extension
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.serialization.protobuf.ProtoBuf
import mihon.domain.extension.model.ContentWarning
import mihon.domain.extension.model.ExtensionStore
import okio.Buffer
import org.junit.jupiter.api.Test

class SharedLibraryTest {

    @Test
    fun `a shared file has the manga and extensions but nothing that was read`() {
        val inLibrary = BackupManga(
            source = 7,
            url = "/a",
            title = "A",
            chapters = listOf(BackupChapter(url = "/a/1", name = "1", read = true, bookmark = true, lastPageRead = 9)),
            history = listOf(BackupHistory("/a/1", lastRead = 5, readDuration = 60)),
            tracking = listOf(BackupTracking(syncId = 1, libraryId = 1)),
            notes = "private",
        )
        val removed = BackupManga(source = 7, url = "/b", title = "B", favorite = false)

        val buffer = Buffer()
        BackupWriter(buffer, ProtoBuf).run {
            CombineRules.shared(listOf(inLibrary, removed), now = 1).forEach(::writeEntry)
            val extension = BackupSharedExtension("pkg.a", "Source A", "https://store.example/index.pb")
            writeMetadata(Backup(emptyList(), sharedLibrary = BackupSharedLibrary(listOf(extension))))
        }

        val reader = BackupReader(buffer, ProtoBuf)
        val manga = buildList { while (reader.nextEntry()) add(reader.readEntry()) }.single()
        manga.title shouldBe "A"
        manga.chapters.single().run { Triple(read, bookmark, lastPageRead) } shouldBe Triple(false, false, 0L)
        manga.history.shouldBeEmpty()
        manga.tracking.shouldBeEmpty()
        manga.notes shouldBe ""
        reader.readMetadata().sharedLibrary!!.extensions.single().run { Triple(pkgName, name, storeUrl) } shouldBe
            Triple("pkg.a", "Source A", "https://store.example/index.pb")
    }

    @Test
    fun `other backups aren't taken for a shared library`() {
        val bytes = ProtoBuf.encodeToByteArray(Backup.serializer(), Backup(emptyList()))
        ProtoBuf.decodeFromByteArray(Backup.serializer(), bytes).sharedLibrary shouldBe null
    }

    @Test
    fun `an extension comes from the store of whoever shared it when there's a choice`() {
        val available = listOf(extension("pkg.a", "https://one"), extension("pkg.a", "https://two"))
        fun from(store: String, name: String = "pkg.a") =
            LibrarySharing.listing(BackupSharedExtension(name, "A", store), available)?.store?.indexUrl

        from("https://two") shouldBe "https://two"
        from("") shouldBe "https://one"
        from("https://one", name = "pkg.b") shouldBe null
    }

    private fun extension(pkgName: String, store: String) = Extension.Available(
        name = "A",
        pkgName = pkgName,
        versionName = "1",
        versionCode = 1,
        libVersion = 1.5,
        lang = "en",
        contentWarning = ContentWarning.entries.first(),
        sources = emptyList(),
        apkUrl = "",
        iconUrl = "",
        store = ExtensionStore(store, "", "", "", ExtensionStore.Contact("", null), false, null),
    )
}
