package app.beansontoast.brume.playback

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import app.beansontoast.brume.BrumeApp
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.core.sound.LevelRules
import app.beansontoast.brume.core.sound.Mix
import app.beansontoast.brume.core.sound.MixLayer
import app.beansontoast.brume.core.sound.NoiseColour
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.core.sound.SoundEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.Duration

/** The device sets the loudness; Brume keeps one percentage per sound, heard only in a mix. */
@RunWith(RobolectricTestRunner::class)
class PercentagesTest {
    private val app = ApplicationProvider.getApplicationContext<BrumeApp>()
    private val brown = Sound.Noise(NoiseColour.BROWN)
    private val pink = Sound.Noise(NoiseColour.PINK)
    private val rain = Sound.Recorded(Ambience.RAIN)
    private val prefs = app.getSharedPreferences("player", Context.MODE_PRIVATE)
    private val outputs = app.getSharedPreferences("outputs", Context.MODE_PRIVATE)

    private fun open(television: Boolean = false) =
        Player(app, app.graph.journal, CoroutineScope(Dispatchers.Main.immediate), television)

    /** A phone as the version before left it: absolute levels, per sound and per output. */
    private fun before(vararg levels: Pair<Sound, Float>) {
        prefs.edit().clear().putString("mix", Mix(levels.map { MixLayer(it.first) }).encode())
            .apply { levels.forEach { (s, l) -> putFloat("level|${s.key}", l) } }.putFloat("tone_level", 0.15f).commit()
        outputs.edit().clear().putFloat("SPEAKER:|balance", 0.4f).putFloat("SPEAKER:|noise:BROWN", 0.1f).commit()
    }

    private fun fresh() { prefs.edit().clear().commit(); outputs.edit().clear().commit() }

    @Test fun `one sound plays at full, whatever was stored`() {
        before(brown to 0.2f)
        assertEquals(1f, open().ui.value.level(brown))
        assertFalse(open().ui.value.balanced)
    }

    @Test fun `stored levels come back as percentages, the loudest at 100, and nothing is lost`() {
        before(brown to 0.45f, rain to 0.3f)
        val old = prefs.all.filterKeys { it.startsWith("level|") }
        val p = open()
        assertEquals(1f, p.ui.value.level(brown), 1e-6f); assertEquals(0.85f, p.ui.value.level(rain), 1e-6f)
        p.setLevel(rain, 0.5f); p.setTimer(20)
        assertEquals(old, prefs.all.filterKeys { it.startsWith("level|") })
        val again = open()
        assertEquals(1f, again.ui.value.level(brown), 1e-6f); assertEquals(0.5f, again.ui.value.level(rain), 1e-6f)
    }

    @Test fun `a scene's own mix is migrated when it comes back`() {
        before(brown to 0.45f, rain to 0.3f)
        prefs.edit().putFloat("level|${pink.key}", 0.2f).commit()
        val p = open()
        p.setMix(listOf(MixLayer(rain), MixLayer(pink)))
        assertEquals("kept", 0.85f, p.ui.value.level(rain), 1e-6f)
        assertEquals("as far below rain as it was", 0.75f, p.ui.value.level(pink), 1e-6f)
    }

    @Test fun `a sound that was playing alone takes its old place in a scene's mix`() {
        before(pink to 0.15f)
        prefs.edit().putFloat("level|${rain.key}", 0.3f).commit()
        val p = open()
        assertEquals(1f, p.ui.value.level(pink))
        p.setMix(listOf(MixLayer(pink), MixLayer(rain)))
        assertEquals(0.85f, p.ui.value.level(pink), 1e-6f); assertEquals(1f, p.ui.value.level(rain), 1e-6f)
    }

    @Test fun `each percentage is its own, and a new sound starts at 100`() {
        fresh()
        val p = open().apply { setMix(listOf(MixLayer(brown), MixLayer(rain))); setLevel(brown, 0.4f) }
        assertEquals(1f, p.ui.value.level(rain))
        p.add(pink)
        assertEquals(listOf(0.4f, 1f, 1f), p.ui.value.sounds.map(p.ui.value::level))
        p.setLevel(pink, 0f)
        assertEquals(listOf(0.4f, 1f, 0f), p.ui.value.sounds.map(p.ui.value::level))
    }

    @Test fun `alone it is full, and its percentage comes back with a second sound`() {
        fresh()
        val p = open().apply { setMix(listOf(MixLayer(brown), MixLayer(rain))); setLevel(brown, 0.4f); remove(rain) }
        assertEquals(1f, p.ui.value.level(brown))
        p.setLevel(brown, 0.1f)
        p.add(pink)
        assertEquals(0.4f, p.ui.value.level(brown)); assertEquals(1f, p.ui.value.level(pink))
    }

    @Test fun `outputs keep their balance and change no level`() {
        fresh()
        val p = open().apply { setMix(listOf(MixLayer(brown), MixLayer(rain))); setLevel(brown, 0.4f); onOutput(Output(OutputKind.SPEAKER, null)); setBalance(0.4f) }
        p.onOutput(Output(OutputKind.WIRED, "Headphones")); p.setBalance(-0.2f)
        assertEquals(0.4f, p.ui.value.level(brown))
        p.onOutput(Output(OutputKind.SPEAKER, null))
        assertEquals(0.4f, p.ui.value.balance); assertEquals(0.4f, p.ui.value.level(brown))
    }

    @Test fun `too loud cuts, and leaves every percentage where it was`() {
        fresh()
        val p = open().apply { setMix(listOf(MixLayer(brown), MixLayer(rain))); setLevel(brown, 0.4f); play() }
        val out = FloatArray(960); repeat(400) { p.engine.render(out, 480) }
        val was = p.ui.value.levels
        p.tooLoud(); repeat(5) { p.engine.render(out, 480) }
        assertEquals(SoundEngine.State.STOPPED, p.engine.state)
        assertTrue(out.all { it == 0f })
        assertEquals(was, p.ui.value.levels)
    }

    /** Seconds the master takes to reach nine tenths, from what the engine lets through. */
    private fun rise(p: Player): Double {
        p.play()
        val out = FloatArray(960); var blocks = 0
        val top = LevelRules.gainFor(LevelRules.FULL)
        while (p.engine.effectiveGain() < top * 0.9f) { p.engine.render(out, 480); blocks++; check(blocks < 3000) }
        return blocks * 480.0 / p.engine.rate
    }

    @Test fun `after the update the first start rises slowly, once`() {
        before(brown to 0.2f)
        val p = open()
        assertTrue(rise(p) > 8)
        val out = FloatArray(960); repeat(1000) { p.engine.render(out, 480) }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        assertTrue("the next one is as usual", rise(open()) < 3.1)
    }

    @Test fun `a new phone starts as usual`() { fresh(); assertTrue(rise(open()) < 3.1) }

    @Test fun `on a television everything is at 100, and the phone's percentages are left alone`() {
        fresh()
        open().apply { setMix(listOf(MixLayer(brown), MixLayer(rain))); setLevel(brown, 0.4f) }
        val kept = prefs.all.filterValues { it is Float }
        val tv = open(television = true)
        tv.setLevel(brown, 0.1f); tv.setMix(listOf(MixLayer(brown), MixLayer(pink))); tv.add(rain); tv.tooLoud()
        assertTrue("${tv.ui.value.levels}", tv.ui.value.sounds.all { tv.ui.value.level(it) == 1f })
        assertEquals(kept, prefs.all.filterValues { it is Float })
    }

    /** The tones have no television screen: left chosen by the phone's, they would play under a scene's name. */
    @Test fun `on a television, Play means the mix shown`() {
        fresh()
        open().selectMode(SoundEngine.Mode.TONES)
        assertEquals(SoundEngine.Mode.SOUNDS, open(television = true).ui.value.mode)
    }
}
