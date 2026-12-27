package app.beansontoast.brume.ui

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.core.sound.NoiseColour
import app.beansontoast.brume.core.sound.Sound

/**
 * Bespoke engraved monoline icons for every Brume sound (40×40 coordinate space, matching
 * [EngravedMedallion]'s flat archival line art). Every icon is instantly recognisable by shape
 * alone (100% colourblind-safe) across all four flat visual styles and Light/Dark themes.
 */
@Composable
fun SoundGlyph(
    sound: Sound,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    accent: Color = MaterialTheme.colorScheme.primary,
    discFill: Color? = null,
) {
    Canvas(modifier) {
        drawSoundGlyph(sound, tint, accent, discFill)
    }
}

/** Draws [sound]'s recognizable 40×40 vector icon inside the current [DrawScope]. */
fun DrawScope.drawSoundGlyph(
    sound: Sound,
    tint: Color,
    accent: Color = tint,
    discFill: Color? = null,
) {
    val u = minOf(size.width, size.height) / 40f
    val dx = (size.width - 40f * u) / 2f
    val dy = (size.height - 40f * u) / 2f
    withTransform({ translate(dx, dy); scale(u, u, Offset.Zero) }) {
        val s = Stroke(width = 1.65f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val sThin = Stroke(width = 1.3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        if (discFill != null && discFill.alpha > 0f) {
            drawCircle(discFill, radius = 19f, center = Offset(20f, 20f))
        }
        when (sound) {
            is Sound.Recorded -> drawAmbienceGlyph(sound.ambience, tint, accent, s, sThin)
            is Sound.Noise -> drawNoiseGlyph(sound.colour, tint, accent, s, sThin)
            is Sound.Band -> drawBandGlyph(tint, accent, s, sThin)
        }
    }
}

private fun DrawScope.drawAmbienceGlyph(
    ambience: Ambience,
    tint: Color,
    accent: Color,
    s: Stroke,
    sThin: Stroke,
) {
    when (ambience) {
        Ambience.RAIN -> {
            // Soft cloud silhouette + 4 diagonal raindrops.
            val cloud = Path().apply {
                moveTo(12f, 22.5f)
                cubicTo(8.5f, 22.5f, 7.5f, 17.5f, 11f, 16.5f)
                cubicTo(11.5f, 11.8f, 17.8f, 10.5f, 20.6f, 13.8f)
                cubicTo(24f, 11.6f, 29.5f, 14f, 29.2f, 18.2f)
                cubicTo(32f, 18.8f, 31.8f, 22.5f, 28.5f, 22.5f)
                close()
            }
            drawPath(cloud, tint, style = s)
            listOf(12.5f to 26.2f, 17.5f to 27.5f, 22.5f to 26.2f, 27.2f to 27.5f).forEach { (x, y) ->
                drawLine(accent, Offset(x, y), Offset(x - 1.8f, y + 4.2f), 1.65f, StrokeCap.Round)
            }
        }

        Ambience.RAIN_TERRACE -> {
            // Sloped terrace eave / awning with drops falling cleanly onto a flat terrace ground.
            val roof = Path().apply {
                moveTo(8f, 15.5f)
                lineTo(25.5f, 11.5f)
                lineTo(31.5f, 18.5f)
                lineTo(10.5f, 18.5f)
            }
            drawPath(roof, tint, style = s)
            drawLine(tint.copy(alpha = 0.7f), Offset(11.5f, 18.5f), Offset(11.5f, 30.5f), 1.5f, StrokeCap.Round)
            drawLine(tint.copy(alpha = 0.55f), Offset(8.5f, 30.5f), Offset(31.5f, 30.5f), 1.35f, StrokeCap.Round)
            listOf(18f to 22f, 23.2f to 21.5f, 28.4f to 22.5f).forEach { (x, y) ->
                drawLine(accent, Offset(x, y), Offset(x - 1.4f, y + 4.4f), 1.55f, StrokeCap.Round)
            }
        }

        Ambience.STORM -> {
            // A-frame tent shelter + crisp lightning bolt in accent.
            val tent = Path().apply {
                moveTo(8.5f, 29.5f)
                lineTo(19f, 14f)
                lineTo(29.5f, 29.5f)
                close()
            }
            drawPath(tent, tint, style = s)
            val door = Path().apply {
                moveTo(15.8f, 29.5f)
                lineTo(19f, 23f)
                lineTo(22.2f, 29.5f)
            }
            drawPath(door, tint.copy(alpha = 0.65f), style = sThin)
            val bolt = Path().apply {
                moveTo(28.5f, 8.5f)
                lineTo(25.2f, 14.2f)
                lineTo(28.6f, 14.2f)
                lineTo(25.8f, 19.6f)
            }
            drawPath(bolt, accent, style = s)
        }

        Ambience.SEA -> {
            // Two layered rolling ocean waves with curled crests.
            val topWave = Path().apply {
                moveTo(7.5f, 20f)
                cubicTo(11f, 12.5f, 18.5f, 12.5f, 21.5f, 18f)
                cubicTo(24.5f, 23f, 29f, 21f, 32.5f, 16.5f)
            }
            val lowWave = Path().apply {
                moveTo(7.5f, 27.5f)
                cubicTo(12f, 22.5f, 16.5f, 22.5f, 20f, 26.5f)
                cubicTo(23.5f, 30.2f, 28.5f, 29.5f, 32.5f, 25.5f)
            }
            drawPath(topWave, tint, style = s)
            drawPath(lowWave, accent, style = s)
        }

        Ambience.STREAM -> {
            // Winding S-brook meandering between quiet banks + river pebbles.
            val leftBank = Path().apply {
                moveTo(16f, 9.5f)
                cubicTo(9.5f, 14f, 24.5f, 20f, 14.5f, 30.5f)
            }
            val rightBank = Path().apply {
                moveTo(24.5f, 9.5f)
                cubicTo(18f, 14.5f, 33f, 20.5f, 23.5f, 30.5f)
            }
            drawPath(leftBank, tint, style = s)
            drawPath(rightBank, tint.copy(alpha = 0.72f), style = s)
            drawCircle(accent, 1.8f, Offset(11.5f, 23.5f))
            drawCircle(accent.copy(alpha = 0.8f), 1.4f, Offset(29f, 14.5f))
        }

        Ambience.WIND -> {
            // Three curling calligraphic wind gusts.
            val g1 = Path().apply {
                moveTo(8f, 15.5f)
                lineTo(24.5f, 15.5f)
                cubicTo(28.5f, 15.5f, 29f, 10.5f, 24.8f, 10.5f)
                cubicTo(22.5f, 10.5f, 22f, 12.2f, 22.8f, 13.2f)
            }
            val g2 = Path().apply {
                moveTo(10.5f, 21f)
                lineTo(29.5f, 21f)
                cubicTo(33f, 21f, 33.2f, 25.8f, 29.2f, 25.8f)
                cubicTo(27.2f, 25.8f, 26.8f, 24.3f, 27.6f, 23.4f)
            }
            val g3 = Path().apply {
                moveTo(8f, 27f)
                lineTo(20.5f, 27f)
                cubicTo(23.5f, 27f, 23.8f, 30.5f, 20.8f, 30.5f)
            }
            drawPath(g1, tint, style = s)
            drawPath(g2, accent, style = s)
            drawPath(g3, tint.copy(alpha = 0.7f), style = sThin)
        }

        Ambience.BIRDS -> {
            // Two gliding songbirds at different heights + gentle dawn arc.
            val b1 = Path().apply {
                moveTo(8.5f, 19.5f)
                cubicTo(11.5f, 14.5f, 15.5f, 15f, 18.2f, 19.2f)
                cubicTo(20.8f, 15f, 24.8f, 14.5f, 27.8f, 19.5f)
            }
            val b2 = Path().apply {
                moveTo(18f, 27f)
                cubicTo(20.2f, 23.5f, 23f, 23.8f, 24.8f, 26.8f)
                cubicTo(26.6f, 23.8f, 29.4f, 23.5f, 31.6f, 27f)
            }
            drawPath(b1, tint, style = s)
            drawPath(b2, tint.copy(alpha = 0.78f), style = sThin)
            drawArc(accent, 195f, 150f, false, Offset(9.5f, 10f), Size(11f, 11f), style = sThin)
        }

        Ambience.NIGHT -> {
            // Warm crescent moon + quiet stars over a soft night ridge.
            val moon = Path().apply {
                moveTo(21.5f, 10.5f)
                cubicTo(15.2f, 11.2f, 12.6f, 18.4f, 17.2f, 22.4f)
                cubicTo(20.6f, 25.2f, 26.2f, 24.4f, 28.4f, 20.8f)
                cubicTo(23.6f, 21.8f, 19.8f, 16.5f, 21.5f, 10.5f)
                close()
            }
            drawPath(moon, accent, style = s)
            drawCircle(tint, 1.3f, Offset(28.8f, 12.5f))
            drawCircle(tint.copy(alpha = 0.7f), 1.1f, Offset(11.2f, 14.5f))
            drawCircle(tint.copy(alpha = 0.65f), 1.0f, Offset(30.5f, 17.5f))
            val hill = Path().apply {
                moveTo(8f, 30f)
                cubicTo(15f, 26.5f, 25f, 26.5f, 32f, 30f)
            }
            drawPath(hill, tint.copy(alpha = 0.65f), style = sThin)
        }

        Ambience.FIRE -> {
            // Cozy hearth flame (outer silhouette + brass inner core) above crossed logs.
            val outerFlame = Path().apply {
                moveTo(20f, 9f)
                cubicTo(26f, 14.5f, 28.2f, 21f, 24.8f, 25.2f)
                cubicTo(22.6f, 27.6f, 17.4f, 27.6f, 15.2f, 25.2f)
                cubicTo(11.8f, 21f, 14f, 14.5f, 20f, 9f)
                close()
            }
            val innerFlame = Path().apply {
                moveTo(20f, 16.5f)
                cubicTo(22.6f, 19.2f, 23.2f, 22.8f, 20f, 24.8f)
                cubicTo(16.8f, 22.8f, 17.4f, 19.2f, 20f, 16.5f)
                close()
            }
            drawPath(outerFlame, tint, style = s)
            drawPath(innerFlame, accent, style = sThin)
            drawLine(tint.copy(alpha = 0.72f), Offset(11.5f, 31f), Offset(28.5f, 27.5f), 1.55f, StrokeCap.Round)
            drawLine(tint.copy(alpha = 0.72f), Offset(11.5f, 27.5f), Offset(28.5f, 31f), 1.55f, StrokeCap.Round)
        }

        Ambience.CAFE -> {
            // Ceramic coffee cup + handle + saucer + two gentle steam curls.
            val cup = Path().apply {
                moveTo(11f, 17.5f)
                lineTo(25.5f, 17.5f)
                lineTo(24.2f, 26.5f)
                cubicTo(23.8f, 28.5f, 12.7f, 28.5f, 12.3f, 26.5f)
                close()
            }
            drawPath(cup, tint, style = s)
            drawArc(tint, -90f, 180f, false, Offset(22.8f, 19.2f), Size(6.2f, 6.2f), style = s)
            drawLine(tint.copy(alpha = 0.7f), Offset(9.5f, 30.8f), Offset(27.5f, 30.8f), 1.5f, StrokeCap.Round)
            listOf(15.8f, 20.6f).forEach { x ->
                val steam = Path().apply {
                    moveTo(x, 14.5f)
                    cubicTo(x - 1.8f, 12.4f, x + 1.8f, 10.6f, x, 8.8f)
                }
                drawPath(steam, accent, style = sThin)
            }
        }

        Ambience.TRAIN -> {
            // Classic front silhouette of a night train + warm headlight + perspective rails.
            drawRoundRect(tint, Offset(12.2f, 10f), Size(15.6f, 15.8f), CornerRadius(3.5f, 3.5f), style = s)
            drawLine(tint.copy(alpha = 0.7f), Offset(12.2f, 18.2f), Offset(27.8f, 18.2f), 1.3f)
            drawLine(tint.copy(alpha = 0.7f), Offset(20f, 10f), Offset(20f, 18.2f), 1.2f)
            drawCircle(accent, 1.8f, Offset(20f, 22f))
            // Converging railway tracks + ties.
            drawLine(tint.copy(alpha = 0.8f), Offset(14.5f, 26f), Offset(10f, 32f), 1.5f, StrokeCap.Round)
            drawLine(tint.copy(alpha = 0.8f), Offset(25.5f, 26f), Offset(30f, 32f), 1.5f, StrokeCap.Round)
            drawLine(tint.copy(alpha = 0.55f), Offset(12.5f, 29f), Offset(27.5f, 29f), 1.25f, StrokeCap.Round)
        }

        Ambience.OM_HUM -> {
            // Tibetan singing bowl silhouette + gentle rising resonant harmonic arcs.
            val bowl = Path().apply {
                moveTo(9.5f, 20.5f)
                lineTo(30.5f, 20.5f)
                cubicTo(30f, 27.2f, 25.8f, 30.2f, 20f, 30.2f)
                cubicTo(14.2f, 30.2f, 10f, 27.2f, 9.5f, 20.5f)
                close()
            }
            drawPath(bowl, tint, style = s)
            drawLine(tint.copy(alpha = 0.65f), Offset(14.5f, 31.8f), Offset(25.5f, 31.8f), 1.4f, StrokeCap.Round)
            // Soft rising Om harmonic ripples above the rim.
            drawArc(accent, 210f, 120f, false, Offset(14.5f, 13.5f), Size(11f, 8f), style = s)
            drawArc(accent.copy(alpha = 0.65f), 212f, 116f, false, Offset(10.5f, 9.5f), Size(19f, 12f), style = sThin)
        }

        Ambience.KISSATEN -> {
            // Vinyl turntable disc, grooves, warm brass label, and angled tonearm.
            drawCircle(tint, 11.5f, Offset(18.5f, 20.5f), style = s)
            drawCircle(tint.copy(alpha = 0.45f), 7.8f, Offset(18.5f, 20.5f), style = sThin)
            drawCircle(accent, 3.6f, Offset(18.5f, 20.5f), style = s)
            drawCircle(accent, 1.2f, Offset(18.5f, 20.5f))
            val arm = Path().apply {
                moveTo(31.5f, 11f)
                lineTo(29.8f, 22.8f)
                lineTo(25.8f, 26f)
            }
            drawPath(arm, accent, style = sThin)
            drawCircle(tint, 1.6f, Offset(31.5f, 11f))
        }

        Ambience.INTROSPECTION -> {
            // Expanding harmonic resonance arcs + tranquil brass heart.
            drawArc(tint.copy(alpha = 0.45f), 205f, 130f, false, Offset(6.5f, 9f), Size(27f, 27f), style = sThin)
            drawArc(tint.copy(alpha = 0.72f), 200f, 140f, false, Offset(10.5f, 13f), Size(19f, 19f), style = s)
            drawArc(accent, 195f, 150f, false, Offset(14.5f, 17f), Size(11f, 11f), style = s)
            drawCircle(accent, 2.2f, Offset(20f, 23f))
            drawLine(tint.copy(alpha = 0.5f), Offset(9.5f, 29.5f), Offset(30.5f, 29.5f), 1.25f, StrokeCap.Round)
        }
    }
}

private fun DrawScope.drawNoiseGlyph(
    colour: NoiseColour,
    tint: Color,
    accent: Color,
    s: Stroke,
    sThin: Stroke,
) {
    when (colour) {
        NoiseColour.BROWN -> {
            // Deep slow bass swells: two heavy wide-wavelength waves.
            val w1 = Path().apply {
                moveTo(7.5f, 17.5f)
                cubicTo(13.5f, 10.5f, 20.5f, 24.5f, 32.5f, 16.5f)
            }
            val w2 = Path().apply {
                moveTo(7.5f, 25.5f)
                cubicTo(13.5f, 18.5f, 20.5f, 32.5f, 32.5f, 24.5f)
            }
            drawPath(w1, tint, style = Stroke(2.1f, cap = StrokeCap.Round))
            drawPath(w2, accent, style = Stroke(2.1f, cap = StrokeCap.Round))
        }

        NoiseColour.PINK -> {
            // Descending 1/f natural spectrum bars (warm left, soft right).
            val heights = listOf(18f, 15f, 12f, 9.5f, 7f)
            heights.forEachIndexed { i, h ->
                val x = 10f + i * 5f
                drawLine(if (i < 2) accent else tint, Offset(x, 29f - h), Offset(x, 29f), 2.1f, StrokeCap.Round)
            }
        }

        NoiseColour.GREY -> {
            // Equal-loudness balanced profile: symmetric horizontal bars + central focus dot.
            drawLine(tint.copy(alpha = 0.6f), Offset(10f, 13.5f), Offset(30f, 13.5f), 1.6f, StrokeCap.Round)
            drawLine(tint, Offset(8f, 20f), Offset(32f, 20f), 1.9f, StrokeCap.Round)
            drawLine(tint.copy(alpha = 0.6f), Offset(12f, 26.5f), Offset(28f, 26.5f), 1.6f, StrokeCap.Round)
            drawCircle(accent, 2.3f, Offset(20f, 20f))
        }

        NoiseColour.BLUE -> {
            // Ascending crisp treble spectrum bars.
            val heights = listOf(7f, 9.5f, 12f, 15f, 18f)
            heights.forEachIndexed { i, h ->
                val x = 10f + i * 5f
                drawLine(if (i >= 3) accent else tint, Offset(x, 29f - h), Offset(x, 29f), 2.1f, StrokeCap.Round)
            }
        }

        NoiseColour.WHITE -> {
            // Uniform flat-spectrum mist: even airy dot matrix across all bands.
            val xs = listOf(10f, 15f, 20f, 25f, 30f)
            val ys = listOf(13f, 20f, 27f)
            ys.forEachIndexed { r, y ->
                xs.forEachIndexed { c, x ->
                    val isAccent = (r + c) % 3 == 0
                    drawCircle(
                        if (isAccent) accent else tint.copy(alpha = 0.8f),
                        if (isAccent) 1.65f else 1.35f,
                        Offset(x, y),
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawBandGlyph(tint: Color, accent: Color, s: Stroke, sThin: Stroke) {
    // Narrow-band targeted acoustic resonance curve + frequency peak marker.
    val bell = Path().apply {
        moveTo(8f, 27.5f)
        cubicTo(14f, 27.5f, 16.5f, 12f, 20f, 12f)
        cubicTo(23.5f, 12f, 26f, 27.5f, 32f, 27.5f)
    }
    drawPath(bell, tint, style = s)
    drawLine(accent, Offset(20f, 9.5f), Offset(20f, 29.5f), 1.4f, StrokeCap.Round)
    drawCircle(accent, 2.1f, Offset(20f, 12f))
    drawLine(tint.copy(alpha = 0.45f), Offset(8f, 27.5f), Offset(32f, 27.5f), 1.1f, StrokeCap.Round)
}
