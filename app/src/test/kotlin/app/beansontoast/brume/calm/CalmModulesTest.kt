package app.beansontoast.brume.calm

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.beansontoast.brume.Modules
import app.beansontoast.brume.Settings
import app.beansontoast.brume.ui.Meditation
import app.beansontoast.brume.ui.Fn
import app.beansontoast.brume.ui.allows
import app.beansontoast.brume.ui.fns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Respirer and Méditer (ADR 0003): existing Breathe choices carry over, an older sync file never switches Meditation off. */
@RunWith(RobolectricTestRunner::class)
class CalmModulesTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private fun prefs() = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    @Test fun `a fresh install has both practices on home`() {
        prefs().edit().clear().commit()
        val m = Settings(context).modules.value
        assertTrue(m.breath && m.meditation && m.tones)
        assertTrue(Fn.BREATHE in m.fns() && Fn.MEDITATE in m.fns())
    }

    @Test fun `Breathe switched off before Calm stays off, and Meditation arrives on`() {
        // Written by dev.9: only the two switches it knew, and when they changed.
        prefs().edit().clear().putBoolean("module_breath", false).putBoolean("module_tones", true).putLong("modules_at", 1_000L).commit()
        val settings = Settings(context)
        val m = settings.modules.value
        assertFalse(m.breath)
        assertTrue(m.meditation)
        assertFalse("Respirer stays off home", Fn.BREATHE in m.fns())
        assertTrue("Méditer arrives on home", Fn.MEDITATE in m.fns())
        assertEquals(1_000L, settings.modulesAt)
    }

    @Test fun `Breathe left on before Calm stays on`() {
        prefs().edit().clear().putBoolean("module_breath", true).putLong("modules_at", 1_000L).commit()
        assertTrue(Settings(context).modules.value.breath)
    }

    @Test fun `switches survive a restart`() {
        prefs().edit().clear().commit()
        Settings(context).setModules(Modules(breath = true, meditation = false, tones = false))
        assertEquals(Modules(breath = true, meditation = false, tones = false), Settings(context).modules.value)
    }

    @Test fun `each practice follows its own switch, and Settings is always reachable`() {
        assertEquals(listOf(Fn.MEDITATE), Modules(breath = false, meditation = true).fns().filter { it == Fn.BREATHE || it == Fn.MEDITATE })
        assertEquals(listOf(Fn.BREATHE), Modules(breath = true, meditation = false).fns().filter { it == Fn.BREATHE || it == Fn.MEDITATE })
        val none = Modules(breath = false, meditation = false, tones = false)
        assertFalse(Fn.BREATHE in none.fns() || Fn.MEDITATE in none.fns() || Fn.TONES in none.fns())
        assertFalse("Settings is the quiet icon, never a row", Fn.SETTINGS in Modules().fns())
        assertTrue(none.allows(Fn.SETTINGS))
        assertFalse(none.allows(Fn.BREATHE))
    }

    @Test fun `an older sync file without Meditation never switches it off`() {
        val old = mapOf("TONES" to true, "BREATH" to false)
        assertEquals(Modules(tones = true, breath = false, meditation = true, tinnitus = true, music = true), Modules.fromWire(old))
        val now = Modules(breath = false, meditation = false, tinnitus = false, music = false).toWire()
        assertEquals(false, now["MEDITATION"])
        assertEquals(false, now["TINNITUS"])
        assertEquals(false, now["MUSIC"])
        assertEquals(Modules(breath = false, meditation = false, tinnitus = false, music = false), Modules.fromWire(now))
    }

    @Test fun `switching tinnitus tools off hides My tinnitus, Tones, and Learn while keeping wellness`() {
        val calmOnly = Modules(tinnitus = false)
        val fns = calmOnly.fns()
        assertFalse(Fn.EAR in fns)
        assertFalse(Fn.TONES in fns)
        assertFalse(Fn.LEARN in fns)
        assertTrue(Fn.SLEEP in fns && Fn.SETTLE in fns && Fn.MUSIC in fns && Fn.BREATHE in fns && Fn.MEDITATE in fns && Fn.JOURNAL in fns)
        assertFalse(Fn.MUSIC in Modules(music = false).fns())
    }

    @Test fun `stored meditations from before the bells still open`() {
        assertEquals(Meditation.BODY, Meditation.fromStored("BODY_SCAN"))
        assertEquals(Meditation.BREATH, Meditation.fromStored(null))
        assertEquals(Meditation.EVENING, Meditation.fromStored("EVENING"))
        Meditation.entries.forEach { assertEquals(it, Meditation.fromStored(it.name)) }
    }

    @Test fun `voice config persists and clamps safely, and speech gain stays intelligible`() {
        prefs().edit().clear().commit()
        val settings = Settings(context)
        settings.setVoiceConfig(app.beansontoast.brume.voice.VoiceConfig("fr-local-1", rate = 0.76f, pitch = 0.90f))
        val restored = Settings(context).voiceConfig.value
        assertEquals("fr-local-1", restored.voiceId)
        assertEquals(0.76f, restored.rate, 0.001f)
        assertEquals(0.90f, restored.pitch, 0.001f)
        assertTrue(app.beansontoast.brume.voice.Voice.speechGain(0f, soundPlaying = false) >= 0.4f)
        assertTrue(app.beansontoast.brume.voice.Voice.speechGain(0.3f, soundPlaying = true) >= 0.35f)
    }

    private fun localized(tag: String): Context {
        val config = android.content.res.Configuration(context.resources.configuration)
        config.setLocale(java.util.Locale.forLanguageTag(tag))
        return context.createConfigurationContext(config)
    }
}
