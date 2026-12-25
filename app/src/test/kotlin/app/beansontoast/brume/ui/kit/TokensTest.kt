package app.beansontoast.brume.ui.kit

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/** WCAG 2.2 contrast of every pair the look rests on: 4.5 for words, 3 for shapes and borders. */
class TokensTest {
    private fun Color.luminance(): Double {
        fun part(v: Float) = v.toDouble().let { if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
        return 0.2126 * part(red) + 0.7152 * part(green) + 0.0722 * part(blue)
    }

    private fun ratio(a: Color, b: Color): Double = listOf(a.luminance(), b.luminance()).sorted().let { (low, high) -> (high + 0.05) / (low + 0.05) }

    @Test fun `the measure itself`() {
        assertEquals(21.0, ratio(Color.White, Color.Black), 0.01)
        assertEquals(1.0, ratio(Color.White, Color.White), 0.0)
    }

    @Test fun `Too loud reads at its best, night and day`() {
        // The text colour on the ground, and a border of the same.
        assertEquals(16.06, ratio(NightTokens.text, NightTokens.ground), 0.01)
        assertEquals(14.55, ratio(DayTokens.text, DayTokens.ground), 0.01)
    }

    @Test fun `words and shapes keep their contrast`() = listOf(NightTokens, DayTokens).forEach { t ->
        fun atLeast(bar: Double, name: String, a: Color, b: Color) = ratio(a, b).let { assertTrue("$name, night=${t.night}: $it", it >= bar) }
        atLeast(4.5, "text on ground", t.text, t.ground); atLeast(4.5, "text on card", t.text, t.card)
        atLeast(4.5, "muted on ground", t.muted, t.ground); atLeast(4.5, "muted on card", t.muted, t.card)
        atLeast(4.5, "onSolid on solid", t.onSolid, t.solid); atLeast(4.5, "onSolid on blue", t.onSolid, t.blue); atLeast(4.5, "onSolid on ochre", t.onSolid, t.ochre)
        atLeast(3.0, "line on ground", t.line, t.ground); atLeast(3.0, "line on card", t.line, t.card); atLeast(3.0, "solid on card", t.solid, t.card)
        atLeast(3.0, "blue on ground", t.blue, t.ground); atLeast(3.0, "ochre on ground", t.ochre, t.ground); atLeast(3.0, "focus on ground", t.focus, t.ground)
        Tone.entries.forEach { atLeast(3.0, "motif $it", it.ink(t.night), it.ground(t.night)) }
    }

    @Test fun `nothing a finger starts lasts more than 230 ms`() {
        val all = listOf(Pace.PRESS, Pace.RELEASE, Pace.SELECT, Pace.PAGE_OUT + Pace.PAGE_IN, Pace.TAB, Pace.GROW, Pace.BAR, Pace.SHEET, Pace.SHEET_SETTLE, Pace.LAUNCH + Pace.LAUNCH_DELAY, Pace.REDUCED)
        assertTrue("$all", all.all { it in 1..230 })
    }
}
