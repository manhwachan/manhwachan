package mihon.domain.vault

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AdultContentTest {

    @Test
    fun `genres tell, however they're written`() {
        AdultContent.isAdult("A", listOf("Drama", " SMUT ")) shouldBe true
        AdultContent.isAdult("A", listOf("19금")) shouldBe true
        AdultContent.isAdult("A", listOf("Drama", "Adventure", "Romance")) shouldBe false
        AdultContent.isAdult("A", null) shouldBe false
    }

    @Test
    fun `mature alone isn't enough, as that's also said of violence`() {
        AdultContent.isAdult("A", listOf("Mature", "Action")) shouldBe false
        AdultContent.isAdult("A", listOf("Mature", "Ecchi")) shouldBe true
        AdultContent.isAdult("A", listOf("Ecchi", "Comedy")) shouldBe false
    }

    @Test
    fun `titles and descriptions tell when the genres don't`() {
        AdultContent.isAdult("Night Lessons [R18]", emptyList()) shouldBe true
        AdultContent.isAdult("Room 18", emptyList()) shouldBe false
        AdultContent.isAdult("A", emptyList(), "Uncensored version. For readers 18+ only.") shouldBe true
        AdultContent.isAdult("A", emptyList(), "She was 18 and overslept on her first day.") shouldBe false
        AdultContent.isAdult("A", emptyList(), "An adult now, he returns after 118+ days.") shouldBe false
    }

    @Test
    fun `where there's both, only what surely isn't for adults is for everyone`() {
        AdultContent.isForEveryone("A", listOf("Action", "Harem")) shouldBe true
        AdultContent.isForEveryone("A", listOf("Action", "Mature")) shouldBe false
        AdultContent.isForEveryone("A", listOf("Comedy", "Smut")) shouldBe false
        AdultContent.isForEveryone("A [18+]", listOf("Comedy")) shouldBe false
        AdultContent.isForEveryone("A", listOf(" ")) shouldBe false
        AdultContent.isForEveryone("A", null) shouldBe false
    }

    @Test
    fun `names of sources tell when that's all they have`() {
        listOf("Toon18", "18Read", "HentaiPlace", "Adult Comics", "en.xxxtoons").forEach {
            AdultContent.isAdultName(it) shouldBe true
        }
        listOf("Manga Hub", "Heroscans", "Read2018", "Essex Comics", "Scans 180").forEach {
            AdultContent.isAdultName(it) shouldBe false
        }
    }
}
