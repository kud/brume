package app.beansontoast.brume.core.sound

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class ZenAudioTest {
    @Test
    fun `tap, confirm and settle chimes are smooth, finite, and bounded by gain`() {
        val tap = ZenChime.renderTap(48_000, 0.14f)
        val confirm = ZenChime.renderConfirm(48_000, 0.16f)
        val settle = ZenChime.renderSettle(48_000, 0.13f)
        assertTrue(tap.isNotEmpty() && confirm.isNotEmpty() && settle.isNotEmpty())
        assertEquals(0f, tap.first(), 1e-4f)
        assertEquals(0f, confirm.first(), 1e-4f)
        assertEquals(0f, settle.first(), 1e-4f)
        assertTrue(tap.all { it.isFinite() && abs(it) <= 0.1401f })
        assertTrue(confirm.all { it.isFinite() && abs(it) <= 0.1601f })
        assertTrue(settle.all { it.isFinite() && abs(it) <= 0.1301f })
        assertTrue(tap.maxOf { abs(it) } > 0.10f)
        assertTrue(confirm.maxOf { abs(it) } > 0.12f)
        assertTrue(settle.maxOf { abs(it) } > 0.09f)
    }

    @Test
    fun `zen music is deterministic, non-silent, and strictly bounded`() {
        val a = ZenMusic(48_000, seed = 1234L)
        val b = ZenMusic(48_000, seed = 1234L)
        val bufA = FloatArray(48_000 * 3)
        val bufB = FloatArray(48_000 * 3)
        a.fill(bufA, gain = 0.22f)
        b.fill(bufB, gain = 0.22f)

        assertTrue("same seed must replay identically", bufA.contentEquals(bufB))
        assertTrue(bufA.all { it.isFinite() && abs(it) <= 0.2201f })
        val rms = sqrt(bufA.sumOf { (it * it).toDouble() } / bufA.size)
        assertTrue("zen music must produce audible warm sound, got rms=$rms", rms > 0.01)
        val dc = abs(bufA.sumOf { it.toDouble() } / bufA.size)
        assertTrue("zen music must have near-zero DC offset, got $dc", dc < 0.005)
        var maxStep = 0f
        for (i in 1 until bufA.size) maxStep = maxOf(maxStep, abs(bufA[i] - bufA[i - 1]))
        assertTrue("zen music must stay smooth without sharp transients, maxStep=$maxStep", maxStep < 0.04f)
    }
}

