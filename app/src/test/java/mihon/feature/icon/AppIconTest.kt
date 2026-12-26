package mihon.feature.icon

import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class AppIconTest {

    private val manifest = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(File("src/main/AndroidManifest.xml")).documentElement

    private fun Element.all(tag: String) = getElementsByTagName(tag).let { list ->
        List(list.length) { list.item(it) as Element }
    }

    private fun Element.attribute(name: String) = getAttribute("android:$name")

    private fun Element.fullName() = attribute("name").let {
        if (it.startsWith(".")) "eu.kanade.tachiyomi$it" else it
    }

    private val launchers = (manifest.all("activity") + manifest.all("activity-alias")).filter { entry ->
        entry.all("category").any { it.attribute("name") == "android.intent.category.LAUNCHER" }
    }

    @Test
    fun `every icon has an entry on the home screen, and there are no others`() {
        launchers.map { it.fullName() } shouldContainExactlyInAnyOrder AppIcon.entries.map { it.entry }
        launchers.map { it.attribute("icon") }.distinct().size shouldBe AppIcon.entries.size
    }

    @Test
    fun `only the original is on after installing`() {
        launchers.filter { it.attribute("enabled") == "true" }.map { it.fullName() } shouldBe
            listOf(AppIcon.ORIGINAL.entry)
    }

    @Test
    fun `the original keeps the name that home screens know`() {
        AppIcon.ORIGINAL.entry shouldBe "eu.kanade.tachiyomi.ui.main.MainActivity"
    }

    @Test
    fun `all of them open a main screen that stays on`() {
        val target = launchers.map { it.attribute("targetActivity") }.distinct().single()
        AppIcon.entries.none { it.entry == target } shouldBe true
        manifest.all("activity").count { it.fullName() == target } shouldBe 1
    }
}
