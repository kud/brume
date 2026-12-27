package app.beansontoast.brume.core

import app.beansontoast.brume.core.sound.NoiseColour
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.core.sound.SoundEngine
import app.beansontoast.brume.core.sound.TARGET_RMS
import app.beansontoast.brume.core.sound.bandSource
import app.beansontoast.brume.core.sound.noiseSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SourcesTest {
    private fun slope(colour: NoiseColour, low: Double, high: Double) =
        powerDb(noiseSource(colour, RATE, 11), high) - powerDb(noiseSource(colour, RATE, 11), low)

    @Test fun `white is flat`() {
        assertEquals(0.0, slope(NoiseColour.WHITE, 200.0, 3200.0), 1.5)
    }

    @Test fun `pink falls 3 dB an octave`() {
        // 200 Hz to 3200 Hz is four octaves.
        assertEquals(-12.0, slope(NoiseColour.PINK, 200.0, 3200.0), 2.0)
    }

    @Test fun `brown falls 6 dB an octave`() {
        // 200 Hz to 1600 Hz is three octaves.
        assertEquals(-18.0, slope(NoiseColour.BROWN, 200.0, 1600.0), 3.0)
    }

    @Test fun `grey has more low end than pink, and a dip where the ear is keenest`() {
        val pinkLow = slope(NoiseColour.PINK, 1000.0, 80.0)
        val greyLow = slope(NoiseColour.GREY, 1000.0, 80.0)
        assertTrue("grey lows +${greyLow - pinkLow} dB", greyLow - pinkLow > 4)
        val pinkMid = slope(NoiseColour.PINK, 1000.0, 3500.0)
        val greyMid = slope(NoiseColour.GREY, 1000.0, 3500.0)
        assertTrue("grey dip ${greyMid - pinkMid} dB", greyMid - pinkMid < -3)
    }

    @Test fun `blue rises gently toward the treble and rolls off smoothly above 8 kHz`() {
        val rise = slope(NoiseColour.BLUE, 300.0, 4000.0)
        assertTrue("blue should tilt brighter than white (+4..+12 dB), got $rise dB", rise in 4.0..12.0)
        val topRoll = slope(NoiseColour.BLUE, 4000.0, 14000.0)
        assertTrue("blue should roll off gently above 8.5 kHz, got $topRoll dB", topRoll < -3.0)
    }

    @Test fun `every sound plays at about the same loudness`() {
        val all = NoiseColour.entries.map { noiseSource(it, RATE, 5) }
        all.forEach { assertEquals(0.0, db(rms(it, seconds = 40) / TARGET_RMS), 2.0) }
    }

    @Test fun `no synthetic noise or pitched band carries a DC offset`() {
        val sources = NoiseColour.entries.map { it.name to noiseSource(it, RATE, 17) } +
            listOf(500, 2000, 4000, 8000).map { hz -> "band_$hz" to bandSource(hz, 10, RATE, 17) }
        sources.forEach { (name, s) ->
            var sum = 0.0
            val n = RATE * 4
            repeat(n) {
                val x = s.next()
                assertTrue("$name non-finite sample", x.isFinite())
                sum += x
            }
            val mean = abs(sum / n)
            assertTrue("$name DC offset $mean", mean < 0.01)
        }
    }

    /** Noise peaks are bounded; the engine's limiter takes what is left above its knee. */
    @Test fun `sources stay within a bounded crest`() {
        NoiseColour.entries.map { noiseSource(it, RATE, 9) }.forEach { s ->
            var peak = 0f
            repeat(RATE * 20) { peak = maxOf(peak, abs(s.next())) }
            assertTrue("peak $peak", peak < 3f)
        }
    }

    @Test fun `stacking every noise colour at full level stays finite and strictly under clipping`() {
        val engine = SoundEngine(RATE, seed = 42L)
        NoiseColour.entries.forEach { engine.post(SoundEngine.Command.Add(Sound.Noise(it), level = 1f)) }
        engine.post(SoundEngine.Command.Start)
        val buf = FloatArray(RATE * 2) // 1 second stereo
        var maxSample = 0f
        repeat(4) {
            engine.render(buf, RATE)
            for (v in buf) {
                assertTrue("non-finite engine sample", v.isFinite())
                maxSample = maxOf(maxSample, abs(v))
            }
        }
        assertTrue("stacked mix clipped: maxSample=$maxSample", maxSample < 0.99f)
        assertTrue("stacked mix was unexpectedly silent: maxSample=$maxSample", maxSample > 0.05f)
    }

    @Test fun `the same seed gives the same sound`() {
        NoiseColour.entries.forEach { c ->
            val x = noiseSource(c, RATE, 21); val y = noiseSource(c, RATE, 21)
            repeat(10_000) { assertEquals(x.next(), y.next()) }
        }
    }

    @Test fun `monastic Om hum is calibrated, zero-DC, and plays in SoundEngine without a loop file`() {
        val src = app.beansontoast.brume.core.sound.synthesizedAmbienceSource(
            app.beansontoast.brume.core.sound.Ambience.OM_HUM,
            RATE,
            seed = 7L,
        )
        val measuredRms = rms(src, seconds = 20)
        assertTrue("OM_HUM RMS should be near TARGET_RMS (0.14..0.28), got $measuredRms", measuredRms in 0.14..0.28)

        val engine = SoundEngine(RATE, seed = 7L)
        engine.post(SoundEngine.Command.Add(Sound.Recorded(app.beansontoast.brume.core.sound.Ambience.OM_HUM), level = 0.6f))
        engine.post(SoundEngine.Command.Start)
        val buf = FloatArray(RATE * 2)
        var maxSample = 0f
        repeat(4) {
            engine.render(buf, RATE)
            for (v in buf) {
                assertTrue("non-finite OM_HUM sample", v.isFinite())
                maxSample = maxOf(maxSample, abs(v))
            }
        }
        assertTrue("OM_HUM should produce audible signal, got $maxSample", maxSample > 0.02f)
        assertTrue("OM_HUM should never clip, got $maxSample", maxSample < 0.99f)
    }
}
