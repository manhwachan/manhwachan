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
}
