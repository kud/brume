package app.beansontoast.brume

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * One place scrolls: `ScreenBody` (ui/kit/Shell.kt), which every screen stands in, so what is taller
 * than its room can always be reached and « Too loud » and the tabs never scroll away. A scroll of
 * its own anywhere else fails here; ReachTest checks that everything can be reached.
 */
class OneScrollTest {
    private val scroll = Regex("""\b(verticalScroll|horizontalScroll)\s*\(|\b(LazyColumn|LazyRow|LazyVerticalGrid|LazyHorizontalGrid)\s*[({]""")

    /** Each line of [source] that scrolls freely, as "name:line: text". Comments and imports never count. */
    private fun scrolls(name: String, source: String): List<String> = source.lines().mapIndexedNotNull { i, line ->
        val code = line.substringBefore("//").trim()
        if (code.startsWith("*") || code.startsWith("/*") || code.startsWith("import ")) null
        else if (scroll.containsMatchIn(code)) "$name:${i + 1}: $code" else null
    }

    private val sources = listOf("src/main", "src/github", "src/fdroid").map(::File).filter { it.isDirectory }
        .flatMap { dir -> dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList() }

    @Test fun onlyScreenBodyScrolls() {
        // Guard the input: an empty set of files would pass for any rule.
        assertTrue("found ${sources.size} Kotlin files", sources.size > 30)
        assertTrue("the scan reads the screens", sources.any { it.name == "SettingsPage.kt" })
        val found = sources.flatMap { scrolls(it.name, it.readText()) }
        assertEquals("scrolling outside ScreenBody:\n" + found.joinToString("\n"), listOf("Shell.kt"), found.map { it.substringBefore(':') })
    }

    @Test fun theScanFindsAPlantedScroll() {
        val planted = """
            import androidx.compose.foundation.verticalScroll
            // A comment may say verticalScroll(state) without counting.
            fun Page() {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { }
                Row(Modifier.horizontalScroll (state)) { }
                LazyColumn { }
                HorizontalPager(pager) { }
            }
        """.trimIndent()
        assertEquals(listOf(4, 5, 6), scrolls("planted", planted).map { it.split(':')[1].toInt() })
    }
}
