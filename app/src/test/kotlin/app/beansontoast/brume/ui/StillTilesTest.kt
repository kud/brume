package app.beansontoast.brume.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.toSize
import app.beansontoast.brume.renders.AsSeen
import app.beansontoast.brume.renders.Shot
import app.beansontoast.brume.renders.Shots
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Starting a sound, or stopping it, leaves every tile where it was: the next touch lands on the sound it aimed at. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h780dp-xhdpi")
class StillTilesTest(private val lang: String, private val scale: Float) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun `tiles keep their place and size, silent or playing`() {
        val all = Shots(lang == "fr", true, scale).all
        for (page in PAGES) {
            val shots = page.map { n -> all.single { it.name == n } }
            val places = seen(shots)
            assertEquals(page.first(), if (page.first() == "home") 9 else 15, places.first().size)
            places.forEachIndexed { i, p -> assertEquals("${page.first()} then ${page[i]}, $lang $scale", places.first(), p) }
        }
    }

    private var at by mutableIntStateOf(0)
    private var held by mutableStateOf(emptyList<Shot>())
    private var set = false

    private fun seen(shots: List<Shot>): List<Map<String, Rect>> {
        compose.runOnUiThread { at = 0; held = shots }
        if (!set) { set = true; compose.setContent { AsSeen(lang, true, scale) { key(held, at) { held[at].content() } } } }
        return shots.indices.map { i ->
            compose.runOnUiThread { at = i }
            compose.waitForIdle()
            // Toggles are the tiles here, whole or partly below the fold.
            compose.onAllNodes(SemanticsMatcher("tile") { it.config.contains(SemanticsProperties.ToggleableState) }).fetchSemanticsNodes()
                .associate { it.config.getOrNull(SemanticsProperties.ContentDescription)!!.single() to Rect(it.positionInRoot, it.size.toSize()) }
        }
    }

    companion object {
        private val PAGES = listOf(listOf("home", "home-playing", "home-paused", "home-timer-over"), listOf("sounds-silent", "sounds"))
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0} {1}")
        fun cases() = listOf("fr", "en").flatMap { l -> listOf(1f, 1.3f, 2f).map { arrayOf<Any>(l, it) } }
    }
}
