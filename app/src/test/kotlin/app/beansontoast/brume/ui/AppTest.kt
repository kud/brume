package app.beansontoast.brume.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.beansontoast.brume.BrumeApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The whole app, started as a phone starts it, touched as a person would. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-w412dp-h916dp-xhdpi")
class AppTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val graph by lazy { (ApplicationProvider.getApplicationContext<android.app.Application>() as BrumeApp).graph }

    @Before fun open() {
        graph.settings.setIntroSeen()
        ActivityScenario.launch(MainActivity::class.java)
        compose.waitForIdle()
    }

    private fun touch(name: String) { compose.onNode(hasText(name) or hasContentDescription(name)).performClick(); compose.waitForIdle() }
    private fun tooLoud() = compose.onNodeWithContentDescription("Too loud", substring = true)

    @Test fun `a touch on a tile plays it, and too loud is there on every tab`() {
        tooLoud().assertDoesNotExist()
        touch("Rain")
        assertTrue(graph.player.ui.value.playing)
        listOf("Breath", "Journal", "Settings", "Sounds").forEach { tab ->
            touch(tab)
            tooLoud().assertIsDisplayed()
        }
        val before = graph.player.ui.value.levels.values.single()
        tooLoud().performClick()
        assertTrue(graph.player.ui.value.levels.values.single() < before)
    }

    @Test fun `a tab keeps its place, and touching it again goes back to its first page`() {
        touch("All 15 sounds")
        compose.onNodeWithText("White").assertIsDisplayed()
        touch("Settings"); touch("Sounds")
        compose.onNodeWithText("White").assertIsDisplayed()
        touch("Sounds")
        compose.onNodeWithText("Or touch a sound, then another.").assertIsDisplayed()
    }

    @Test fun `a mix is started, kept, and found again`() {
        touch("Fireplace")
        assertEquals(1, graph.player.ui.value.sounds.size)
        compose.onNode(hasContentDescription("Now playing", substring = true)).performClick(); compose.waitForIdle()
        touch("Keep"); compose.waitUntil(5_000) { compose.onAllNodes(hasText("Kept")).fetchSemanticsNodes().isNotEmpty() }
        touch("Sounds"); touch("Mixes")
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription("Fire. ", substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }
}
