package app.beansontoast.brume.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.renders.AsSeen
import app.beansontoast.brume.renders.Shots
import app.beansontoast.brume.ui.kit.Link
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * On a small phone (360x780) and, in [ReachOnATallPhone], a larger one, in French, at text sizes 1.0, 1.3 and 2.0: everything that can be
 * touched can be brought whole onto the screen, no word is cut, and « Too loud » is there without
 * scrolling whenever something sounds. `probe` cases show that each check can fail.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h780dp-xhdpi")
open class ReachTest(private val scale: Float) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val shots = Shots(fr = true, night = true, scale = scale).all.filterNot { it.name.startsWith("kit") }

    @Test fun `every action can be reached and no word is cut`() {
        var at by mutableIntStateOf(0)
        compose.setContent { AsSeen("fr", true, scale) { key(at) { shots[at].content() } } }
        val found = shots.indices.flatMap { i ->
            at = i
            compose.waitForIdle()
            (cutWords() + outOfReach() + tooLoudMissing(shots[i].sounding)).map { "${shots[i].name}: $it" }
        }
        assertEquals("at $scale:\n" + found.joinToString("\n"), emptyList<String>(), found)
    }

    @Test fun `the checks can fail`() {
        compose.setContent {
            AsSeen("fr", true, scale) {
                Box {
                    Text("Synchronisation", Modifier.width(30.dp))
                    Link("Hors d’atteinte", {}, Modifier.offset(y = 760.dp))
                }
            }
        }
        compose.waitForIdle()
        assertTrue("${cutWords()}", cutWords().isNotEmpty())
        assertTrue("${outOfReach()}", outOfReach().isNotEmpty())
        assertTrue(tooLoudMissing(true).isNotEmpty())
    }

    private fun nodes(root: SemanticsNode = compose.onRoot(useUnmergedTree = true).fetchSemanticsNode()): List<SemanticsNode> = listOf(root) + root.children.flatMap(::nodes)

    private fun name(n: SemanticsNode) = (n.config.getOrNull(SemanticsProperties.ContentDescription) ?: n.config.getOrNull(SemanticsProperties.Text)?.map { it.text })
        ?.joinToString(" ") ?: n.children.firstNotNullOfOrNull { c -> c.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text } } ?: "?"

    private fun outOfReach(): List<String> {
        val touch = compose.onAllNodes(SemanticsMatcher("can be touched") {
            it.config.contains(SemanticsActions.OnClick) || it.config.contains(SemanticsActions.SetProgress) || it.config.contains(SemanticsActions.SetText)
        }, useUnmergedTree = true)
        val window = compose.onRoot().fetchSemanticsNode().size
        return touch.fetchSemanticsNodes().indices.mapNotNull { i ->
            runCatching { touch[i].performScrollTo() } // no scroll above it: it stands still, and must fit as it is
            compose.waitForIdle()
            val n = touch[i].fetchSemanticsNode()
            val box = n.boundsInRoot // clipped by whatever hides it
            val whole = box.height >= n.size.height - 1 && box.width >= n.size.width - 1 && box.bottom <= window.height + 1 && box.right <= window.width + 1
            val taller = n.size.height > window.height / 2 // a whole panel need only show half
            if (whole || taller && box.height > window.height / 3) null else "out of reach: « ${name(n)} » shows ${box.width.toInt()}x${box.height.toInt()} of ${n.size}"
        }
    }

    private fun cutWords(): List<String> = nodes().mapNotNull { n ->
        val words = n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text } ?: return@mapNotNull null
        val layouts = mutableListOf<TextLayoutResult>()
        n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        val l = layouts.firstOrNull() ?: return@mapNotNull null
        val text = l.layoutInput.text.text
        val broken = (0 until l.lineCount - 1).any { i -> val e = l.getLineEnd(i); e in 1 until text.length && text[e - 1].isLetterOrDigit() && text[e].isLetterOrDigit() }
        // Short of half a line of what its words need; a pixel's rounding is not a cut.
        val squeezed = l.lineCount > 0 && l.multiParagraph.height - l.size.height > (l.getLineBottom(0) - l.getLineTop(0)) / 2
        val wide = (0 until l.lineCount).any { l.getLineRight(it) - l.getLineLeft(it) > l.size.width + 2 }
        if (broken || squeezed || wide || (0 until l.lineCount).any { l.isLineEllipsized(it) }) "cut: « $words »" else null
    }

    private fun tooLoudMissing(sounding: Boolean): List<String> {
        if (!sounding) return emptyList()
        val node = nodes().firstOrNull { it.config.getOrNull(SemanticsProperties.ContentDescription)?.any { d -> d.startsWith("Trop fort") } == true }
            ?: return listOf("something sounds and « Trop fort » is not there")
        return if (node.boundsInRoot.height >= node.size.height - 1) emptyList() else listOf("« Trop fort » is half hidden")
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun cases() = listOf(1f, 1.3f, 2f).map { arrayOf<Any>(it) }
    }
}

/** The same on 412x916, where more fits side by side. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h916dp-xhdpi")
class ReachOnATallPhone(scale: Float) : ReachTest(scale) {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun cases() = ReachTest.cases()
    }
}
