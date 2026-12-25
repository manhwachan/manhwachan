package mihon.feature.extensions

import eu.kanade.tachiyomi.extension.model.Extension
import io.kotest.matchers.shouldBe
import mihon.domain.extension.model.ContentWarning
import mihon.domain.extension.model.ExtensionStore
import org.junit.jupiter.api.Test

class ExtensionImporterTest {

    @Test
    fun `an address without its last part is completed`() {
        ExtensionImporter.storeAddresses(" https://a.example/repo/index.min.json ") shouldBe
            listOf("https://a.example/repo/index.min.json")
        ExtensionImporter.storeAddresses("a.example/repo/") shouldBe
            listOf("https://a.example/repo/", "https://a.example/repo/index.min.json")
        ExtensionImporter.storeAddresses(" ") shouldBe emptyList()
    }

    @Test
    fun `only what isn't installed and can be read is offered, once`() {
        val available = listOf(
            extension("b", "en"),
            extension("a", "all"),
            extension("a", "all"),
            extension("installed", "en"),
            extension("french", "fr"),
            extension("hidden", "en", ContentWarning.NSFW),
        )

        ExtensionImporter.missingExtensions(
            available = available,
            installed = setOf("installed"),
            languages = setOf("en", "all"),
            contentWarnings = setOf(ContentWarning.SAFE),
        ).map { it.pkgName } shouldBe listOf("a", "b")
    }

    private fun extension(name: String, lang: String, warning: ContentWarning = ContentWarning.SAFE) =
        Extension.Available(
            name = name,
            pkgName = name,
            versionName = "1",
            versionCode = 1,
            libVersion = 1.5,
            lang = lang,
            contentWarning = warning,
            sources = emptyList(),
            apkUrl = "",
            iconUrl = "",
            store = ExtensionStore("https://a.example", "", "", "", ExtensionStore.Contact("", null), false, null),
        )
}
