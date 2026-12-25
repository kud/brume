package app.beansontoast.brume.renders

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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

    private val shots = Shots(case.startsWith("fr"), night, scale).all

    @Test fun render() {
        val dir = File(System.getenv("BRUME_RENDERS")!!, case)
        val only = System.getenv("BRUME_SHOTS")?.toRegex()
        val wanted = shots.filter { only == null || only.containsMatchIn(it.name) }
        var at by mutableIntStateOf(0)
        compose.setContent { AsSeen(case.take(2), night, scale) { key(at) { wanted[at].content() } } }
        wanted.forEachIndexed { i, shot ->
            at = i
            compose.waitForIdle()
            val bitmap = compose.runOnUiThread {
                val v = compose.activity.window.decorView
                Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { v.draw(Canvas(it)) }
            }
            writePng(bitmap, File(dir, "${shot.name}.png"))
        }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun cases() = listOf("fr", "en").flatMap { l -> listOf("night", "day").flatMap { d -> listOf("1.0", "1.3", "2.0").map { "$l-$d-$it" } } }.map { arrayOf<Any>(it) }
    }
}
