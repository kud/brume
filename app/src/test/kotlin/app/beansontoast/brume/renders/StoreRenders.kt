package app.beansontoast.brume.renders

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import app.beansontoast.brume.Modules
import app.beansontoast.brume.R
import app.beansontoast.brume.core.breath.Technique
import app.beansontoast.brume.core.journal.CheckIn
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.core.sound.MixLayer
import app.beansontoast.brume.core.sound.NoiseColour
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.core.sound.SoundEngine
import app.beansontoast.brume.core.sound.ToneSettings
import app.beansontoast.brume.playback.PlayerUi
import app.beansontoast.brume.ui.BreathSetup
import app.beansontoast.brume.ui.BreatheScreen
import app.beansontoast.brume.ui.BrumeTheme
import app.beansontoast.brume.ui.Fn
import app.beansontoast.brume.ui.FnFrame
import app.beansontoast.brume.ui.HomeScreen
import app.beansontoast.brume.ui.JournalScreen
import app.beansontoast.brume.ui.Land
import app.beansontoast.brume.ui.LandMood
import app.beansontoast.brume.ui.ListenActions
import app.beansontoast.brume.ui.MeditateScreen
import app.beansontoast.brume.ui.MeditationSetup
import app.beansontoast.brume.ui.MiniPlayer
import app.beansontoast.brume.ui.SoundsScreen
import app.beansontoast.brume.ui.TonesScreen
import app.beansontoast.brume.ui.fns
import app.beansontoast.brume.voice.Voice
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/**
 * Curated Fastlane / F-Droid phone screenshots in English and French (1080×2340, invented data).
 * Skipped unless `BRUME_STORE_SHOTS` names the Fastlane metadata root:
 *
 *   BRUME_STORE_SHOTS=fastlane/metadata/android ./gradlew :app:testFdroidDebugUnitTest --tests '*StoreRenders*'
 */
private val storeToday = LocalDate.of(2026, 1, 20)

private val storeMixed = PlayerUi(
    mix = listOf(
        MixLayer(Sound.Noise(NoiseColour.PINK), -0.2f),
        MixLayer(Sound.Recorded(Ambience.RAIN)),
        MixLayer(Sound.Recorded(Ambience.CAFE)),
    ),
    levels = mapOf(
        Sound.Noise(NoiseColour.PINK) to 0.35f,
        Sound.Recorded(Ambience.RAIN) to 0.50f,
        Sound.Recorded(Ambience.CAFE) to 0.25f,
    ),
    playing = true,
    timerMinutes = 45,
    timerRemainingMinutes = 38,
)

private val storeTones = PlayerUi(
    mode = SoundEngine.Mode.TONES,
    tones = ToneSettings(pitch = 6200, trims = listOf(1f, 0.85f, 0.7f, 0.6f)),
    toneLevel = 0.25f,
    playing = true,
    timerMinutes = 20,
    timerRemainingMinutes = 14,
)

private fun renderStoreShot(
    compose: androidx.compose.ui.test.junit4.AndroidComposeTestRule<*, ComponentActivity>,
    localeDir: String,
    shot: Int,
    french: Boolean,
) {
    val miniLabel = if (french) "Bruit rose + Pluie" else "Pink noise + Rain"
    val soundLabel = if (french) "Bruit brun" else "Brown noise"
    val checkIns = if (french) {
        listOf(
            CheckIn("2026-01-19", 6, 5, "Repas bruyant à midi.\n#caffeine #stress"),
            CheckIn("2026-01-18", 4, 2, "Journée calme."),
            CheckIn("2026-01-17", 5, 3, "Soirée calme, pluie douce."),
        )
    } else {
        listOf(
            CheckIn("2026-01-19", 6, 5, "Loud restaurant at lunch.\n#caffeine #stress"),
            CheckIn("2026-01-18", 4, 2, "Quiet day."),
            CheckIn("2026-01-17", 5, 3, "Calm evening, gentle rain."),
        )
    }

    val night = shot == 1 || shot == 3 || shot == 5
    val content: @Composable () -> Unit = when (shot) {
        1 -> {
            { HomeScreen(Modules().fns(), onOpen = {}, mini = { MiniPlayer(miniLabel, onPause = {}) }) }
        }
        2 -> {
            {
                FnFrame(onClose = null, onBack = {}, title = stringResource(R.string.scene_sounds), land = Land.QUIET, mood = LandMood.SETTLE) {
                    SoundsScreen(storeMixed, ListenActions(), onBack = {})
                }
            }
        }
        3 -> {
            {
                FnFrame(onClose = {}, title = stringResource(Fn.BREATHE.title), land = Land.QUIET, mood = LandMood.BREATHE) {
                    BreatheScreen(BreathSetup(technique = Technique.BOX), {}, {}, soundName = soundLabel, previewAt = 1.6)
                }
            }
        }
        4 -> {
            {
                FnFrame(onClose = {}, title = stringResource(Fn.MEDITATE.title), land = Land.QUIET, mood = LandMood.MEDITATE) {
                    MeditateScreen(MeditationSetup(), soundLabel, Voice.State.IDLE, {}, {}, previewAt = 4.0)
                }
            }
        }
        5 -> {
            {
                FnFrame(onClose = null, onBack = {}, title = stringResource(R.string.tab_tones), land = Land.SKY, mood = LandMood.TONES) {
                    TonesScreen(storeTones, ListenActions())
                }
            }
        }
        6 -> {
            {
                FnFrame(onClose = {}, title = stringResource(Fn.JOURNAL.title), land = Land.SKY) {
                    JournalScreen(checkIns, 4 * 3600 + 25 * 60, storeToday, null, { _, _, _ -> }, {})
                }
            }
        }
        else -> error("Unknown store shot: $shot")
    }

    compose.setContent {
        BrumeTheme(dark = night, night = night) { content() }
    }
    compose.waitForIdle()
    val bitmap = compose.runOnUiThread {
        val v = compose.activity.window.decorView
        Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { v.draw(Canvas(it)) }
    }
    val out = File(System.getenv("BRUME_STORE_SHOTS")!!, "$localeDir/images/phoneScreenshots/$shot.png")
    writePng(bitmap, out)
}

@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-w360dp-h780dp-xxhdpi")
class StoreRendersEn(private val shot: Int) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Before fun only() = assumeTrue(System.getenv("BRUME_STORE_SHOTS") != null)

    @Test fun render() = renderStoreShot(compose, "en-US", shot, french = false)

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "en-{0}")
        fun shots() = (1..6).map { arrayOf<Any>(it) }
    }
}

@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "fr-w360dp-h780dp-xxhdpi")
class StoreRendersFr(private val shot: Int) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Before fun only() = assumeTrue(System.getenv("BRUME_STORE_SHOTS") != null)

    @Test fun render() = renderStoreShot(compose, "fr-FR", shot, french = true)

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "fr-{0}")
        fun shots() = (1..6).map { arrayOf<Any>(it) }
    }
}
