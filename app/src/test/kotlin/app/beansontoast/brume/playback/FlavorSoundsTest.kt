package app.beansontoast.brume.playback

import app.beansontoast.brume.BuildConfig
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.playback.Loops.rawOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlavorSoundsTest {
    @Test fun `cc0 ambiences are always available and music ambiences are gated by flavour`() {
        val cc0 = Ambience.entries.filterNot { it.isMusic }
        val music = Ambience.entries.filter { it.isMusic }

        assertEquals(11, cc0.size)
        assertEquals(listOf(Ambience.KISSATEN, Ambience.INTROSPECTION), music)

        cc0.forEach { ambience ->
            assertTrue("$ambience must be available in every flavour", FlavorSounds.isAvailable(ambience))
            assertNotNull("$ambience must resolve to a raw resource", ambience.rawOrNull())
        }

        if (BuildConfig.FLAVOR == "github") {
            assertEquals(music, FlavorSounds.music)
            music.forEach { ambience ->
                assertTrue("$ambience must be available in github flavour", FlavorSounds.isAvailable(ambience))
                assertNotNull("$ambience must resolve to a raw resource in github flavour", ambience.rawOrNull())
            }
        } else {
            assertEquals(emptyList<Ambience>(), FlavorSounds.music)
            music.forEach { ambience ->
                assertFalse("$ambience must stay excluded from fdroid flavour", FlavorSounds.isAvailable(ambience))
                assertNull("$ambience must not resolve to a raw resource in fdroid flavour", ambience.rawOrNull())
            }
        }
    }
}
