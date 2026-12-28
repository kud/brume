package app.beansontoast.brume.playback

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import app.beansontoast.brume.BrumeApp
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.core.sound.MixLayer
import app.beansontoast.brume.core.sound.NoiseColour
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.core.sound.SoundEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** On a television every sound is at full, and the levels stored for a phone stay as they were. */
@RunWith(RobolectricTestRunner::class)
class TelevisionLevelsTest {
    private val app = ApplicationProvider.getApplicationContext<BrumeApp>()
    private val brown = Sound.Noise(NoiseColour.BROWN)
    private val rain = Sound.Recorded(Ambience.RAIN)
    private val player = app.getSharedPreferences("player", Context.MODE_PRIVATE)
    private val outputs = app.getSharedPreferences("outputs", Context.MODE_PRIVATE)

    private fun open(television: Boolean) =
        Player(app, app.graph.journal, CoroutineScope(Dispatchers.Main.immediate), television)

    private fun levels(from: Map<String, *>) = from.filterValues { it is Float }

    @Test fun `every way in is at full`() {
        open(television = false).apply { setMix(listOf(MixLayer(brown))); setLevel(brown, 0.2f) }
        val tv = open(television = true)
        assertEquals("the stored mix", mapOf<Sound, Float>(brown to 1f), tv.ui.value.levels)
        tv.add(rain)
        assertEquals("a sound added", 1f, tv.ui.value.level(rain))
        tv.setMix(listOf(MixLayer(rain), MixLayer(Sound.Noise(NoiseColour.PINK))))
        assertTrue("a scene: ${tv.ui.value.levels}", tv.ui.value.levels.values.all { it == 1f })
        tv.onOutput(Output(OutputKind.OTHER, "Soundbar"))
        tv.onOutput(Output(OutputKind.SPEAKER, "Television"))
        assertTrue("another output: ${tv.ui.value.levels}", tv.ui.value.levels.values.all { it == 1f })
    }

    @Test fun `the levels stored for a phone are neither used nor written`() {
        open(television = false).apply { onOutput(Output(OutputKind.OTHER, "Soundbar")); setMix(listOf(MixLayer(brown), MixLayer(rain))); setLevel(brown, 0.2f); setLevel(rain, 0.45f) }
        val before = levels(player.all) to levels(outputs.all)
        open(television = true).apply { onOutput(Output(OutputKind.OTHER, "Soundbar")); remove(rain); add(rain); setLevel(brown, 0.1f); tooLoud(); setTimer(45) }
        assertEquals(before, levels(player.all) to levels(outputs.all))
        val phone = open(television = false)
        assertEquals(0.2f, phone.ui.value.level(brown)); assertEquals(0.45f, phone.ui.value.level(rain))
    }

    /** The tones have no television screen: left chosen by the phone's, they would play under a scene's name. */
    @Test fun `Play means the mix shown`() {
        open(television = false).selectMode(SoundEngine.Mode.TONES)
        assertEquals(SoundEngine.Mode.SOUNDS, open(television = true).ui.value.mode)
        shadowOf(Looper.getMainLooper()).idle()
    }
}
