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

    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before fun open() {
        graph.settings.setIntroSeen()
        scenario = ActivityScenario.launch(MainActivity::class.java)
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

    @Test fun `a meditation can be silenced, and ended, from its own page`() {
        touch("Breath"); touch("Body"); touch("Start")
        // Its bells sound even with no sound underneath, so the way to cut them is there.
        tooLoud().assertIsDisplayed().performClick()
        compose.waitForIdle()
        tooLoud().assertDoesNotExist()
        touch("End")
        compose.onNodeWithText("Start").assertIsDisplayed()
    }

    @Test fun `a session goes on behind another tab, and back ends it`() {
        touch("Breath"); touch("near and far"); touch("Start")
        touch("Journal"); touch("Breath")
        compose.onNodeWithText("End").assertIsDisplayed()
        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithText("Start").assertIsDisplayed()
    }

    @Test fun `with both practices off, the breath tab offers them back`() {
        graph.settings.setModules(app.beansontoast.brume.Modules(breath = false, meditation = false))
        touch("Breath"); touch("Turn back on")
        compose.onNodeWithText("Box").assertIsDisplayed()
        assertTrue(graph.settings.modules.value.meditation)
    }
}
