package app.beansontoast.brume.ui.kit

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-w412dp-h916dp-xhdpi")
class ShellTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun `on a dimmed page the first touch only brings the light back, but too loud always acts`() {
        var touched = 0; var cut = 0
        compose.setContent { MotifsTheme(true) { Shell(Tab.BREATH, {}, true, {}, { cut++ }) { Dim(0.8f); Page("") { Link("Here", { touched++ }) } } } }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Too loud", substring = true).performClick()
        assertEquals("cut in the dark", 1, cut)
        compose.onNodeWithText("Here").performClick()
        assertEquals("only woke it", 0, touched)
        compose.onNodeWithText("Here").performClick()
        assertEquals(1, touched)
    }

    @Test fun `a page swap is over in a blink, and the newest wins`() {
        var place by mutableStateOf("one")
        compose.mainClock.autoAdvance = false
        compose.setContent { MotifsTheme(true) { Pages(place, { _, _ -> 1 }) { Link(it, {}) } } }
        fun go(to: String) = compose.runOnUiThread { place = to; Snapshot.sendApplyNotifications() }
        go("two")
        compose.mainClock.advanceTimeBy(48)
        go("three")
        compose.mainClock.advanceTimeBy(160) // 70 ms to leave, and a frame at each hand-over
        compose.onNodeWithText("three").assertExists()
        compose.mainClock.advanceTimeBy(160)
        compose.onNodeWithText("three").assertIsDisplayed()
        compose.onNodeWithText("two").assertDoesNotExist()
        compose.onNodeWithText("one").assertDoesNotExist()
    }

    @Test fun `a sheet stands over the page, keeps too loud, and closes`() {
        var open by mutableStateOf(true); var cut = 0
        compose.setContent { MotifsTheme(true) { Shell(Tab.SOUNDS, {}, true, {}, { cut++ }) { Page("Behind") { Link("Under", {}) }; if (open) Sheet("Over", { open = false }) { Link("In it", {}) } } } }
        compose.waitForIdle()
        compose.onNodeWithText("In it").assertIsDisplayed()
        compose.onNodeWithText("Under").assertDoesNotExist()
        compose.onNodeWithContentDescription("Too loud", substring = true).performClick()
        assertEquals(1, cut)
        compose.onNodeWithText("Close").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("In it").assertDoesNotExist()
        compose.onNodeWithText("Under").assertIsDisplayed()
    }

    @Test fun `dimmed by day, the whole screen is in the night colours, buttons and tabs too`() {
        var page: Tokens? = null
        var dim by androidx.compose.runtime.mutableStateOf(0f)
        compose.setContent { MotifsTheme(false) { Shell(Tab.BREATH, {}, true, {}, {}) { Dim(dim); page = LocalTokens.current; Page("") { Link("Here", {}) } } } }
        compose.waitForIdle()
        assertTrue("day to begin with", !page!!.night)
        assertTrue(brightest() > 200)
        compose.runOnUiThread { dim = 0.8f }
        compose.waitForIdle()
        assertTrue(page!!.night)
        // The grounds, away from any button: the left edge, from top to bottom.
        assertTrue("a strip stays as bright as ${brightest()}", brightest() < 12)
    }

    private fun brightest(): Int = compose.runOnUiThread {
        val v = compose.activity.window.decorView
        val b = android.graphics.Bitmap.createBitmap(v.width, v.height, android.graphics.Bitmap.Config.ARGB_8888); v.draw(android.graphics.Canvas(b))
        (0 until b.height step 4).maxOf { y -> val c = b.getPixel(4, y); maxOf(android.graphics.Color.red(c), android.graphics.Color.green(c), android.graphics.Color.blue(c)) }
    }
}
