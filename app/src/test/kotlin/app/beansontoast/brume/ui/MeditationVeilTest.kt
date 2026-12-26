package app.beansontoast.brume.ui

import app.beansontoast.brume.core.calm.guided
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class MeditationVeilTest {
    @Test fun `veil eases smoothly in and out without harsh blacking out`() {
        val timeline = guided(5)

        // Starts bright (zero veil) and ends bright.
        assertEquals(0f, meditationVeilAlpha(0.0, timeline, darkSurface = false), 1e-5f)
        assertEquals(0f, meditationVeilAlpha(timeline.totalSeconds.toDouble(), timeline, darkSurface = false), 1e-5f)

        // Gentle plateau: stays readable in both light (0.36) and dark (0.28) modes.
        assertEquals(0.36f, meditationVeilAlpha(60.0, timeline, darkSurface = false), 1e-5f)
        assertEquals(0.28f, meditationVeilAlpha(60.0, timeline, darkSurface = true), 1e-5f)

        // Smoothstep ramp over the first 10 s: monotonically increasing, tiny 60 fps steps, gentle start.
        var prev = 0f
        var maxStep = 0f
        for (frame in 1..600) {
            val t = frame / 60.0
            val a = meditationVeilAlpha(t, timeline, darkSurface = false)
            assertTrue("expected non-decreasing veil at t=$t: $a < $prev", a >= prev - 1e-6f)
            maxStep = maxOf(maxStep, abs(a - prev))
            prev = a
        }
        assertTrue("expected silky <0.002 per-frame alpha delta, got $maxStep", maxStep < 0.002f)

        // First second rises gently (smoothstep ease-in), not linearly.
        val at1s = meditationVeilAlpha(1.0, timeline, darkSurface = false)
        assertTrue("ease-in should stay very soft at 1s (<0.02), got $at1s", at1s < 0.02f)

        // Ramps back down smoothly over the last 10 s.
        val nearEnd = meditationVeilAlpha(timeline.totalSeconds - 2.0, timeline, darkSurface = false)
        assertTrue("near end should already be brightening (<0.06), got $nearEnd", nearEnd < 0.06f)
    }
}
