package app.beansontoast.brume.ui

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform

/**
 * The 8 engraved monoline acoustic medallions for Home (100% colourblind-safe, pure vector Canvas
 * on a 40×40 coordinate space). Every medallion holds a distinct geometry even in pure greyscale.
 */
@Composable
fun EngravedMedallion(
    fn: Fn,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    accent: Color = MaterialTheme.colorScheme.primary,
    discFill: Color? = null,
    ringColor: Color? = null,
) {
    val pigments = brumePigments()
    val fill = discFill ?: when (fn) {
        Fn.SLEEP -> pigments.sleepAccent.copy(alpha = 0.16f)
        Fn.SETTLE -> pigments.settleAccent.copy(alpha = 0.16f)
        Fn.BREATHE -> pigments.breathChip
        Fn.MEDITATE -> pigments.meditateChip
        Fn.TONES -> pigments.tonesChip
        Fn.EAR -> pigments.earChip
        Fn.JOURNAL -> pigments.journalChip
        Fn.LEARN, Fn.SETTINGS -> pigments.learnChip
        Fn.MUSIC -> pigments.journalChip
    }
    val ring = ringColor ?: fill.copy(alpha = 0f)
    Canvas(modifier) {
        val u = minOf(size.width, size.height) / 40f
        val dx = (size.width - 40f * u) / 2f
        val dy = (size.height - 40f * u) / 2f
        withTransform({ translate(dx, dy); scale(u, u, Offset.Zero) }) {
            val s = Stroke(width = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val sThin = Stroke(width = 1.3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawCircle(fill, radius = 18.8f, center = Offset(20f, 20f))
            if (ring.alpha > 0f) {
                drawCircle(ring, radius = 18.8f, center = Offset(20f, 20f), style = Stroke(width = 1.0f))
            }

            when (fn) {
                Fn.MUSIC -> {
                    // Engraved vinyl record + warm brass center label & sleek tonearm.
                    drawCircle(tint, radius = 11.2f, center = Offset(18.5f, 20.5f), style = s)
                    drawCircle(tint.copy(alpha = 0.42f), radius = 7.5f, center = Offset(18.5f, 20.5f), style = sThin)
                    drawCircle(accent, radius = 3.5f, center = Offset(18.5f, 20.5f), style = s)
                    drawCircle(accent, radius = 1.2f, center = Offset(18.5f, 20.5f))
                    val arm = Path().apply {
                        moveTo(31.2f, 11.2f)
                        lineTo(29.6f, 22.5f)
                        lineTo(25.8f, 25.5f)
                    }
                    drawPath(arm, accent, style = sThin)
                    drawCircle(tint, radius = 1.5f, center = Offset(31.2f, 11.2f))
                }
                Fn.SLEEP -> {
                    // Crescent moon in brass + two slow horizon waves.
                    val moon = Path().apply {
                        moveTo(22.8f, 10.6f)
                        cubicTo(17.4f, 11.4f, 15.2f, 17.6f, 19.2f, 20.6f)
                        cubicTo(22.2f, 22.8f, 26.8f, 21.8f, 28.4f, 18.8f)
                        cubicTo(24.2f, 19.6f, 21.2f, 15.4f, 22.8f, 10.6f)
                        close()
                    }
                    drawPath(moon, accent, style = s)
                    val w1 = Path().apply {
                        moveTo(8.5f, 25.8f)
                        cubicTo(12f, 23.8f, 15.5f, 23.8f, 19f, 25.8f)
                        cubicTo(22.5f, 27.8f, 26.5f, 27.8f, 31.5f, 25.8f)
                    }
                    val w2 = Path().apply {
                        moveTo(10.8f, 29.8f)
                        cubicTo(13.8f, 28.2f, 16.8f, 28.2f, 20f, 29.8f)
                        cubicTo(23.2f, 31.4f, 26.2f, 31.4f, 29.2f, 29.8f)
                    }
                    drawPath(w1, tint.copy(alpha = 0.88f), style = s)
                    drawPath(w2, tint.copy(alpha = 0.48f), style = sThin)
                }

                Fn.SETTLE -> {
                    // Balanced daytime waves + quiet brass centre dot.
                    val w1 = Path().apply {
                        moveTo(7.5f, 18f)
                        cubicTo(11.5f, 13f, 15.5f, 13f, 20f, 18f)
                        cubicTo(24.5f, 23f, 28.5f, 23f, 32.5f, 18f)
                    }
                    val w2 = Path().apply {
                        moveTo(7.5f, 23.8f)
                        cubicTo(11.5f, 19.8f, 15.5f, 19.8f, 20f, 23.8f)
                        cubicTo(24.5f, 27.8f, 28.5f, 27.8f, 32.5f, 23.8f)
                    }
                    drawPath(w1, tint, style = s)
                    drawPath(w2, tint.copy(alpha = 0.55f), style = sThin)
                    drawCircle(accent, radius = 2.2f, center = Offset(20f, 18f))
                }

                Fn.BREATHE -> {
                    // Four concentric breath rings with brass heart.
                    drawCircle(tint.copy(alpha = 0.30f), radius = 14.2f, center = Offset(20f, 20f), style = sThin)
                    drawCircle(tint.copy(alpha = 0.56f), radius = 10.2f, center = Offset(20f, 20f), style = sThin)
                    drawCircle(accent.copy(alpha = 0.85f), radius = 6.4f, center = Offset(20f, 20f), style = s)
                    drawCircle(accent, radius = 2.3f, center = Offset(20f, 20f))
                }

                Fn.MEDITATE -> {
                    // Calm stone ripples in perspective.
                    drawOval(tint.copy(alpha = 0.38f), Offset(7f, 17f), Size(26f, 10.5f), style = sThin)
                    drawOval(tint.copy(alpha = 0.72f), Offset(11.5f, 19f), Size(17f, 6.8f), style = sThin)
                    drawOval(accent, Offset(16.2f, 13.8f), Size(7.6f, 4.2f), style = s)
                }

                Fn.TONES -> {
                    // Four tuned vertical stems with note beads.
                    val xs = listOf(12.2f, 17.4f, 22.6f, 27.8f)
                    val top = listOf(14.5f, 11f, 13.5f, 11.8f)
                    val bot = listOf(27f, 29f, 25.5f, 28f)
                    val dot = listOf(21f, 17f, 20f, 16f)
                    xs.indices.forEach { i ->
                        drawLine(tint.copy(alpha = 0.8f), Offset(xs[i], top[i]), Offset(xs[i], bot[i]), 1.35f, StrokeCap.Round)
                        drawCircle(if (i == 1 || i == 3) accent else tint, 1.8f, Offset(xs[i], dot[i]))
                    }
                }

                Fn.EAR -> {
                    // Stylised ear profile with two gentle acoustic arcs.
                    val ear = Path().apply {
                        moveTo(18.5f, 14f)
                        cubicTo(18.5f, 10.8f, 21f, 8.8f, 23.6f, 9f)
                        cubicTo(26.6f, 9.2f, 28.2f, 11.8f, 27.8f, 14.8f)
                        cubicTo(27.4f, 17.6f, 25.6f, 19f, 24.8f, 20.8f)
                        cubicTo(24f, 22.6f, 24.2f, 24.8f, 22.4f, 26.2f)
                        cubicTo(21f, 27.2f, 19.2f, 27f, 18.6f, 25.6f)
                    }
                    val inner = Path().apply {
                        moveTo(21f, 15.2f)
                        cubicTo(21.2f, 13.4f, 22.4f, 12.4f, 23.8f, 12.7f)
                        cubicTo(25.2f, 13f, 25.8f, 14.5f, 25.3f, 15.9f)
                        cubicTo(24.8f, 17.2f, 23.5f, 17.7f, 23.3f, 19.3f)
                    }
                    drawPath(ear, tint, style = s)
                    drawPath(inner, tint.copy(alpha = 0.7f), style = sThin)
                    drawArc(accent, 145f, 70f, false, Offset(11.5f, 14f), Size(10f, 12f), style = sThin)
                    drawArc(accent.copy(alpha = 0.55f), 145f, 70f, false, Offset(8.5f, 11.5f), Size(14f, 17f), style = sThin)
                }

                Fn.JOURNAL -> {
                    // Three ledger lines with daily ink/brass dots.
                    listOf(15f, 21f, 27f).forEach { y ->
                        drawLine(tint.copy(alpha = 0.35f), Offset(9.5f, y), Offset(30.5f, y), 1.2f, StrokeCap.Round)
                    }
                    drawCircle(tint, 1.9f, Offset(12.2f, 24f))
                    drawCircle(accent, 2.0f, Offset(17.5f, 18.8f))
                    drawCircle(tint, 1.9f, Offset(23f, 21f), style = sThin)
                    drawCircle(accent, 2.0f, Offset(28.2f, 16f))
                }

                Fn.LEARN, Fn.SETTINGS -> {
                    // Open archival book + quiet brass halo arc.
                    val left = Path().apply {
                        moveTo(20f, 17f)
                        cubicTo(17.5f, 15.5f, 14f, 15.5f, 11.5f, 17f)
                        lineTo(11.5f, 27.5f)
                        cubicTo(14f, 26.1f, 17.5f, 26.1f, 20f, 27.5f)
                    }
                    val right = Path().apply {
                        moveTo(20f, 17f)
                        cubicTo(22.5f, 15.5f, 26f, 15.5f, 28.5f, 17f)
                        lineTo(28.5f, 27.5f)
                        cubicTo(26f, 26.1f, 22.5f, 26.1f, 20f, 27.5f)
                    }
                    drawLine(tint, Offset(20f, 17f), Offset(20f, 27.5f), 1.3f, StrokeCap.Round)
                    drawPath(left, tint, style = sThin)
                    drawPath(right, tint, style = sThin)
                    drawArc(accent, 210f, 120f, false, Offset(14.5f, 11.2f), Size(11f, 8f), style = sThin)
                }
            }
        }
    }
}
