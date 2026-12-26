package app.beansontoast.brume.renders

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.core.sound.NoiseColour
import app.beansontoast.brume.playback.PlayerUi
import app.beansontoast.brume.ui.AppStyle
import app.beansontoast.brume.ui.BrumeTheme
import app.beansontoast.brume.ui.ThemeMode
import app.beansontoast.brume.ui.tv.TV_SLEEP_PRESETS
import app.beansontoast.brume.ui.tv.TvHomeScreen
import app.beansontoast.brume.ui.tv.TvOledSanctuary
import app.beansontoast.brume.ui.tv.TvSoundScreen
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * 16:9 Google TV renders (1920×1080 at xhdpi = 960×540 dp) in French.
 * `BRUME_RENDERS=<dir> ./gradlew :app:testGithubDebugUnitTest --tests '*TvRenders*'`.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "fr-w960dp-h540dp-xhdpi")
class TvRenders(private val shot: String) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Before fun only() = assumeTrue(System.getenv("BRUME_RENDERS") != null)

    private val mix = PlayerUi(NoiseColour.BROWN, Ambience.RAIN, 0.3f, 0.45f, playing = true, timerMinutes = 45, timerRemainingMinutes = 38)

    @Test fun render() {
        when (shot) {
            "tv-home-night" -> capture(dark = true, style = AppStyle.CALQUE) {
                TvHomeScreen(
                    player = mix,
                    activeSound = "Pluie · Bruit brun",
                    clockText = "22:40",
                    themeMode = ThemeMode.DARK,
                    appStyle = AppStyle.CALQUE,
                    onTogglePlay = {},
                    onOpen = {},
                    onCycleStyle = {},
                    onCycleTheme = {},
                    still = true,
                )
            }
            "tv-home-day" -> capture(dark = false, style = AppStyle.ESTAMPE) {
                TvHomeScreen(
                    player = mix.copy(playing = false, timerRemainingMinutes = null),
                    activeSound = "Pluie sur la terrasse",
                    clockText = "16:15",
                    themeMode = ThemeMode.LIGHT,
                    appStyle = AppStyle.ESTAMPE,
                    onTogglePlay = {},
                    onOpen = {},
                    onCycleStyle = {},
                    onCycleTheme = {},
                    still = true,
                )
            }
            "tv-sleep-night" -> capture(dark = true, style = AppStyle.CALQUE) {
                TvSoundScreen(
                    isSleep = true,
                    player = mix,
                    activeSound = "Pluie · Bruit brun",
                    presets = TV_SLEEP_PRESETS,
                    onApplyPreset = {},
                    onToggleSound = {},
                    onTimer = {},
                    onTogglePlay = {},
                    onOled = {},
                    onBack = {},
                )
            }
            "tv-oled-night" -> capture(dark = true, style = AppStyle.CALQUE) {
                TvOledSanctuary(
                    playing = true,
                    activeSound = "Pluie · Bruit brun",
                    timerRemaining = 38,
                    clockText = "23:12",
                    onTogglePlay = {},
                    still = true,
                )
            }
        }
    }

    private fun capture(dark: Boolean, style: AppStyle, body: @Composable () -> Unit) {
        compose.setContent { BrumeTheme(dark = dark, night = dark, style = style) { body() } }
        compose.waitForIdle()
        val root = compose.activity.window.decorView.rootView
        val out = File(requireNotNull(System.getenv("BRUME_RENDERS"))).apply { mkdirs() }
        val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File(out, "brume-$shot.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun shots() = listOf("tv-home-night", "tv-home-day", "tv-sleep-night", "tv-oled-night").map { arrayOf(it) }
    }
}
