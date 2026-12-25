package app.beansontoast.brume.core

import app.beansontoast.brume.core.export.ExportFormat
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.core.sound.Mix
import app.beansontoast.brume.core.sound.MixLayer
import app.beansontoast.brume.core.sound.NoiseColour
import app.beansontoast.brume.core.sound.SavedMix
import app.beansontoast.brume.core.sound.SleepTimer
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.core.sound.Volume
import app.beansontoast.brume.core.sync.SyncMerge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class SavedMixTest {
    private val fire = Sound.Recorded(Ambience.FIRE); private val brown = Sound.Noise(NoiseColour.BROWN); private val band = Sound.Band(6200, 5)
    private val cabin = SavedMix("m1", "Cabin", Mix(listOf(MixLayer(fire), MixLayer(brown, -0.2f), MixLayer(band)), 75), mapOf(fire to 0.4f, brown to 0.25f, band to 0.1f), "WIRED:", 10, 20)

    @Test fun `a mix that stops in the morning reads back, and an older reader sees no timer`() {
        val night = Mix(listOf(MixLayer(brown)), until = 7 * 60)
        assertEquals(night, Mix.decode(night.encode()))
        assertNull(night.encode().split('|')[1].toIntOrNull())
        assertNull(Mix.decode("2|@1440|noise:BROWN@0.0")!!.until)
        assertNull(Mix.decode("2|-5|noise:BROWN@0.0")!!.timer)
    }

    @Test fun `until morning counts to the next time the clock says so`() {
        assertEquals(8 * 60, SleepTimer.minutesTo(7 * 60, LocalTime.of(23, 0)))
        assertEquals(1, SleepTimer.minutesTo(7 * 60, LocalTime.of(6, 59, 40)))
        assertEquals(24 * 60, SleepTimer.minutesTo(7 * 60, LocalTime.of(7, 0)))
        assertEquals(24 * 60 - 1, SleepTimer.minutesTo(7 * 60, LocalTime.of(7, 1)))
    }

    @Test fun `steps land on fives and stop at both ends`() {
        assertEquals(50, SleepTimer.step(45, true)); assertEquals(40, SleepTimer.step(45, false))
        assertEquals(50, SleepTimer.step(47, true)); assertEquals(45, SleepTimer.step(47, false))
        assertEquals(5, SleepTimer.step(5, false)); assertEquals(720, SleepTimer.step(720, true))
    }

    @Test fun `levels come back on their own output only`() {
        assertEquals(0.4f, cabin.levelOn("WIRED:", fire))
        assertNull(cabin.levelOn("SPEAKER:", fire)); assertNull(cabin.levelOn(null, fire))
        assertNull(cabin.copy(output = null).levelOn(null, fire))
        assertEquals(cabin.levels, SavedMix.decodeLevels(SavedMix.encodeLevels(cabin.levels)))
        assertEquals(emptyMap<Sound, Float>(), SavedMix.decodeLevels("nonsense,noise:BROWN=9,noise:BROWN="))
    }

    @Test fun `too loud never leaves a saved level above what is left`() {
        val after = cabin.softened(mapOf(fire to 0.25f, brown to 0.6f)).levels
        assertEquals(0.25f, after[fire]); assertEquals(0.25f, after[brown]); assertEquals(0.1f, after[band])
    }

    @Test fun `a taken name gets a number`() {
        assertEquals("Fire", SavedMix.freeName("Fire", listOf("Rain")))
        assertEquals("Fire 3", SavedMix.freeName("Fire", listOf("Fire", "Fire 2")))
    }

    @Test fun `a file carries the mix without its levels`() {
        val text = ExportFormat.encode(ExportFormat.build("t", "0.1.0", emptyList(), emptyList(), mixes = listOf(cabin)))
        assertTrue("Cabin" in text); assertFalse("0.4" in text)
        assertEquals(cabin.copy(levels = emptyMap(), output = null), ExportFormat.toMix(ExportFormat.read(text).mixes!!.single()))
        assertNull("an older file has none", ExportFormat.build("t", "0.1.0", emptyList(), emptyList()).mixes)
    }

    @Test fun `the later save wins, and a removal is not undone`() {
        fun file(vararg m: SavedMix) = ExportFormat.build("t", "0.1.0", emptyList(), emptyList(), mixes = m.toList())
        val renamed = cabin.copy(name = "Chalet", updatedAt = 30)
        val a = SyncMerge.merge(file(cabin), file(renamed), "t", "v"); val b = SyncMerge.merge(file(renamed), file(cabin), "t", "v")
        assertEquals("Chalet", a.mixes!!.single().name); assertEquals(a.mixes, b.mixes)
        val gone = SyncMerge.merge(file(renamed), file(cabin.tombstone(40)), "t", "v")
        assertTrue(gone.mixes!!.single().deleted)
        assertEquals(1, SyncMerge.changesFor(file(renamed), gone).mixes.size)
        assertTrue(SyncMerge.changesFor(gone, gone).isEmpty)
    }

    @Test fun `a level in words`() =
        assertEquals(listOf(0, 0, 1, 1, 2, 3, 4), listOf(0f, 0.25f, 0.3f, 0.45f, 0.6f, 0.7f, 0.9f).map(Volume::band))
}
