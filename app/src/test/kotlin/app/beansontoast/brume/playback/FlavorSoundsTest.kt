package app.beansontoast.brume.playback

import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.playback.Loops.rawOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlavorSoundsTest {
    @Test fun `all ambiences and unified music tracks resolve cleanly across builds`() {
        val recorded = Ambience.entries.filterNot { it.isMusic || it.synthesized }
        val synthesized = Ambience.entries.filter { it.synthesized }
        val music = Ambience.entries.filter { it.isMusic }

        assertEquals(11, recorded.size)
        assertEquals(listOf(Ambience.OM_HUM), synthesized)
        assertEquals(listOf(Ambience.KISSATEN, Ambience.INTROSPECTION), music)
        assertEquals(music, FlavorSounds.music)

        recorded.forEach { ambience ->
            assertTrue("$ambience must be available", FlavorSounds.isAvailable(ambience))
            assertNotNull("$ambience must resolve to a raw resource", ambience.rawOrNull())
        }
        synthesized.forEach { ambience ->
            assertTrue("$ambience must be available", FlavorSounds.isAvailable(ambience))
            assertNull("$ambience is synthesized in pure Kotlin, no raw resource", ambience.rawOrNull())
        }
        music.forEach { ambience ->
            assertTrue("$ambience must be available in the unified app", FlavorSounds.isAvailable(ambience))
            assertNotNull("$ambience must resolve to a raw resource", ambience.rawOrNull())
        }
    }
}
