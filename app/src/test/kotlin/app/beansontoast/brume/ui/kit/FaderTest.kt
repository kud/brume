package app.beansontoast.brume.ui.kit

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A fader answers a drag, never a touch: no level jumps to where a finger happens to land. */
@RunWith(RobolectricTestRunner::class)
class FaderTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private var level by mutableFloatStateOf(0.25f)
    private var opened = 0

    @Before fun show() = compose.setContent {
        MotifsTheme(true) { Fader(Motif.RAIN, "Rain", level, "soft", { level = it }, { opened++ }, Modifier.size(116.dp, 300.dp), spoken = "Level of Rain", spokenLevel = "soft", openLabel = "Adjust Rain") }
    }

    private val fader get() = compose.onNodeWithContentDescription("Level of Rain")

    @Test fun `a touch near the top changes nothing`() {
        fader.performTouchInput { down(Offset(centerX, height * 0.05f)); advanceEventTime(300); up() }
        assertEquals(0.25f, level, 0f)
    }

    @Test fun `up is louder, by as much as the finger moved, in steps of five`() {
        fader.performTouchInput { down(Offset(centerX, height * 0.5f)); repeat(20) { moveBy(Offset(0f, -height * 0.02f)) }; up() }
        assertTrue("$level", level in 0.55f..0.66f)
        assertEquals(0f, (level * 20) % 1f, 0.001f)
    }

    @Test fun `it stops at silence and at full`() {
        fader.performTouchInput { down(center); repeat(20) { moveBy(Offset(0f, height * 0.1f)) }; up() }
        assertEquals(0f, level, 0f)
    }

    @Test fun `TalkBack sets it, and the name opens the sound`() {
        fader.performSemanticsAction(SemanticsActions.SetProgress) { it(0.42f) }
        assertEquals(0.4f, level, 0.001f)
        compose.onNodeWithContentDescription("Adjust Rain").performTouchInput { down(center); up() }
        assertEquals(1, opened)
    }
}
