package app.beansontoast.brume.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import app.beansontoast.brume.core.sound.MixLayer
import app.beansontoast.brume.core.sound.NoiseColour
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.design.rememberReducedMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * « Relief sonore » — layered living Japanese haiga diorama drawn in crisp Compose Canvas.
 *
 * Every active sound in the user's mix contributes its own flat line-art motif (ink + warm brass),
 * subtly scaled in visual relief and opacity by its mix level. Combining layers composes a single
 * serene vignette (e.g. Rain + Cafe + Fire draws falling rain, a steaming cup with soft floating
 * murmur arcs, and glowing hearth flames around the resting cat).
 *
 * Pure sine/linear ambient motion; freezes peacefully when paused, `still = true`, or under
 * reduced motion.
 */

@Composable
private fun dioramaPhase(durationMs: Int, animate: Boolean): Float {
    if (!animate) return 0.32f
    val transition = rememberInfiniteTransition(label = "diorama")
    val p by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMs, easing = LinearEasing), RepeatMode.Restart),
        label = "dioramaPhase",
    )
    return p
}

private fun dSine01(phase: Float): Float = (1f - cos(phase * 2f * PI.toFloat())) / 2f
private fun dSine(phase: Float): Float = sin(phase * 2f * PI.toFloat())

@Composable
fun SoundscapeDiorama(
    layers: List<MixLayer>,
    levels: Map<Sound, Float>,
    playing: Boolean,
    modifier: Modifier = Modifier,
    showCat: Boolean = true,
    showFloor: Boolean = true,
    still: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val ink = scheme.onSurface
    val card = scheme.surfaceContainerLowest
    val brass = scheme.primary

    val animate = playing && !still && !rememberReducedMotion()
    val slow = dioramaPhase(7200, animate)
    val medium = dioramaPhase(4400, animate)
    val drift = dioramaPhase(3200, animate)
    val fast = dioramaPhase(2200, animate)

    val noises = layers.mapNotNull { layer ->
        when (val s = layer.sound) {
            is Sound.Noise -> s to (levels[s] ?: 0.5f).coerceIn(0.15f, 1f)
            is Sound.Band -> s to (levels[s] ?: 0.5f).coerceIn(0.15f, 1f)
            else -> null
        }
    }
    val ambiences = layers.mapNotNull { layer ->
        val rec = layer.sound as? Sound.Recorded ?: return@mapNotNull null
        rec.ambience to (levels[rec] ?: 0.5f).coerceIn(0.15f, 1f)
    }

    Canvas(modifier) {
        val vw = 240f
        val vh = 76f
        val scale = minOf(size.width / vw, size.height / vh)
        val dx = (size.width - vw * scale) / 2f
        val dy = (size.height - vh * scale) / 2f

        withTransform({ translate(dx, dy); scale(scale, scale, Offset.Zero) }) {
            val stroke = Stroke(width = 1.3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val fine = Stroke(width = 1.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val horizonY = 62f

            // 1. Acoustic relief strata from active synthetic noises / pitch band.
            for ((sound, lvl) in noises) {
                drawNoiseRelief(sound, lvl, slow, medium, ink, brass, horizonY)
            }

            // 2. Sky & distant ambience layers (Night, Storm, Birds, Train, Wind).
            for ((amb, lvl) in ambiences) {
                when (amb) {
                    Ambience.NIGHT -> drawNightLayer(lvl, slow, medium, brass, ink)
                    Ambience.STORM -> drawStormClouds(lvl, slow, medium, ink, brass)
                    Ambience.BIRDS -> drawBirdsLayer(lvl, slow, medium, ink)
                    Ambience.TRAIN -> drawTrainHorizon(lvl, drift, ink, fine, horizonY)
                    Ambience.WIND -> drawWindLayer(lvl, medium, drift, ink, brass, horizonY)
                    Ambience.OM_HUM, Ambience.INTROSPECTION -> drawIntrospectionLayer(lvl, slow, medium, ink, brass)
                    else -> Unit
                }
            }

            // 3. Horizon floor rule.
            if (showFloor) {
                drawLine(ink.copy(alpha = 0.28f), Offset(10f, horizonY), Offset(230f, horizonY), 1.15f, StrokeCap.Round)
            }

            // 4. Water & rain layers (Rain, Rain Terrace, Storm rain, Sea, Stream).
            for ((amb, lvl) in ambiences) {
                when (amb) {
                    Ambience.RAIN -> drawRainLayer(lvl, fast, medium, ink, brass, horizonY, terrace = false)
                    Ambience.RAIN_TERRACE -> drawRainLayer(lvl, fast, medium, ink, brass, horizonY, terrace = true)
                    Ambience.STORM -> drawRainLayer(lvl * 0.9f, fast, medium, ink, brass, horizonY, terrace = false)
                    Ambience.SEA -> drawSeaLayer(lvl, slow, ink, brass, horizonY)
                    Ambience.STREAM -> drawStreamLayer(lvl, drift, ink, brass, horizonY)
                    else -> Unit
                }
            }

            // 5. Cozy foreground vignettes (Cafe on left, Hearth Fire on right, Kissaten lamp/vinyl, Resting Cat at center).
            for ((amb, lvl) in ambiences) {
                when (amb) {
                    Ambience.CAFE -> drawCafeVoicesLayer(lvl, medium, drift, ink, card, brass, stroke, horizonY)
                    Ambience.FIRE -> drawFireLayer(lvl, fast, medium, ink, brass, stroke, horizonY)
                    Ambience.KISSATEN -> drawKissatenLayer(lvl, slow, medium, ink, card, brass, stroke, fine, horizonY)
                    else -> Unit
                }
            }

            if (showCat) {
                drawCenterCat(medium, slow, ink, card, brass, stroke, horizonY)
            }
        }
    }
}

private fun DrawScope.drawNoiseRelief(
    sound: Sound,
    level: Float,
    slow: Float,
    medium: Float,
    ink: Color,
    brass: Color,
    horizonY: Float,
) {
    val alpha = 0.16f + 0.34f * level
    val ampScale = 0.45f + 0.75f * level
    when (sound) {
        is Sound.Noise -> when (sound.colour) {
            NoiseColour.BROWN -> {
                // Deep low-slung terrain swells hugging the horizon.
                for (i in 0 until 2) {
                    val baseY = horizonY - 6f - i * 8f
                    val path = Path()
                    for (x in 14..226 step 6) {
                        val nx = (x - 14f) / 212f
                        val env = sin(nx * PI.toFloat())
                        val y = baseY - env * (5.5f * ampScale) * dSine01((nx * 1.4f + slow + i * 0.35f) % 1f)
                        if (x == 14) path.moveTo(x.toFloat(), y) else path.lineTo(x.toFloat(), y)
                    }
                    drawPath(path, ink.copy(alpha = alpha * (1f - i * 0.25f)), style = Stroke(1.6f - i * 0.3f, cap = StrokeCap.Round))
                }
            }
            NoiseColour.PINK -> {
                // Soft drifting mid-height mist ribbons.
                for (i in 0 until 3) {
                    val baseY = 30f + i * 10f
                    val path = Path()
                    for (x in 18..222 step 6) {
                        val nx = (x - 18f) / 204f
                        val env = sin(nx * PI.toFloat())
                        val y = baseY + env * (3.2f * ampScale) * dSine((nx * 2.2f + slow * (1f + i * 0.2f) + i * 0.3f) % 1f)
                        if (x == 18) path.moveTo(x.toFloat(), y) else path.lineTo(x.toFloat(), y)
                    }
                    drawPath(path, brass.copy(alpha = alpha * (0.95f - i * 0.2f)), style = Stroke(1.2f, cap = StrokeCap.Round))
                }
            }
            NoiseColour.GREY -> {
                // Calm balanced tapered ink strata.
                listOf(28f to 22f, 40f to 36f, 51f to 50f).forEachIndexed { i, (y, inset) ->
                    val driftX = dSine((slow + i * 0.28f) % 1f) * 4f * ampScale
                    drawLine(
                        ink.copy(alpha = alpha * (1f - i * 0.2f)),
                        Offset(inset + driftX, y),
                        Offset(240f - inset + driftX, y),
                        1.25f,
                        StrokeCap.Round,
                    )
                }
            }
            NoiseColour.BLUE -> {
                // Fine airy high-band ripples floating high in the frame.
                for (i in 0 until 4) {
                    val baseY = 12f + i * 7.5f
                    val path = Path()
                    for (x in 24..216 step 5) {
                        val nx = (x - 24f) / 192f
                        val env = sin(nx * PI.toFloat())
                        val y = baseY + env * (1.8f * ampScale) * dSine((nx * 4.5f + medium + i * 0.22f) % 1f)
                        if (x == 24) path.moveTo(x.toFloat(), y) else path.lineTo(x.toFloat(), y)
                    }
                    drawPath(path, brass.copy(alpha = alpha * (0.85f - i * 0.14f)), style = Stroke(0.95f, cap = StrokeCap.Round))
                }
            }
            NoiseColour.WHITE -> {
                // Delicate drifting mist flecks across the canvas.
                for (i in 0 until 22) {
                    val fx = 18f + ((i * 37 + 11) % 204)
                    val fy = 12f + ((i * 23 + 7) % 44)
                    val bob = dSine((medium + i * 0.13f) % 1f) * 2.2f * ampScale
                    val twinkle = 0.45f + 0.55f * dSine01((slow + i * 0.19f) % 1f)
                    drawCircle(ink.copy(alpha = alpha * twinkle * 0.85f), 0.9f + (i % 2) * 0.35f, Offset(fx, fy + bob))
                }
            }
        }
        is Sound.Band -> {
            // Focused harmonic crest shaped gently around center.
            val path = Path()
            for (x in 30..210 step 5) {
                val nx = (x - 30f) / 180f
                val bell = sin(nx * PI.toFloat()).let { it * it }
                val y = 40f - bell * (11f * ampScale) * (0.75f + 0.25f * dSine01(medium))
                if (x == 30) path.moveTo(x.toFloat(), y) else path.lineTo(x.toFloat(), y)
            }
            drawPath(path, brass.copy(alpha = alpha * 1.1f), style = Stroke(1.35f, cap = StrokeCap.Round))
        }
        else -> Unit
    }
}

private fun DrawScope.drawCafeVoicesLayer(
    level: Float,
    medium: Float,
    drift: Float,
    ink: Color,
    card: Color,
    brass: Color,
    stroke: Stroke,
    horizonY: Float,
) {
    val alpha = (0.48f + 0.52f * level).coerceAtMost(1f)
    val baseX = 42f
    // Warm ceramic teacup on saucer on the left foreground.
    val cup = Path().apply {
        moveTo(baseX - 11f, horizonY - 12f)
        lineTo(baseX + 11f, horizonY - 12f)
        cubicTo(baseX + 11f, horizonY - 2f, baseX + 6f, horizonY, baseX, horizonY)
        cubicTo(baseX - 6f, horizonY, baseX - 11f, horizonY - 2f, baseX - 11f, horizonY - 12f)
        close()
    }
    drawPath(cup, card.copy(alpha = alpha))
    drawPath(cup, ink.copy(alpha = alpha), style = stroke)
    val handle = Path().apply {
        moveTo(baseX + 10.5f, horizonY - 9.5f)
        cubicTo(baseX + 15.5f, horizonY - 9.5f, baseX + 15.5f, horizonY - 3.5f, baseX + 9.5f, horizonY - 3.5f)
    }
    drawPath(handle, ink.copy(alpha = alpha), style = Stroke(1.15f, cap = StrokeCap.Round))
    drawLine(ink.copy(alpha = alpha * 0.7f), Offset(baseX - 14f, horizonY), Offset(baseX + 14f, horizonY), 1.3f, StrokeCap.Round)

    // Rising soft steam ribbon above the cup.
    for (i in 0 until 2) {
        val p = (medium + i * 0.5f) % 1f
        val fade = sin(p * PI.toFloat())
        val sx = baseX - 3f + i * 6f
        val sy = horizonY - 15f - p * 14f
        val sway = dSine((p + i * 0.3f) % 1f) * 2.5f
        val steam = Path().apply {
            moveTo(sx, sy + 6f)
            quadraticTo(sx + sway, sy + 2.5f, sx - sway * 0.5f, sy - 2f)
        }
        drawPath(steam, brass.copy(alpha = alpha * fade * 0.85f), style = Stroke(1.1f, cap = StrokeCap.Round))
    }

    // Floating minimalist murmur bubbles & voice-relief arcs rising beside the cup.
    data class Murmur(val bx: Float, val by: Float, val w: Float, val h: Float, val offset: Float, val accent: Boolean)
    val murmurs = listOf(
        Murmur(baseX + 19f, horizonY - 24f, 13f, 8f, 0.0f, true),
        Murmur(baseX + 34f, horizonY - 34f, 10f, 6.5f, 0.35f, false),
        Murmur(baseX - 16f, horizonY - 29f, 9f, 6f, 0.68f, true),
    )
    for (m in murmurs) {
        val p = (drift + m.offset) % 1f
        val fade = sin(p * PI.toFloat()) * (0.45f + 0.55f * level)
        val ty = m.by - p * 9f
        val tx = m.bx + dSine((p + m.offset) % 1f) * 2.2f
        val col = (if (m.accent) brass else ink).copy(alpha = alpha * fade * 0.78f)
        drawRoundRect(
            color = col,
            topLeft = Offset(tx - m.w / 2f, ty - m.h / 2f),
            size = Size(m.w, m.h),
            cornerRadius = CornerRadius(m.h / 2f, m.h / 2f),
            style = Stroke(1.05f, cap = StrokeCap.Round),
        )
        // Soft inner voice-relief wave line inside the bubble.
        val wave = Path().apply {
            moveTo(tx - m.w * 0.28f, ty)
            quadraticTo(tx, ty - 1.5f * level, tx + m.w * 0.28f, ty)
        }
        drawPath(wave, col, style = Stroke(0.95f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawRainLayer(
    level: Float,
    fast: Float,
    medium: Float,
    ink: Color,
    brass: Color,
    horizonY: Float,
    terrace: Boolean,
) {
    val alpha = 0.28f + 0.52f * level
    val count = (9 + (level * 9).toInt()).coerceIn(8, 18)
    for (i in 0 until count) {
        val p = (fast + (i * 0.137f)) % 1f
        val x0 = 16f + ((i * 29 + 13) % 208) - p * 9f
        val y0 = 6f + p * (horizonY - 12f)
        val len = 5.5f + (i % 3) * 2f
        val fade = sin(p * PI.toFloat())
        drawLine(
            ink.copy(alpha = alpha * fade * 0.85f),
            Offset(x0, y0),
            Offset(x0 - len * 0.24f, y0 + len),
            1.05f,
            StrokeCap.Round,
        )
    }
    // Concentric ripples blooming gently on the horizon surface.
    for (r in 0 until 4) {
        val p = (medium + r * 0.25f) % 1f
        val rx = 34f + r * 56f
        val rad = 2f + p * (9f + 4f * level)
        val fade = (1f - p) * alpha
        drawOval(
            color = brass.copy(alpha = fade * 0.75f),
            topLeft = Offset(rx - rad, horizonY - rad * 0.26f),
            size = Size(rad * 2f, rad * 0.52f),
            style = Stroke(0.95f),
        )
    }
    if (terrace) {
        // Subtle terrace eave line overhead on the left.
        drawLine(ink.copy(alpha = alpha * 0.55f), Offset(10f, 10f), Offset(64f, 10f), 1.4f, StrokeCap.Round)
        drawLine(ink.copy(alpha = alpha * 0.4f), Offset(18f, 10f), Offset(18f, 15f), 1.1f, StrokeCap.Round)
    }
}

private fun DrawScope.drawStormClouds(
    level: Float,
    slow: Float,
    medium: Float,
    ink: Color,
    brass: Color,
) {
    val alpha = 0.35f + 0.45f * level
    val driftX = dSine(slow) * 6f
    // Soft cloud silhouette at top left/center.
    val cloud = Path().apply {
        moveTo(52f + driftX, 18f)
        cubicTo(52f + driftX, 11f, 64f + driftX, 10f, 68f + driftX, 14f)
        cubicTo(74f + driftX, 7f, 92f + driftX, 8f, 95f + driftX, 15f)
        cubicTo(103f + driftX, 13f, 108f + driftX, 18f, 104f + driftX, 21f)
        lineTo(54f + driftX, 21f)
        close()
    }
    drawPath(cloud, ink.copy(alpha = alpha * 0.65f), style = Stroke(1.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    // Soft distant warm sheet-lightning breath (slow cosine glow, never harsh).
    val glow = dSine01(medium).let { it * it * it }
    drawLine(
        brass.copy(alpha = alpha * glow * 0.65f),
        Offset(78f + driftX, 21f),
        Offset(74f + driftX, 28f),
        1.25f,
        StrokeCap.Round,
    )
    drawLine(
        brass.copy(alpha = alpha * glow * 0.65f),
        Offset(74f + driftX, 28f),
        Offset(79f + driftX, 34f),
        1.1f,
        StrokeCap.Round,
    )
}

private fun DrawScope.drawSeaLayer(
    level: Float,
    slow: Float,
    ink: Color,
    brass: Color,
    horizonY: Float,
) {
    val alpha = 0.35f + 0.55f * level
    for (row in 0 until 2) {
        val y0 = horizonY + 3f + row * 6f
        val path = Path()
        for (x in 12..228 step 6) {
            val nx = (x - 12f) / 216f
            val y = y0 + (2.4f + 1.6f * level) * dSine((nx * 3f - slow + row * 0.42f + 1f) % 1f)
            if (x == 12) path.moveTo(x.toFloat(), y) else path.lineTo(x.toFloat(), y)
        }
        val col = if (row == 0) ink else brass
        drawPath(path, col.copy(alpha = alpha * (0.85f - row * 0.2f)), style = Stroke(1.25f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawStreamLayer(
    level: Float,
    drift: Float,
    ink: Color,
    brass: Color,
    horizonY: Float,
) {
    val alpha = 0.35f + 0.5f * level
    // Three smooth flowing water streaks + two zen pebbles near the bank.
    for (i in 0 until 3) {
        val p = (drift + i * 0.33f) % 1f
        val x = 18f + p * 190f
        val y = horizonY + 3.5f + (i % 2) * 4.5f
        val fade = sin(p * PI.toFloat())
        val curve = Path().apply {
            moveTo(x, y)
            quadraticTo(x + 10f, y - 2.2f, x + 20f, y)
        }
        drawPath(curve, brass.copy(alpha = alpha * fade), style = Stroke(1.15f, cap = StrokeCap.Round))
    }
    drawOval(ink.copy(alpha = alpha * 0.65f), Offset(164f, horizonY - 4.5f), Size(10f, 4.5f), style = Stroke(1.1f))
    drawOval(ink.copy(alpha = alpha * 0.55f), Offset(175f, horizonY - 3.2f), Size(6.5f, 3.2f), style = Stroke(1.0f))
}

private fun DrawScope.drawWindLayer(
    level: Float,
    medium: Float,
    drift: Float,
    ink: Color,
    brass: Color,
    horizonY: Float,
) {
    val alpha = 0.30f + 0.55f * level
    for (i in 0 until 3) {
        val p = (drift + i * 0.33f) % 1f
        val fade = sin(p * PI.toFloat())
        val x0 = 14f + p * 165f
        val y0 = 18f + i * 13f
        val gust = Path().apply {
            moveTo(x0, y0)
            cubicTo(x0 + 18f, y0 - 3.5f * level, x0 + 34f, y0 + 3.5f * level, x0 + 48f, y0 - 1f)
            quadraticTo(x0 + 53f, y0 - 4f, x0 + 49f, y0 - 6f)
        }
        drawPath(gust, (if (i == 1) brass else ink).copy(alpha = alpha * fade * 0.8f), style = Stroke(1.1f, cap = StrokeCap.Round))
    }
    // Two slender reeds swaying smoothly near the left edge.
    val sway = dSine(medium) * (4f + 4f * level)
    for (r in 0 until 2) {
        val bx = 20f + r * 6f
        val h = 16f - r * 3f
        val reed = Path().apply {
            moveTo(bx, horizonY)
            quadraticTo(bx + sway * 0.5f, horizonY - h * 0.6f, bx + sway, horizonY - h)
        }
        drawPath(reed, ink.copy(alpha = alpha * 0.7f), style = Stroke(1.15f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawBirdsLayer(
    level: Float,
    slow: Float,
    medium: Float,
    ink: Color,
) {
    val alpha = 0.38f + 0.52f * level
    for (i in 0 until 3) {
        val p = (slow + i * 0.31f) % 1f
        val fade = sin(p * PI.toFloat())
        val x = 22f + p * 196f
        val y = 13f + i * 7f + dSine((medium + i * 0.4f) % 1f) * 2.5f
        val flap = dSine((medium * 2f + i * 0.3f) % 1f) * 2.2f
        val span = 6.5f - i * 0.9f
        val bird = Path().apply {
            moveTo(x - span, y - flap)
            quadraticTo(x - span * 0.45f, y - 3.2f, x, y)
            quadraticTo(x + span * 0.45f, y - 3.2f, x + span, y - flap)
        }
        drawPath(bird, ink.copy(alpha = alpha * fade), style = Stroke(1.15f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawNightLayer(
    level: Float,
    slow: Float,
    medium: Float,
    brass: Color,
    ink: Color,
) {
    val alpha = 0.45f + 0.55f * level
    // Gentle crescent moon at top right.
    val rock = dSine(slow) * 6f
    withTransform({ rotate(rock, Offset(202f, 16f)) }) {
        val moon = Path().apply {
            moveTo(200f, 10f)
            cubicTo(195.5f, 11.2f, 194.2f, 17f, 198f, 19.8f)
            cubicTo(201f, 21.8f, 204.8f, 21f, 206.2f, 18.2f)
            cubicTo(202f, 19f, 199f, 14.8f, 200f, 10f)
            close()
        }
        drawPath(moon, brass.copy(alpha = alpha * 0.9f), style = Stroke(1.3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    // Twinkling tiny stars + drifting fireflies.
    listOf(180f to 13f, 216f to 14f, 189f to 24f).forEachIndexed { i, (sx, sy) ->
        val tw = 0.35f + 0.65f * dSine01((medium + i * 0.33f) % 1f)
        drawLine(brass.copy(alpha = alpha * tw), Offset(sx, sy - 2f), Offset(sx, sy + 2f), 1.0f, StrokeCap.Round)
        drawLine(brass.copy(alpha = alpha * tw), Offset(sx - 2f, sy), Offset(sx + 2f, sy), 1.0f, StrokeCap.Round)
    }
    for (f in 0 until 3) {
        val fx = 152f + f * 24f + dSine((slow + f * 0.4f) % 1f) * 6f
        val fy = 40f + f * 5f + dSine((medium + f * 0.27f) % 1f) * 4f
        val glow = 0.25f + 0.75f * dSine01((medium + f * 0.37f) % 1f)
        drawCircle(brass.copy(alpha = alpha * glow * 0.9f), 1.4f, Offset(fx, fy))
        drawCircle(ink.copy(alpha = alpha * glow * 0.2f), 3.2f, Offset(fx, fy))
    }
}

private fun DrawScope.drawFireLayer(
    level: Float,
    fast: Float,
    medium: Float,
    ink: Color,
    brass: Color,
    stroke: Stroke,
    horizonY: Float,
) {
    val alpha = (0.48f + 0.52f * level).coerceAtMost(1f)
    val fx = 196f
    // Crossed minimalist firewood logs.
    drawLine(ink.copy(alpha = alpha * 0.85f), Offset(fx - 12f, horizonY), Offset(fx + 10f, horizonY - 5f), 1.5f, StrokeCap.Round)
    drawLine(ink.copy(alpha = alpha * 0.85f), Offset(fx - 10f, horizonY - 5f), Offset(fx + 12f, horizonY), 1.5f, StrokeCap.Round)
    // Swaying outer & inner line-art flames.
    val sway = dSine(fast) * (2.2f + 1.5f * level)
    val h = 15f + 7f * level + dSine01(medium) * 2.5f
    val outer = Path().apply {
        moveTo(fx - 7f, horizonY - 3f)
        cubicTo(fx - 9f, horizonY - h * 0.55f, fx - 2f + sway * 0.6f, horizonY - h * 0.85f, fx + sway, horizonY - h)
        cubicTo(fx + 4f + sway * 0.5f, horizonY - h * 0.75f, fx + 9f, horizonY - h * 0.45f, fx + 7f, horizonY - 3f)
    }
    val inner = Path().apply {
        moveTo(fx - 3.5f, horizonY - 3f)
        quadraticTo(fx - sway * 0.4f, horizonY - h * 0.6f, fx + 3.5f, horizonY - 3f)
    }
    drawPath(outer, brass.copy(alpha = alpha), style = stroke)
    drawPath(inner, ink.copy(alpha = alpha * 0.75f), style = Stroke(1.1f, cap = StrokeCap.Round))
    // Soft rising embers.
    for (e in 0 until 3) {
        val p = (medium + e * 0.33f) % 1f
        val fade = sin(p * PI.toFloat())
        val ex = fx - 4f + e * 4f + dSine((p + e * 0.25f) % 1f) * 3f
        val ey = horizonY - h - 2f - p * 14f
        drawCircle(brass.copy(alpha = alpha * fade * 0.85f), 1.15f, Offset(ex, ey))
    }
}

private fun DrawScope.drawTrainHorizon(
    level: Float,
    drift: Float,
    ink: Color,
    fine: Stroke,
    horizonY: Float,
) {
    val alpha = 0.30f + 0.45f * level
    // Gliding distant poles & soft sleeper rhythm passing smoothly leftwards.
    val spacing = 56f
    val offset = drift * spacing
    for (i in 0..4) {
        val x = 236f - i * spacing - offset
        if (x in 14f..226f) {
            val edgeFade = sin(((x - 14f) / 212f) * PI.toFloat())
            drawLine(ink.copy(alpha = alpha * edgeFade * 0.75f), Offset(x, horizonY - 22f), Offset(x, horizonY), 1.05f, StrokeCap.Round)
            drawLine(ink.copy(alpha = alpha * edgeFade * 0.55f), Offset(x - 3f, horizonY - 19f), Offset(x + 3f, horizonY - 19f), 1.0f, StrokeCap.Round)
        }
    }
    // Overhead gliding wire curve.
    val wire = Path().apply {
        moveTo(14f, horizonY - 19f)
        quadraticTo(120f, horizonY - 15f, 226f, horizonY - 19f)
    }
    drawPath(wire, ink.copy(alpha = alpha * 0.35f), style = fine)
}

private fun DrawScope.drawCenterCat(
    medium: Float,
    slow: Float,
    ink: Color,
    card: Color,
    brass: Color,
    stroke: Stroke,
    horizonY: Float,
) {
    val breath = dSine01(medium)
    val tail = dSine(slow)
    // Positioned calmly at center (x ≈ 120) perched on horizonY.
    withTransform({ translate(68f, horizonY - 37f) }) {
        withTransform({
            scale(1f + 0.02f * breath, 1f + 0.11f * breath, Offset(52f, 37f))
            translate(0f, -1.4f * breath)
        }) {
            val body = Path().apply {
                moveTo(36f, 37f)
                cubicTo(31f, 37f, 27f, 33.5f, 27f, 28.5f)
                cubicTo(27f, 24f, 30.5f, 20.5f, 35.5f, 20f)
                lineTo(37.5f, 14.5f)
                lineTo(41.7f, 18.3f)
                cubicTo(43.9f, 17.6f, 46.5f, 17.6f, 48.7f, 18.3f)
                lineTo(52.9f, 14.5f)
                lineTo(54.9f, 20f)
                cubicTo(61.4f, 20.5f, 68.9f, 23.5f, 71.4f, 29.5f)
                cubicTo(73.2f, 33.7f, 70.8f, 37f, 66f, 37f)
                close()
            }
            drawPath(body, card)
            drawPath(body, ink, style = stroke)
            val eyeL = Path().apply { moveTo(36.5f, 27.5f); quadraticTo(39f, 29.4f, 41.5f, 27.5f) }
            val eyeR = Path().apply { moveTo(46.5f, 27.5f); quadraticTo(49f, 29.4f, 51.5f, 27.5f) }
            val nose = Path().apply { moveTo(43.2f, 30.2f); lineTo(44.4f, 31.2f); lineTo(45.6f, 30.2f) }
            drawPath(eyeL, ink, style = Stroke(1.2f, cap = StrokeCap.Round))
            drawPath(eyeR, ink, style = Stroke(1.2f, cap = StrokeCap.Round))
            drawPath(nose, ink, style = Stroke(1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        withTransform({ rotate(tail * 9f, Offset(71f, 36.5f)) }) {
            val tailPath = Path().apply {
                moveTo(71f, 37f)
                cubicTo(75.5f, 37f, 79.5f, 34.8f, 79.5f, 31.5f)
                cubicTo(79.5f, 28.9f, 77.1f, 27.5f, 74.5f, 28f)
            }
            drawPath(tailPath, ink.copy(alpha = 0.86f), style = stroke)
        }
        // Subtle brass sleep wisp above the cat.
        val wp = (medium + 0.25f) % 1f
        val wa = sin(wp * PI.toFloat()) * 0.72f
        withTransform({ translate(58f + wp * 5f, 12f - wp * 8f) }) {
            val zp = Path().apply { moveTo(0f, 0f); lineTo(3.6f, 0f); lineTo(0f, 3.6f); lineTo(3.6f, 3.6f) }
            drawPath(zp, brass.copy(alpha = wa), style = Stroke(1.15f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

private fun DrawScope.drawKissatenLayer(
    level: Float,
    slow: Float,
    medium: Float,
    ink: Color,
    card: Color,
    brass: Color,
    stroke: Stroke,
    fine: Stroke,
    horizonY: Float,
) {
    val alpha = (0.45f + 0.55f * level).coerceAtMost(1f)
    // 1. Warm hanging kissaten pendant lamp on the left-center (x = 74), gently swaying.
    val lampX = 74f
    val sway = dSine(slow) * 1.4f
    drawLine(ink.copy(alpha = alpha * 0.65f), Offset(lampX, 0f), Offset(lampX + sway, 14f), 1.0f, StrokeCap.Round)
    val shade = Path().apply {
        moveTo(lampX + sway - 7.5f, 20f)
        quadraticTo(lampX + sway, 12.5f, lampX + sway + 7.5f, 20f)
        close()
    }
    drawPath(shade, card)
    drawPath(shade, ink.copy(alpha = alpha * 0.85f), style = stroke)
    val glowPulse = 0.75f + 0.25f * dSine01(medium)
    drawCircle(brass.copy(alpha = alpha * 0.90f * glowPulse), 2.0f, Offset(lampX + sway, 20.8f))
    // Soft warm lamp glow cone.
    val cone = Path().apply {
        moveTo(lampX + sway - 5.5f, 21f)
        lineTo(lampX + sway - 16f, 44f)
        lineTo(lampX + sway + 16f, 44f)
        lineTo(lampX + sway + 5.5f, 21f)
        close()
    }
    drawPath(cone, brass.copy(alpha = alpha * 0.09f * glowPulse))

    // 2. Minimalist kissaten turntable / vinyl vignette on the right-center (x = 166) resting on horizon.
    val vx = 166f
    val deck = Path().apply {
        moveTo(vx - 11f, horizonY)
        lineTo(vx - 11f, horizonY - 5f)
        lineTo(vx + 11f, horizonY - 5f)
        lineTo(vx + 11f, horizonY)
    }
    drawPath(deck, card)
    drawPath(deck, ink.copy(alpha = alpha * 0.82f), style = stroke)
    // Spinning vinyl ellipse & warm brass label dot.
    val spin = dSine(medium) * 0.8f
    drawOval(
        ink.copy(alpha = alpha * 0.78f),
        topLeft = Offset(vx - 8.5f, horizonY - 8.2f),
        size = Size(17f, 4.4f),
        style = fine,
    )
    drawCircle(brass.copy(alpha = alpha * 0.9f), 1.4f, Offset(vx + spin * 0.4f, horizonY - 6.0f))
    // Tiny tonearm resting gently on the vinyl.
    drawLine(ink.copy(alpha = alpha * 0.8f), Offset(vx + 9.2f, horizonY - 7.5f), Offset(vx + 3.2f, horizonY - 6.2f), 1.0f, StrokeCap.Round)

    // 3. Two delicate floating acoustic jazz arcs rising softly above the turntable.
    for (i in 0 until 2) {
        val p = (medium + i * 0.5f) % 1f
        val fade = sin(p * PI.toFloat())
        val nx = vx - 3f + i * 6f + dSine((slow + i * 0.4f) % 1f) * 3f
        val ny = horizonY - 12f - p * 14f
        val arc = Path().apply {
            moveTo(nx - 3f, ny + 1.5f)
            quadraticTo(nx, ny - 2.2f, nx + 3f, ny + 1.5f)
        }
        drawPath(arc, brass.copy(alpha = alpha * fade * 0.82f), style = Stroke(1.1f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawIntrospectionLayer(
    level: Float,
    slow: Float,
    medium: Float,
    ink: Color,
    brass: Color,
) {
    val alpha = (0.35f + 0.55f * level).coerceAtMost(0.92f)
    val cx = 120f
    val cy = 22f
    // Slow-breathing concentric harmonic rings in the upper stillness.
    for (i in 0 until 3) {
        val phase = (slow + i * 0.33f) % 1f
        val rad = 10f + phase * (28f + 10f * level)
        val fade = sin(phase * PI.toFloat())
        val col = if (i == 1) brass else ink
        drawArc(
            col.copy(alpha = alpha * fade * (0.48f - i * 0.08f)),
            startAngle = 195f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(cx - rad, cy - rad * 0.55f),
            size = Size(rad * 2f, rad * 1.1f),
            style = Stroke(1.05f, cap = StrokeCap.Round),
        )
    }
    // Three softly pulsing mist motes drifting slowly above the horizon.
    listOf(92f to 16f, 120f to 11f, 148f to 17f).forEachIndexed { i, (mx, my) ->
        val driftY = dSine((slow + i * 0.28f) % 1f) * 2.5f
        val glow = 0.35f + 0.65f * dSine01((medium + i * 0.31f) % 1f)
        drawCircle(brass.copy(alpha = alpha * glow * 0.78f), 1.35f, Offset(mx, my + driftY))
        drawCircle(brass.copy(alpha = alpha * glow * 0.18f), 3.4f, Offset(mx, my + driftY))
    }
}

