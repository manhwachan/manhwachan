package mihon.feature.vault

import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.source.online.HttpSource
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import mihon.domain.extension.model.ContentWarning
import org.junit.jupiter.api.Test

class AdultSourcesTest {

    private fun extension(id: Long, name: String, warning: ContentWarning, isVague: Boolean, address: String? = null) =
        Extension.Loaded(
            name = name,
            pkgName = "eu.kanade.tachiyomi.extension.en.source$id",
            versionName = "1.4.1",
            versionCode = 1,
            libVersion = 1.4,
            lang = "en",
            contentWarning = warning,
            isShared = false,
            signatures = emptyList(),
            pkgFactory = null,
            isWarningVague = isVague,
            sources = listOf(
                mockk<HttpSource> {
                    every { this@mockk.id } returns id
                    every { this@mockk.name } returns name
                    every { baseUrl } answers { address ?: throw IllegalStateException("not set up") }
                },
            ),
        )

    @Test
    fun `sources with both are told apart from those only for adults`() {
        val sources = AdultSources.of(
            listOf(
                extension(1, "Comics", ContentWarning.SAFE, isVague = true),
                extension(2, "Comics", ContentWarning.NSFW, isVague = true, "https://comics.example"),
                extension(3, "Comics", ContentWarning.NSFW, isVague = true, "https://comics18.example"),
                extension(4, "Comics", ContentWarning.NSFW, isVague = false),
                extension(5, "Comics 18", ContentWarning.MIXED, isVague = false),
                extension(6, "Hentai Comics", ContentWarning.NSFW, isVague = true),
                extension(7, "Comics", ContentWarning.NSFW, isVague = true),
            ),
        )
        sources.only shouldBe setOf(3L, 4L, 6L)
        sources.mixed shouldBe setOf(2L, 5L, 7L)
    }
}
