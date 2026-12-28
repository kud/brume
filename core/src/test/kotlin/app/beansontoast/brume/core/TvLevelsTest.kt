package app.beansontoast.brume.core

import app.beansontoast.brume.core.sound.Bell
import app.beansontoast.brume.core.sound.Loop
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.core.sound.SoundEngine
import app.beansontoast.brume.core.sound.SoundEngine.Command
import app.beansontoast.brume.core.sound.TvLevels
import app.beansontoast.brume.core.sound.ZenMusic
import org.junit.Test
import kotlin.math.abs

/** A television plays everything at full level: nothing may clip, and nothing may jump. */
class TvLevelsTest {
    private val block = 480
    private val buffer = FloatArray(block * 2)

    private fun engine() = SoundEngine(RATE, 5, headroomFollowsFades = true)

    /** A recording as loud as a file can be: every sample at full scale, one way or the other. */
    private fun loudest(sound: Sound) = (sound as? Sound.Recorded)?.let {
        val rng = app.beansontoast.brume.core.rng.Pcg32.seeded(it.key.hashCode().toLong())
        Loop(ShortArray(RATE * 2) { if (rng.nextSigned() > 0) Short.MAX_VALUE else (-Short.MAX_VALUE).toShort() }, RATE)
    }

    private fun SoundEngine.add(sound: Sound) = post(Command.Add(sound, TvLevels.SOUND, loop = loudest(sound)))
    private fun SoundEngine.peak(seconds: Double): Float =
        (0 until (seconds * RATE / block).toInt()).maxOf { render(buffer, block); buffer.maxOf(::abs) }

    private val zenPeak = ZenMusic(RATE, seed = 5).let { zen ->
        val out = FloatArray(RATE)
        (0 until 60).maxOf { zen.fill(out, RATE, TvLevels.MUSIC); out.maxOf(::abs) }
    }
    private val bellPeak = Bell.render(RATE, TvLevels.BELL).maxOf(::abs)

    @Test fun `every sound at once, with music and a bell on top, stays under full scale`() {
        val e = engine()
        Sound.all.forEach { e.add(it) } // more than the television's list ever offers
        e.post(Command.Start)
        val sounds = e.peak(8.0)
        assertTrue(sounds > 0.05f, "nothing played")
        assertTrue(sounds + zenPeak + bellPeak < 1f, "sounds $sounds + music $zenPeak + bell $bellPeak")
    }

    @Test fun `any single sound, with music and a bell on top, stays under full scale and undistorted`() {
        Sound.all.forEach { sound ->
            val e = engine().apply { add(sound); post(Command.Start) }
            val peak = e.peak(6.0)
            assertTrue(peak + zenPeak + bellPeak < 1f, "${sound.key}: $peak + $zenPeak + $bellPeak")
            assertTrue(peak <= 0.502f, "${sound.key} reaches the limiter's shoulder: $peak")
        }
    }

    @Test fun `a start rises over three seconds, never at once`() {
        val e = engine().apply { add(PINK); add(RAIN); post(Command.Start) }
        e.render(buffer, block)
        assertTrue(e.effectiveGain() < SoundEngine.HEADROOM * 0.01f, "started at ${e.effectiveGain()}")
        e.peak(1.0)
        assertTrue(e.effectiveGain() < SoundEngine.HEADROOM * 0.6f, "too quick: ${e.effectiveGain()}")
        e.peak(3.0)
        assertEquals(SoundEngine.HEADROOM, e.effectiveGain(), 1e-3f)
    }

    /** What the one remaining sound gets, block by block, while the other leaves the mix or joins it. */
    private fun largestStep(e: SoundEngine, seconds: Double): Float {
        var last = e.gainOf(PINK); var most = 0f
        repeat((seconds * RATE / block).toInt()) {
            e.render(buffer, block)
            val now = e.gainOf(PINK)
            most = maxOf(most, abs(now - last)); last = now
        }
        return most
    }

    @Test fun `a sound leaving or joining the mix never makes the other jump`() {
        val e = engine().apply { add(PINK); add(BROWN); post(Command.Start) }
        e.peak(4.0)
        assertEquals(SoundEngine.HEADROOM / 2, e.gainOf(PINK), 1e-3f)
        e.post(Command.Remove(BROWN))
        assertTrue(largestStep(e, 1.5) < SoundEngine.HEADROOM * 0.03f, "jumped as a sound left")
        assertEquals(SoundEngine.HEADROOM, e.gainOf(PINK), 1e-3f)
        e.post(Command.Add(BROWN, TvLevels.SOUND))
        assertTrue(largestStep(e, 4.0) < SoundEngine.HEADROOM * 0.03f, "jumped as a sound joined")
        assertEquals(SoundEngine.HEADROOM / 2, e.gainOf(PINK), 1e-3f)
    }
}
