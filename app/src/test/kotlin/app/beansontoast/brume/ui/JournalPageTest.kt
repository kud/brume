package app.beansontoast.brume.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import app.beansontoast.brume.core.journal.CheckIn
import app.beansontoast.brume.ui.kit.MotifsTheme
import app.beansontoast.brume.ui.kit.Shell
import app.beansontoast.brume.ui.kit.Tab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Invented days only. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-w412dp-h916dp-xhdpi")
class JournalPageTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val today = LocalDate.of(2026, 1, 20)
    private var days by mutableStateOf(emptyList<CheckIn>())
    private var saved: CheckIn? = null
    private var opened: LocalDate? = null

    @Before fun show() = compose.setContent {
        MotifsTheme(true) { Shell(Tab.JOURNAL, {}, false, {}, {}) {
            DayPage(today, today, days, JournalActions(day = { opened = it }, save = { d, l, r, n -> saved = CheckIn.of(d, l, r, n); days = days.filter { it.day != d.toString() } + saved!! }))
        } }
    }

    private fun scale(name: String) = compose.onNodeWithContentDescription(name)

    @Test fun `nothing is chosen for them, and both scales are needed`() {
        compose.onNodeWithText("Save").assertIsNotEnabled()
        scale("The room the sound took").performTouchInput { down(Offset(width * 4.5f / 11, centerY)); up() }
        compose.onNodeWithText("Save").assertIsNotEnabled()
        scale("Its volume").performTouchInput { down(Offset(width * 0.5f / 11, centerY)); up() }
        compose.onNodeWithText("Poor sleep").performClick()
        compose.onNodeWithText("Save").assertIsEnabled().performClick()
        assertEquals(CheckIn("2026-01-20", 0, 4, "#poor-sleep"), saved)
        compose.onNodeWithText("Saved").assertIsNotEnabled()
        // Saved, the tag leads to its card.
        compose.onNodeWithText("You noted “Poor sleep”").assertExists()
        compose.onNodeWithText("Stress").performClick()
        compose.onNodeWithText("Save").assertIsEnabled()
    }

    @Test fun `a drag slides along the scale, and TalkBack sets it`() {
        scale("The room the sound took").performTouchInput { down(Offset(width * 0.5f / 11, centerY)); repeat(10) { moveBy(Offset(width * 0.7f / 11, 0f)) }; up() }
        compose.onNodeWithText("7 out of 10").assertExists()
        scale("The room the sound took").performSemanticsAction(SemanticsActions.SetProgress) { it(2f) }
        compose.onNodeWithText("2 out of 10").assertExists()
    }

    @Test fun `a drag up the page over a scale chooses nothing`() {
        scale("Its volume").performTouchInput { down(center); repeat(10) { moveBy(Offset(0f, -20f)) }; up() }
        assertNull(saved)
        compose.onNodeWithText("5 out of 10").assertDoesNotExist()
    }

    @Test fun `a day of the week opens`() {
        compose.onNodeWithContentDescription("18 January, nothing noted").performClick()
        assertEquals(LocalDate.of(2026, 1, 18), opened)
    }
}
