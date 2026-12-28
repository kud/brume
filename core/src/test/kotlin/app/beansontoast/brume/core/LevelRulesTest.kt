package app.beansontoast.brume.core

import app.beansontoast.brume.core.sound.LevelRules
import org.junit.Assert.assertEquals
import org.junit.Test

class LevelRulesTest {
    @Test fun `zero is silence and the top stays 6 dB under full scale`() {
        assertEquals(0f, LevelRules.gainFor(0f))
        assertEquals(-6.0, db(LevelRules.gainFor(1f).toDouble()), 0.01)
        assertEquals(-6.0, db(LevelRules.gainFor(5f).toDouble()), 0.01)
    }

    @Test fun `the slider is even in dB`() {
        val a = db(LevelRules.gainFor(0.4f).toDouble()) - db(LevelRules.gainFor(0.3f).toDouble())
        val b = db(LevelRules.gainFor(0.9f).toDouble()) - db(LevelRules.gainFor(0.8f).toDouble())
        assertEquals(a, b, 0.01)
    }

    @Test fun `old levels become percentages with the loudest at 100, as far apart as they were`() {
        val old = mapOf("a" to 0.3f, "b" to 0.15f, "c" to 0.2f)
        val now = LevelRules.percentages(old)
        assertEquals(1f, now.getValue("a"), 1e-6f); assertEquals(0.85f, now.getValue("b"), 1e-6f); assertEquals(0.9f, now.getValue("c"), 1e-6f)
        fun ratio(m: Map<String, Float>) = LevelRules.gainFor(m.getValue("b")) / LevelRules.gainFor(m.getValue("a"))
        assertEquals(ratio(old), ratio(now), 1e-4f)
    }

    @Test fun `a silenced sound stays silent, and a silent mix comes back at full`() {
        assertEquals(mapOf("a" to 1f, "b" to 0f), LevelRules.percentages(mapOf("a" to 0.5f, "b" to 0f)))
        assertEquals(mapOf("a" to 1f, "b" to 1f), LevelRules.percentages(mapOf("a" to 0f, "b" to 0f)))
    }

    @Test fun `percentages already set are kept, and the others placed around them`() {
        val now = LevelRules.percentages(mapOf("a" to 0.3f, "b" to 0.2f), set = mapOf("a" to 0.85f))
        assertEquals(0.85f, now.getValue("a"), 1e-6f); assertEquals(0.75f, now.getValue("b"), 1e-6f)
    }
}
