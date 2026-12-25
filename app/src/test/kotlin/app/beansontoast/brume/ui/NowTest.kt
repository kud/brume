package app.beansontoast.brume.ui

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.Lifecycle
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
class NowTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun `coming back the next day reads the new day`() {
        var wall = LocalDateTime.of(2026, 1, 20, 23, 50)
        compose.setContent { val now by rememberNow { wall }; Text("${now.toLocalDate()}") }
        compose.onNodeWithText("2026-01-20").assertExists()
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        wall = LocalDateTime.of(2026, 1, 21, 7, 0)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        compose.onNodeWithText("2026-01-21").assertExists()
    }

    @Test fun `midnight passes while the app is on screen`() {
        var wall = LocalDateTime.of(2026, 1, 20, 23, 59, 30)
        compose.mainClock.autoAdvance = false
        compose.setContent { val now by rememberNow { wall }; Text("${now.toLocalDate()}") }
        compose.onNodeWithText("2026-01-20").assertExists()
        wall = LocalDateTime.of(2026, 1, 21, 0, 0)
        compose.mainClock.advanceTimeBy(31_000)
        compose.onNodeWithText("2026-01-21").assertExists()
    }

    @Test fun `night comes on the return to Brume, never while it is on screen`() {
        var wall = LocalDateTime.of(2026, 1, 20, 16, 0)
        compose.mainClock.autoAdvance = false
        compose.setContent { val night by rememberNightHours { wall }; Text(if (night) "night" else "day") }
        compose.onNodeWithText("day").assertExists()
        wall = LocalDateTime.of(2026, 1, 20, 23, 15)
        compose.mainClock.advanceTimeBy(120_000)
        compose.onNodeWithText("day").assertExists()
        compose.mainClock.autoAdvance = true
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        compose.onNodeWithText("night").assertExists()
    }
}
