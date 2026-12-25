package app.beansontoast.brume.playback

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import app.beansontoast.brume.BrumeApp
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.core.sound.LevelRules
import app.beansontoast.brume.core.sound.NoiseColour
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.core.sound.SoundEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ListeningTest {
    private val graph = (ApplicationProvider.getApplicationContext<Application>() as BrumeApp).graph
    private val player = graph.player
    private val listening = graph.listening
    private val rain = Sound.Recorded(Ambience.RAIN); private val fire = Sound.Recorded(Ambience.FIRE)
    private val brown = Sound.Noise(NoiseColour.BROWN); private val pink = Sound.Noise(NoiseColour.PINK)
    private val ui get() = player.ui.value

    /** Runs the engine until it is silent, as the service does. */
    private fun fallSilent() {
        val out = FloatArray(4096)
        var n = 0
        while (player.engine.state != SoundEngine.State.STOPPED && n++ < 2000) player.engine.render(out, out.size / 2)
        player.onEngineStopped()
    }

    @Test fun `silent, a touch starts that sound alone, and the next adds another`() {
        listening.touch(rain)
        assertEquals(listOf(rain), ui.sounds); assertTrue(ui.playing && ui.held)
        listening.touch(fire)
        assertEquals(listOf(rain, fire), ui.sounds)
        listening.touch(rain)
        assertEquals(listOf(fire), ui.sounds); assertTrue(ui.playing)
    }

    @Test fun `no touch ever makes a sound louder than the soft start`() {
        listOf(rain, fire, brown).forEach(listening::touch)
        assertTrue("${ui.levels}", ui.levels.values.all { it <= LevelRules.DEFAULT_LEVEL })
    }

    @Test fun `sleep starts brown and rain for 45 minutes, and keeps what is changed in it`() {
        listening.start(House.SLEEP)
        assertEquals(listOf(brown, rain), ui.sounds); assertEquals(45, ui.timerMinutes)
        listening.touch(fire); listening.setTimer(90)
        assertEquals(listOf(brown, rain, fire), listening.mixOf(House.SLEEP).sounds); assertEquals(90, listening.mixOf(House.SLEEP).timer)
        assertEquals(listOf(pink, Sound.Recorded(Ambience.SEA)), listening.mixOf(House.SETTLE).sounds)
    }

    @Test fun `a free mix changes neither sleep nor settle`() {
        listening.touch(fire); listening.setTimer(20)
        assertNull(listening.current.value)
        assertEquals(House.SLEEP.first, listening.mixOf(House.SLEEP)); assertEquals(House.SETTLE.first, listening.mixOf(House.SETTLE))
    }

    @Test fun `sleep taken apart to its last sound comes back whole`() {
        listening.start(House.SLEEP)
        listening.touch(rain); listening.touch(brown)
        assertEquals(emptyList<Sound>(), ui.sounds)
        assertTrue(listening.mixOf(House.SLEEP).sounds.isNotEmpty())
    }

    @Test fun `changing to a mix that shares nothing plays on`() {
        listening.start(House.SLEEP)
        listening.start(House.SETTLE)
        val out = FloatArray(48_000 * 2)
        player.engine.render(out, out.size / 2)
        assertEquals(SoundEngine.State.PLAYING, player.engine.state)
        assertEquals(listOf(pink, Sound.Recorded(Ambience.SEA)), ui.sounds); assertNull(ui.timerMinutes)
    }

    @Test fun `paused, the mix waits on screen, and a long time later it is over`() {
        listening.start(House.SETTLE)
        player.toggle(); fallSilent()
        assertFalse(ui.playing); assertTrue(ui.held)
        player.onReturn(android.os.SystemClock.elapsedRealtime() + 10 * 60_000)
        assertTrue(ui.held)
        player.onReturn(android.os.SystemClock.elapsedRealtime() + 31 * 60_000)
        assertFalse(ui.held)
    }

    @Test fun `too loud leaves the mix waiting, softer`() {
        listening.start(House.SETTLE)
        val before = ui.level(pink)
        player.tooLoud(); fallSilent()
        assertTrue(ui.held); assertEquals(Status.TOO_LOUD, ui.status); assertTrue(ui.level(pink) < before)
    }
}
