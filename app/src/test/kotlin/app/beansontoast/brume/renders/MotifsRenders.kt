package app.beansontoast.brume.renders

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.ui.kit.Buttons
import app.beansontoast.brume.ui.kit.Choice
import app.beansontoast.brume.ui.kit.ChoiceRow
import app.beansontoast.brume.ui.kit.EntryRow
import app.beansontoast.brume.ui.kit.LocalTokens
import app.beansontoast.brume.ui.kit.Motif
import app.beansontoast.brume.ui.kit.MotifTile
import app.beansontoast.brume.ui.kit.MotifsTheme
import app.beansontoast.brume.ui.kit.PrimaryButton
import app.beansontoast.brume.ui.kit.SecondaryButton
import app.beansontoast.brume.ui.kit.SwitchRow
import app.beansontoast.brume.ui.kit.Tab
import app.beansontoast.brume.ui.kit.TabBar
import app.beansontoast.brume.ui.kit.TileState
import app.beansontoast.brume.ui.kit.TooLoud
import app.beansontoast.brume.ui.kit.TITLE_CAP
import app.beansontoast.brume.ui.kit.Type
import app.beansontoast.brume.ui.kit.capped
import app.beansontoast.brume.ui.shortLabel
import androidx.compose.ui.res.stringResource
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.Locale

/**
 * Every screen of the Motifs look on invented data: French and English, night and day, text at 1.0,
 * 1.3 and 2.0. `BRUME_RENDERS=<dir> ./gradlew :app:testGithubDebugUnitTest --tests '*MotifsRenders*'`.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h916dp-xhdpi")
class MotifsRenders(private val case: String) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Before fun only() = assumeTrue(System.getenv("BRUME_RENDERS") != null)

    private val night = "-night-" in case
    private val scale = case.substringAfterLast('-').toFloat()

    private val shots: List<Pair<String, @Composable () -> Unit>> = listOf(
        "kit-tiles" to { Tiles() },
        "kit-controls" to { Controls() },
    )

    @Composable private fun Sheet(content: @Composable BoxScope.() -> Unit) = Box(Modifier.fillMaxSize().background(LocalTokens.current.ground)) { content() }

    @Composable private fun Tiles() = Sheet {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val playing = setOf(0, 2); val sounds = Sound.all
            sounds.chunked(if (scale >= 1.3f) 2 else 3).forEachIndexed { r, line ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    line.forEachIndexed { i, s ->
                        val n = r * line.size + i
                        MotifTile(Motif.of(s), stringResource(s.shortLabel()), if (n in playing) TileState.PLAYING else if (n == 4) TileState.PAUSED else TileState.IDLE, {},
                            Modifier.weight(1f), height = 107.dp)
                    }
                }
            }
        }
    }

    @Composable private fun Controls() = Sheet {
        val fr = case.startsWith("fr")
        fun w(en: String, french: String) = if (fr) french else en
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(w("Sounds", "Sons"), style = capped(Type.title, TITLE_CAP))
            Text(w("Too loud? Pause; it stops.", "Trop fort\u202f? Pause\u202f; il s’arrête\u00a0: 4\u00a0000 Hz."), style = Type.body)
            ChoiceRow { listOf(w("Off", "Sans"), "20", "45 min", "90", w("Other", "Autre")).forEach { Choice(it, it == "45 min", {}) } }
            EntryRow(w("Output", "Sortie"), w("Headphones, centre", "Casque, centre"), {})
            SwitchRow(w("Voice", "Voix"), w("A few words, then silence", "Quelques mots, puis le silence"), true, {})
            SwitchRow(w("Buzz at each change", "Vibrer à chaque changement"), null, false, {})
            SecondaryButton(w("Save", "Enregistrer"), {}, Modifier.fillMaxWidth(), enabled = false)
        }
        Column(Modifier.align(Alignment.BottomCenter)) {
            Buttons(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
                first = { PrimaryButton("Pause", {}, it, app.beansontoast.brume.ui.kit.Glyph.PAUSE) }, second = { TooLoud({}, it) })
            TabBar(Tab.SOUNDS, {})
        }
    }

    @Test fun render() {
        val dir = File(System.getenv("BRUME_RENDERS")!!, case)
        val only = System.getenv("BRUME_SHOTS")?.toRegex()
        val wanted = shots.filter { only == null || only.containsMatchIn(it.first) }
        var at by mutableIntStateOf(0)
        compose.setContent {
            val context = LocalContext.current
            val current = LocalConfiguration.current
            val config = remember { Configuration(current).apply { setLocale(Locale.forLanguageTag(case.take(2))) } }
            val localised = remember { context.createConfigurationContext(config) }
            CompositionLocalProvider(LocalConfiguration provides config, LocalResources provides localised.resources, LocalDensity provides Density(LocalDensity.current.density, scale)) {
                MotifsTheme(night) { key(at) { wanted[at].second() } }
            }
        }
        wanted.forEachIndexed { i, (name, _) ->
            at = i
            compose.waitForIdle()
            val bitmap = compose.runOnUiThread {
                val v = compose.activity.window.decorView
                Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { v.draw(Canvas(it)) }
            }
            writePng(bitmap, File(dir, "$name.png"))
        }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun cases() = listOf("fr", "en").flatMap { l -> listOf("night", "day").flatMap { d -> listOf("1.0", "1.3", "2.0").map { "$l-$d-$it" } } }.map { arrayOf<Any>(it) }
    }
}
