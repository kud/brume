package app.beansontoast.brume.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.beansontoast.brume.BrumeApp
import app.beansontoast.brume.Modules
import app.beansontoast.brume.core.learn.Learn
import app.beansontoast.brume.playback.House
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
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

    @Test fun `a card leads to the next one, and back returns to the list`() {
        touch("Journal"); touch("Learn"); touch("Sleep")
        val first = Learn.topic(4).first()
        compose.onAllNodes(hasText(text("learn_${first.id}_title"))).onFirst().performClick(); compose.waitForIdle()
        touch("Next"); touch("Back")
        compose.onNodeWithText(text("learn_${first.id}_title")).assertIsDisplayed()
    }

    @Test fun `the search is walked to a profile, which can be opened and deleted`() {
        touch("Journal"); touch("Tinnitus"); touch("Start")
        repeat(FinderStep.entries.size - 1) { touch("Next") }
        touch("Save")
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("My sound 1")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText("My profile")).performScrollTo().performClick(); compose.waitForIdle()
        touch("Remove this profile"); touch("Remove")
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Find the sound you hear")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun `a sound of the search is cut like any other`() {
        touch("Journal"); touch("Tinnitus"); touch("Start")
        repeat(FinderStep.LEVEL.ordinal) { touch("Next") }
        compose.onNodeWithContentDescription("Volume").performSemanticsAction(SemanticsActions.SetProgress) { it(0.3f) }
        compose.waitForIdle()
        tooLoud().assertIsDisplayed().performClick(); compose.waitForIdle()
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription("Too loud", substring = true)).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("silence").assertIsDisplayed()
    }

    @Test fun `every row of the settings opens a page, and back closes it`() {
        touch("Settings")
        listOf("Activities", "Sound output", "Journal reminder", "Back up and sync", "When to see a doctor", "About").forEach { row ->
            compose.onNode(hasText(row)).performScrollTo().performClick(); compose.waitForIdle()
            touch("Back")
            compose.onNodeWithText("Night hours").assertExists()
        }
    }

    @Test fun `the icon's shortcut starts Sleep and shows it`() {
        scenario.close()
        scenario = ActivityScenario.launch(Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java).setAction(Asked.SLEEP.action))
        compose.waitForIdle()
        assertTrue(graph.player.ui.value.playing)
        assertEquals(House.SLEEP.first.layers.map { it.sound }, graph.player.ui.value.sounds)
        compose.onNodeWithText("Pause").assertIsDisplayed()
    }

    private fun text(name: String): String { val c = ApplicationProvider.getApplicationContext<android.content.Context>(); return c.getString(c.resources.getIdentifier(name, "string", c.packageName)) }
}
