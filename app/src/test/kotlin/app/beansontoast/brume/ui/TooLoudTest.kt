package app.beansontoast.brume.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import app.beansontoast.brume.Modules
import app.beansontoast.brume.R
import app.beansontoast.brume.core.breath.Technique
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.core.sound.MixLayer
import app.beansontoast.brume.core.sound.NoiseColour
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.core.sound.SoundEngine
import app.beansontoast.brume.playback.PlayerUi
import app.beansontoast.brume.renders.writePng
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * "Too loud" while a sound plays: there, readable and working on every screen that can be open then,
 * day and night, in both languages, at normal and large text. Read off the pixels drawn, since what
 * failed before was a good colour on a pale sky. With BRUME_RENDERS=<dir> it also writes each screen.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h780dp-xhdpi")
class TooLoudTest(private val screen: String, private val look: String) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val mix = PlayerUi(NoiseColour.BROWN, Ambience.RAIN, 0.3f, 0.45f, playing = true, timerMinutes = 45, timerRemainingMinutes = 38)
    private val music = PlayerUi(
        mix = listOf(MixLayer(Sound.Recorded(Ambience.KISSATEN))),
        playing = true,
        timerMinutes = 30,
        timerRemainingMinutes = 25,
    )
    private var taps = 0
    private val tap: () -> Unit = { taps++ }

    @Composable private fun Screen(night: Boolean) = when (screen) {
        "home" -> HomeScreen(Modules().fns(), onOpen = {}, mini = { MiniPlayer("Brun + Pluie", onPause = {}, onTooLoud = tap) })
        "breathe" -> BreathSession(BreathSetup(Technique.BOX).plan(), 0L, night, haptics = false, onEnd = {}, elapsed = 5.0, still = false, onTooLoud = tap)
        "meditate" -> MeditationSession(MeditationSetup(haptics = false), 0L, night, onEnd = {}, elapsed = 120.0, still = false, onTooLoud = tap)
        "sleep" -> FnFrame(onClose = {}) { SoloScene(Scene.SLEEP, mix, ListenActions(tooLoud = tap)) }
        "music" -> FnFrame(onClose = {}) { MusicScreen(music, ListenActions(tooLoud = tap), onSelectTrack = {}, onToggleTrack = {}, onOpenMixer = {}) }
        "tones" -> FnFrame(onClose = {}, land = Land.SKY) { SoloScene(Scene.TONES, mix.copy(mode = SoundEngine.Mode.TONES), ListenActions(tooLoud = tap)) }
        "tones-setup" -> FnFrame(onClose = {}, land = Land.SKY) { TonesScreen(mix.copy(mode = SoundEngine.Mode.TONES), ListenActions(tooLoud = tap)) }
        else -> error(screen)
    }

    @Test fun `is there, readable and works`() {
        val (language, time, text) = look.split("-")
        RuntimeEnvironment.setQualifiers("$language-w360dp-h780dp-xhdpi")
        val night = time == "night"
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, if (text == "large") 1.3f else 1f)) {
                BrumeTheme(dark = night, night = night) { Screen(night) }
            }
        }
        val node = compose.onNodeWithText(compose.activity.getString(R.string.action_too_loud))
        node.assertIsDisplayed()
        val box = node.fetchSemanticsNode().boundsInRoot
        val bitmap = compose.runOnUiThread {
            val v = compose.activity.window.decorView
            Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { v.draw(Canvas(it)) }
        }
        System.getenv("BRUME_RENDERS")?.let { writePng(bitmap, File(it, "too-loud/$screen-$look.png")) }
        assertTrue("whole on screen: $box", box.bottom <= bitmap.height && box.right <= bitmap.width && box.height >= 48 * 2)
        val contrast = contrast(bitmap, box.left.toInt() + 40, box.top.toInt() + 16, box.right.toInt() - 40, box.bottom.toInt() - 16)
        assertTrue("$screen $look reads at $contrast:1", contrast >= 4.5)
        node.performClick()
        assertEquals(1, taps)
    }

    /** The words against their ground: the commonest lightness, and the strongest ink that differs from it. */
    private fun contrast(b: Bitmap, x0: Int, y0: Int, x1: Int, y1: Int): Double {
        val lights = (y0 until y1).flatMap { y -> (x0 until x1).map { x -> light(b.getPixel(x, y)) } }.sorted()
        val ground = lights[lights.size / 2]
        fun ratio(l: Double) = (max(l, ground) + 0.05) / (min(l, ground) + 0.05)
        val edge = lights.size / 200
        return max(ratio(lights[edge]), ratio(lights[lights.size - 1 - edge]))
    }

    private fun light(argb: Int): Double {
        fun c(shift: Int) = ((argb shr shift and 0xFF) / 255.0).let { if (it <= 0.03928) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
        return 0.2126 * c(16) + 0.7152 * c(8) + 0.0722 * c(0)
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0} {1}")
        fun cases() = listOf("home", "breathe", "meditate", "sleep", "music", "tones", "tones-setup").flatMap { s ->
            listOf("en", "fr").flatMap { l -> listOf("day", "night").flatMap { t -> listOf("normal", "large").map { arrayOf<Any>(s, "$l-$t-$it") } } }
        }
    }
}
