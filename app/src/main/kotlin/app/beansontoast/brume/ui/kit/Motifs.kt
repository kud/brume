package app.beansontoast.brume.ui.kit

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.core.sound.NoiseColour
import app.beansontoast.brume.core.sound.Sound

/** A motif's two colours, by night and by day: two hues on a ladder of lightness. A tone means nothing on its own. */
enum class Tone(val nightGround: Color, val nightInk: Color, val dayGround: Color, val dayInk: Color) {
    B1(Color(0xFF1C2E46), Color(0xFF7FA6D2), Color(0xFF2C5B8A), Color(0xFFBBD5EE)),
    B2(Color(0xFF15202F), Color(0xFF6C92BD), Color(0xFFCADDEE), Color(0xFF2C5B8A)),
    B3(Color(0xFF2B4668), Color(0xFF9DBBDA), Color(0xFF7FA9D0), Color(0xFF143252)),
    O1(Color(0xFF3A2A14), Color(0xFFC49A5A), Color(0xFFE8B75A), Color(0xFF69440B)),
    O2(Color(0xFF251C10), Color(0xFFB28B4B), Color(0xFFF3DDB0), Color(0xFF8A5C14)),
    O3(Color(0xFF5A4120), Color(0xFFDDB676), Color(0xFFA8711F), Color(0xFFFDF1DA));

    fun ground(night: Boolean) = if (night) nightGround else dayGround
    fun ink(night: Boolean) = if (night) nightInk else dayInk
}

/** One drawing of a cell: a filled shape, or a line [stroke] wide with round ends. In the ink, or in the [ground]. */
class Part(val d: String, val stroke: Float? = null, val ground: Boolean = false) {
    val path: Path by lazy(LazyThreadSafetyMode.NONE) { PathParser().parsePathString(d).toPath() }
}

/**
 * The fifteen sounds and the comfort sound, each one repeating cell: the noises are plain geometry,
 * the recordings are pictures. Each row of cells slides right by [shift]. Lengths are in units: one
 * dp on a tile or a fader, half a dp on anything under 96 dp wide. A motif is cropped, never stretched.
 */
enum class Motif(val tone: Tone, val cellW: Float, val cellH: Float, val shift: Float, vararg val parts: Part) {
    BROWN(Tone.O1, 120f, 34f, 24f,
        Part("M0 17 Q30 1 60 17 T120 17", stroke = 17f)),
    PINK(Tone.O2, 36f, 21f, 0f,
        Part("M0 17 L18 5 L36 17", stroke = 5f)),
    GREY(Tone.B2, 48f, 48f, 0f,
        Part("M5 7 H19 M5 17 H19 M31 5 V19 M41 5 V19 M7 29 V43 M17 29 V43 M29 31 H43 M29 41 H43", stroke = 5.5f)),
    WHITE(Tone.B3, 20f, 17f, 10f,
        Part("M5.5 8.5 A4.5 4.5 0 1 1 14.5 8.5 A4.5 4.5 0 1 1 5.5 8.5 Z")),
    RAIN(Tone.B1, 48f, 60f, 0f,
        Part("M12 4 L4.5 22 M34 7 L29 19 M23 37 L18 49 M47 34 L39.5 52", stroke = 5f)),
    PATIO(Tone.B2, 56f, 42f, 28f,
        Part("M28 3 V13", stroke = 5f),
        Part("M8 27 A20 8.5 0 1 1 48 27 A20 8.5 0 1 1 8 27 Z", stroke = 4f),
        Part("M20 27 A8 3.2 0 1 1 36 27 A8 3.2 0 1 1 20 27 Z")),
    STORM(Tone.O3, 44f, 52f, 22f,
        Part("M21 3 L7 27 H18 L12 47 L35 20 H23 L30 3 Z")),
    SEA(Tone.B3, 48f, 20f, 24f,
        Part("M0 18 A24 24 0 0 1 48 18 V42 H0 Z", ground = true),
        Part("M0 18 A24 24 0 0 1 48 18 M11 18 A13 13 0 0 1 37 18", stroke = 4f)),
    STREAM(Tone.B1, 40f, 72f, 0f,
        Part("M10 0 C24 12 24 24 10 36 C-4 48 -4 60 10 72", stroke = 5f),
        Part("M33 18 A7 10 0 1 1 47 18 A7 10 0 1 1 33 18 Z M13 54 A7 10 0 1 1 27 54 A7 10 0 1 1 13 54 Z")),
    WIND(Tone.B2, 104f, 54f, 0f,
        Part("M2 24 H50 C68 24 70 5 56 5 C48 5 46 13 51 16 M36 48 H82 C100 48 102 29 88 29 C80 29 78 37 83 40", stroke = 5f)),
    FIRE(Tone.O3, 42f, 54f, 21f,
        Part("M20 2 C22 13 35 18 35 32 C35 42 29 48 20 48 C11 48 5 42 5 33 C5 25 9 22 10 14 C14 17 15 20 15 24 C20 19 21 10 20 2 Z"),
        Part("M20 28 C24 33 26 35 26 38 C26 42 23 44 20 44 C17 44 14 42 14 38 C14 35 17 32 20 28 Z", ground = true)),
    BIRDS(Tone.O2, 46f, 34f, 23f,
        Part("M9 13 Q18 5 23 19 Q28 5 37 13", stroke = 5f)),
    SUMMER_NIGHT(Tone.B1, 76f, 62f, 38f,
        Part("M27 6 A19 19 0 1 0 43 35 A17 17 0 0 1 27 6 Z M60 4 Q61.5 14.5 72 16 Q61.5 17.5 60 28 Q58.5 17.5 48 16 Q58.5 14.5 60 4 Z M57 46 A4 4 0 1 1 65 46 A4 4 0 1 1 57 46 Z")),
    CAFE(Tone.O1, 42f, 44f, 21f,
        Part("M29.6 8.7 A11 16 35 1 1 11.4 34.9 A11 16 35 1 1 29.6 8.7 Z"),
        Part("M28 11 C17 17 26 25 13 33", stroke = 3.5f, ground = true)),
    TRAIN(Tone.B2, 96f, 18f, 0f,
        Part("M16 9 H80", stroke = 6f),
        Part("M32 0 V18 M64 0 V18", stroke = 7f)),
    BAND(Tone.O3, 96f, 66f, 0f,
        Part("M12 27 V39 M30 18 V48 M48 7 V59 M66 18 V48 M84 27 V39", stroke = 9f));

    companion object {
        fun of(sound: Sound): Motif = when (sound) {
            is Sound.Noise -> when (sound.colour) {
                NoiseColour.WHITE -> WHITE; NoiseColour.PINK -> PINK; NoiseColour.BROWN -> BROWN; NoiseColour.GREY -> GREY
            }
            is Sound.Recorded -> when (sound.ambience) {
                Ambience.RAIN -> RAIN; Ambience.RAIN_TERRACE -> PATIO; Ambience.STORM -> STORM; Ambience.WIND -> WIND
                Ambience.SEA -> SEA; Ambience.STREAM -> STREAM; Ambience.BIRDS -> BIRDS; Ambience.NIGHT -> SUMMER_NIGHT
                Ambience.FIRE -> FIRE; Ambience.CAFE -> CAFE; Ambience.TRAIN -> TRAIN
            }
            is Sound.Band -> BAND
        }
    }
}

/**
 * [motif] laid out once for this size: one path per row and part, so a redraw (a level moving) only
 * draws. The first cell sits at the top, centred; rows go down, each over the one above.
 */
internal class LaidMotif(private val motif: Motif, width: Float, height: Float, private val unit: Float) {
    private class Line(val path: Path, val part: Part)
    private val lines = buildList {
        val w = width / unit; val h = height / unit
        val start = w / 2 - motif.cellW / 2
        var r = -1
        while (r * motif.cellH < h + motif.cellH) {
            val slide = ((r * motif.shift) % motif.cellW + motif.cellW) % motif.cellW
            var first = start + slide
            while (first > -motif.cellW) first -= motif.cellW
            for (part in motif.parts) {
                val path = Path()
                var x = first
                while (x < w + motif.cellW) { path.addPath(part.path, Offset(x, r * motif.cellH)); x += motif.cellW }
                add(Line(path, part))
            }
            r++
        }
    }

    fun draw(scope: DrawScope, night: Boolean, alpha: Float = 1f) = with(scope) {
        val ground = motif.tone.ground(night); val ink = motif.tone.ink(night)
        drawRect(ground, alpha = alpha)
        withTransform({ scale(unit, unit, Offset.Zero) }) {
            lines.forEach { l ->
                val style = l.part.stroke?.let { Stroke(it, cap = StrokeCap.Round, join = StrokeJoin.Round) } ?: Fill
                drawPath(l.path, if (l.part.ground) ground else ink, alpha = alpha, style = style)
            }
        }
    }
}

/** The motif for this box, at the unit its width asks for. */
internal fun CacheDrawScope.lay(motif: Motif, small: Boolean = size.width < 96.dp.toPx()) =
    LaidMotif(motif, size.width, size.height, if (small) 0.5.dp.toPx() else 1.dp.toPx())

/** The motif behind the content. The caller clips. Hidden from TalkBack by saying nothing: the name is always written. */
fun Modifier.motif(motif: Motif, night: Boolean, small: Boolean? = null): Modifier = drawWithCache {
    val laid = if (small == null) lay(motif) else lay(motif, small)
    onDrawBehind { clipped { laid.draw(this, night) } }
}

private inline fun DrawScope.clipped(crossinline block: DrawScope.() -> Unit) =
    withTransform({ clipRect(0f, 0f, size.width, size.height) }) { block() }

/** A mix as its motifs side by side, sharing the width. */
@Composable
fun MotifStrip(motifs: List<Motif>, modifier: Modifier = Modifier, small: Boolean = false) {
    val night = LocalTokens.current.night
    Row(modifier) { motifs.forEach { Slice(it, night, small) } }
}

@Composable
private fun RowScope.Slice(motif: Motif, night: Boolean, small: Boolean) = Spacer(Modifier.weight(1f).fillMaxHeight().motif(motif, night, small))
