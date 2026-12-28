package app.beansontoast.brume.ui.tv

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.core.sound.NoiseColour
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.playback.PlayerUi
import app.beansontoast.brume.ui.BrumeTheme
import app.beansontoast.brume.ui.Fn
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The remote control: one arrow reaches an item and shows it, one OK chooses it, once. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-xhdpi")
class TvRemoteTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private var chosen = 0
    private lateinit var input: InputModeManager

    private fun show(body: @Composable () -> Unit) {
        compose.setContent {
            input = LocalInputModeManager.current
            BrumeTheme(dark = true, night = false) { body() }
        }
        compose.runOnIdle { input.requestInputMode(InputMode.Keyboard) }
        compose.waitForIdle()
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    /** Two items, one above the other: from the first, one arrow then one OK must choose the second. */
    private fun oneArrowOneOk(item: @Composable (label: String, onClick: () -> Unit) -> Unit) {
        show { Column { item("First") { chosen += 100 }; item("Rain") { chosen++ } } }
        press(Key.DirectionDown)
        compose.onNodeWithText("First").assertIsFocused()
        press(Key.DirectionDown)
        compose.onNodeWithText("Rain").assertIsFocused()
        assertEquals("an arrow chooses nothing", 0, chosen)
        press(Key.DirectionCenter)
        assertEquals("one OK, one choice", 1, chosen)
        compose.onNodeWithText("Rain").assertIsFocused()
    }

    @Test fun chip() = oneArrowOneOk { label, onClick -> TvFocusChip(label, selected = false, onClick = onClick) }

    @Test fun card() = oneArrowOneOk { label, onClick -> TvOptionCard(label, selected = false, modifier = Modifier.height(120.dp), onClick = onClick) }

    @Test fun tile() = oneArrowOneOk { label, onClick ->
        TvSanctuaryTile(Fn.SLEEP, label, "", Color.Black, Color.White, Color.White, Color.White, Color.White, Modifier.height(160.dp), onClick)
    }

    private val mix = PlayerUi(NoiseColour.BROWN, null, playing = true)

    @Test fun `on the sleep screen, one OK chooses the scene the screen opens on, then Rain in the mix`() {
        val presets = mutableListOf<TvPreset>(); val sounds = mutableListOf<Sound>()
        show { TvSoundScreen(true, mix, "Brown", TV_SLEEP_PRESETS, { presets += it }, { sounds += it }, {}, {}, {}, {}) }
        press(Key.DirectionCenter)
        assertEquals(listOf(TV_SLEEP_PRESETS[0]), presets)
        press(Key.DirectionRight); press(Key.DirectionRight)
        compose.onNode(hasText("Rain")).assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(listOf<Sound>(Sound.Recorded(Ambience.RAIN)), sounds)
    }

    @Test fun `on the dark screen, one OK is one play or pause`() {
        show { TvOledSanctuary(true, "Brown", null, "23:12", { chosen++ }, still = true) }
        press(Key.DirectionCenter)
        assertEquals(1, chosen)
        press(Key.Enter)
        assertEquals(2, chosen)
    }

    /** Volume keys belong to the television: no control may take them. */
    @Test fun `the volume keys pass through`() {
        show { TvSoundScreen(true, mix, "Brown", TV_SLEEP_PRESETS, {}, {}, {}, {}, {}, {}) }
        listOf(android.view.KeyEvent.KEYCODE_VOLUME_UP, android.view.KeyEvent.KEYCODE_VOLUME_DOWN, android.view.KeyEvent.KEYCODE_VOLUME_MUTE).forEach { code ->
            // The screen itself: above it, the window hands these keys to the system.
            val view = compose.activity.findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0)
            val taken = compose.runOnIdle { view.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, code)) }
            assertEquals("key $code was taken", false, taken)
        }
    }
}
