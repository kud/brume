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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import app.beansontoast.design.rememberReducedMotion
import kotlin.math.PI
import kotlin.math.sin

/*
 * « Les Alcôves Zen » — living Japanese haiga vignettes drawn in crisp Compose Canvas.
 *
 * Pure sine/ease ambient motion (zero springs, zero overshoot). Every vignette respects Android
 * reduced motion (`ANIMATOR_DURATION_SCALE = 0`, or explicit `still = true` for renders/tests)
 * by resting peacefully on its balanced still pose.
 */

@Composable
private fun ambientPhase(durationMs: Int, still: Boolean): Float {
    if (still || rememberReducedMotion()) return 0.32f
    val transition = rememberInfiniteTransition(label = "alcove")
    val p by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMs, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    return p
}

private fun sine01(phase: Float): Float = ((1f - kotlin.math.cos(phase * 2f * PI.toFloat())) / 2f)
private fun sineSigned(phase: Float): Float = sin(phase * 2f * PI.toFloat())

/**
 * Curled sleeping cat tucked above a quiet horizon line: slow belly breathing (4.2 s), gentle
 * continuous tail sway (4.6 s), two drifting brass sleep "z" wisps (3.8 s), rocking crescent moon
 * and twinkling star. Used on TitleCard, Home and Dormir.
 */
@Composable
fun SleepingCatAlcove(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    still: Boolean = false,
    showFloor: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val ink = scheme.onSurface
    val card = scheme.surfaceContainerLowest
    val brass = scheme.primary

    val breath = sine01(ambientPhase(4200, still))
    val tail = sineSigned(ambientPhase(4600, still))
    val z1 = ambientPhase(3800, still)
    val z2 = (z1 + 0.5f) % 1f
    val moon = sineSigned(ambientPhase(3600, still))
    val star = sine01(ambientPhase(3100, still))

    Canvas(modifier) {
        val vw = 110f
        val vh = 44f
        val scale = minOf(size.width / vw, size.height / vh)
        val dx = (size.width - vw * scale) / 2f
        val dy = (size.height - vh * scale) / 2f
        withTransform({ translate(dx, dy); scale(scale, scale, Offset.Zero) }) {
            val s = Stroke(width = if (compact) 1.5f else 1.35f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            if (showFloor) drawLine(ink.copy(alpha = 0.35f), Offset(4f, 37f), Offset(106f, 37f), 1.2f, StrokeCap.Round)

            // Breathing body anchored on the floor (y = 37).
            withTransform({
                scale(1f + 0.02f * breath, 1f + 0.13f * breath, Offset(52f, 37f))
                translate(0f, -1.6f * breath)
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
                drawPath(body, ink, style = s)
                // Closed serene eyes and tiny nose.
                val eyeL = Path().apply { moveTo(36.5f, 27.5f); quadraticTo(39f, 29.4f, 41.5f, 27.5f) }
                val eyeR = Path().apply { moveTo(46.5f, 27.5f); quadraticTo(49f, 29.4f, 51.5f, 27.5f) }
                val nose = Path().apply { moveTo(43.2f, 30.2f); lineTo(44.4f, 31.2f); lineTo(45.6f, 30.2f) }
                drawPath(eyeL, ink, style = Stroke(1.25f, cap = StrokeCap.Round))
                drawPath(eyeR, ink, style = Stroke(1.25f, cap = StrokeCap.Round))
                drawPath(nose, ink, style = Stroke(1.15f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }

            // Gently swaying tail.
            withTransform({ rotate(tail * 10f, Offset(71f, 36.5f)) }) {
                val tailPath = Path().apply {
                    moveTo(71f, 37f)
                    cubicTo(75.5f, 37f, 79.5f, 34.8f, 79.5f, 31.5f)
                    cubicTo(79.5f, 28.9f, 77.1f, 27.5f, 74.5f, 28f)
                }
                drawPath(tailPath, ink.copy(alpha = 0.86f), style = s)
            }

            // Two drifting brass sleep "z" wisps.
            fun drawWisp(p: Float, baseX: Float, baseY: Float, w: Float) {
                val alpha = when {
                    p < 0.25f -> p / 0.25f
                    p > 0.75f -> (1f - p) / 0.25f
                    else -> 1f
                } * 0.9f
                val tx = baseX + p * 6f
                val ty = baseY + 3f - p * 11f
                val sc = 0.78f + p * 0.30f
                withTransform({ translate(tx, ty); scale(sc, sc, Offset.Zero) }) {
                    val zp = Path().apply { moveTo(0f, 0f); lineTo(w, 0f); lineTo(0f, w); lineTo(w, w) }
                    drawPath(zp, brass.copy(alpha = alpha), style = Stroke(1.25f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
            drawWisp(z1, 58f, 13f, 4.4f)
            drawWisp(z2, 66f, 8.5f, 3.3f)

            // Rocking crescent moon & twinkling star.
            withTransform({
                rotate(moon * 7f, Offset(86.5f, 12.5f))
                scale(0.92f + 0.14f * ((moon + 1f) / 2f), 0.92f + 0.14f * ((moon + 1f) / 2f), Offset(86.5f, 12.5f))
            }) {
                val m = Path().apply {
                    moveTo(85f, 7.5f)
                    cubicTo(81f, 8.5f, 79.8f, 13.5f, 83.2f, 16f)
                    cubicTo(85.8f, 17.8f, 89.2f, 17f, 90.4f, 14.5f)
                    cubicTo(86.8f, 15.2f, 84f, 11.6f, 85f, 7.5f)
                    close()
                }
                drawPath(m, brass.copy(alpha = 0.58f + 0.42f * ((moon + 1f) / 2f)), style = Stroke(1.35f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            withTransform({ scale(0.7f + 0.55f * star, 0.7f + 0.55f * star, Offset(97f, 10.5f)) }) {
                val sa = 0.35f + 0.65f * star
                drawLine(brass.copy(alpha = sa), Offset(97f, 8.5f), Offset(97f, 12.5f), 1.15f, StrokeCap.Round)
                drawLine(brass.copy(alpha = sa), Offset(95f, 10.5f), Offset(99f, 10.5f), 1.15f, StrokeCap.Round)
            }
        }
    }
}

/** Warm ceramic teacup with three staggered rising brass steam ribbons. Used on Se poser. */
@Composable
fun SteamingTeacupAlcove(modifier: Modifier = Modifier, still: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val ink = scheme.onSurface
    val card = scheme.surfaceContainerLowest
    val surface = scheme.surfaceVariant
    val brass = scheme.primary

    val s1 = ambientPhase(3400, still)
    val s2 = (ambientPhase(4100, still) + 0.35f) % 1f
    val s3 = (ambientPhase(4700, still) + 0.68f) % 1f
    val shimmer = sine01(ambientPhase(3600, still))

    Canvas(modifier) {
        val vw = 84f; val vh = 44f
        val sc = minOf(size.width / vw, size.height / vh)
        val dx = (size.width - vw * sc) / 2f; val dy = (size.height - vh * sc) / 2f
        withTransform({ translate(dx, dy); scale(sc, sc, Offset.Zero) }) {
            val stroke = Stroke(1.35f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawLine(ink.copy(alpha = 0.35f), Offset(10f, 38f), Offset(74f, 38f), 1.2f, StrokeCap.Round)
            val cup = Path().apply {
                moveTo(26f, 20f); lineTo(58f, 20f)
                cubicTo(58f, 30f, 53f, 36f, 42f, 36f)
                cubicTo(31f, 36f, 26f, 30f, 26f, 20f)
                close()
            }
            drawPath(cup, card)
            drawPath(cup, ink, style = stroke)
            drawOval(surface, Offset(26f, 16.8f), Size(32f, 6.4f))
            drawOval(ink, Offset(26f, 16.8f), Size(32f, 6.4f), style = stroke)
            val rim = Path().apply { moveTo(34f, 20.4f); quadraticTo(42f, 21.6f, 50f, 20.4f) }
            drawPath(rim, brass.copy(alpha = 0.4f + 0.55f * shimmer), style = Stroke(1.1f, cap = StrokeCap.Round))
            val foot = Path().apply { moveTo(34f, 36.2f); quadraticTo(42f, 38.4f, 50f, 36.2f) }
            drawPath(foot, ink, style = stroke)

            fun drawSteam(p: Float, x: Float, h: Float) {
                val alpha = when {
                    p < 0.25f -> p / 0.25f
                    p > 0.72f -> (1f - p) / 0.28f
                    else -> 1f
                } * 0.92f
                val sway = sin(p * 2f * PI.toFloat()) * 1.8f
                val yShift = 5f - p * 14f
                withTransform({ translate(sway, yShift) }) {
                    val sp = Path().apply {
                        moveTo(x, 16f)
                        cubicTo(x - 2.4f, 16f - h * 0.35f, x + 2.4f, 16f - h * 0.7f, x, 16f - h)
                    }
                    drawPath(sp, brass.copy(alpha = alpha), style = Stroke(1.35f, cap = StrokeCap.Round))
                }
            }
            drawSteam(s1, 35f, 9f)
            drawSteam(s2, 42f, 10.5f)
            drawSteam(s3, 49f, 8.5f)
        }
    }
}

/** Lotus bud gently opening and closing its lateral petals around a breathing brass heart. Used on Respirer. */
@Composable
fun BloomingLotusAlcove(modifier: Modifier = Modifier, still: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val ink = scheme.onSurface
    val card = scheme.surfaceContainerLowest
    val surface = scheme.surfaceVariant
    val brass = scheme.primary

    val bloom = sine01(ambientPhase(4800, still))

    Canvas(modifier) {
        val vw = 64f; val vh = 42f
        val sc = minOf(size.width / vw, size.height / vh)
        val dx = (size.width - vw * sc) / 2f; val dy = (size.height - vh * sc) / 2f
        withTransform({ translate(dx, dy); scale(sc, sc, Offset.Zero) }) {
            val stroke = Stroke(1.3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val angle = -2f + 14f * bloom

            withTransform({ rotate(-angle, Offset(32f, 34f)) }) {
                val outerL = Path().apply {
                    moveTo(32f, 34f); cubicTo(19f, 34f, 13f, 29f, 12f, 23f)
                    cubicTo(19f, 23f, 26f, 27f, 32f, 34f); close()
                }
                val innerL = Path().apply {
                    moveTo(32f, 34f); cubicTo(23f, 31f, 19f, 23f, 21f, 16f)
                    cubicTo(27f, 18f, 31f, 25f, 32f, 34f); close()
                }
                drawPath(outerL, surface); drawPath(outerL, ink, style = stroke)
                drawPath(innerL, card); drawPath(innerL, ink, style = stroke)
            }
            withTransform({ rotate(angle, Offset(32f, 34f)) }) {
                val outerR = Path().apply {
                    moveTo(32f, 34f); cubicTo(45f, 34f, 51f, 29f, 52f, 23f)
                    cubicTo(45f, 23f, 38f, 27f, 32f, 34f); close()
                }
                val innerR = Path().apply {
                    moveTo(32f, 34f); cubicTo(41f, 31f, 45f, 23f, 43f, 16f)
                    cubicTo(37f, 18f, 33f, 25f, 32f, 34f); close()
                }
                drawPath(outerR, surface); drawPath(outerR, ink, style = stroke)
                drawPath(innerR, card); drawPath(innerR, ink, style = stroke)
            }
            val centre = Path().apply {
                moveTo(32f, 34f); cubicTo(27f, 28f, 27f, 18f, 32f, 12f)
                cubicTo(37f, 18f, 37f, 28f, 32f, 34f); close()
            }
            drawPath(centre, card); drawPath(centre, ink, style = stroke)
            drawCircle(brass.copy(alpha = 0.52f + 0.48f * bloom), radius = 1.9f + 0.9f * bloom, center = Offset(32f, 20f))
        }
    }
}

/** Stacked zen pebbles with three staggered expanding water ripples and gently floating top stone. Used on Méditer. */
@Composable
fun ZenPebblesAlcove(modifier: Modifier = Modifier, still: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val ink = scheme.onSurface
    val card = scheme.surfaceContainerLowest
    val surface = scheme.surfaceVariant
    val brass = scheme.primary

    val r1 = ambientPhase(4200, still)
    val r2 = (r1 + 0.333f) % 1f
    val r3 = (r1 + 0.666f) % 1f
    val lift = sine01(ambientPhase(5200, still))

    Canvas(modifier) {
        val vw = 88f; val vh = 42f
        val sc = minOf(size.width / vw, size.height / vh)
        val dx = (size.width - vw * sc) / 2f; val dy = (size.height - vh * sc) / 2f
        withTransform({ translate(dx, dy); scale(sc, sc, Offset.Zero) }) {
            val stroke = Stroke(1.35f, cap = StrokeCap.Round)
            fun drawRipple(p: Float, col: Color) {
                val alpha = when {
                    p < 0.20f -> p / 0.20f
                    else -> (1f - p) / 0.80f
                } * 0.72f
                val k = 0.56f + 0.70f * p
                val rx = 31f * k; val ry = 5.2f * k
                drawOval(col.copy(alpha = alpha), Offset(44f - rx, 34f - ry), Size(rx * 2f, ry * 2f), style = Stroke(1.1f))
            }
            drawRipple(r1, brass)
            drawRipple(r2, ink)
            drawRipple(r3, brass)

            // Base & middle pebbles.
            drawOval(card, Offset(29.5f, 24.3f), Size(29f, 10.4f))
            drawOval(ink, Offset(29.5f, 24.3f), Size(29f, 10.4f), style = stroke)
            drawOval(card, Offset(34f, 17f), Size(20f, 8f))
            drawOval(ink, Offset(34f, 17f), Size(20f, 8f), style = stroke)

            // Gently balanced top brass pebble.
            withTransform({ translate(0f, -1.7f * lift) }) {
                drawOval(surface, Offset(38.5f, 11f), Size(12f, 6f))
                drawOval(brass, Offset(38.5f, 11f), Size(12f, 6f), style = Stroke(1.45f))
            }
        }
    }
}

/** Anchored brass hanko seal paired with a gently swaying ginkgo leaf and drifting breeze. Used on Journal & À propos. */
@Composable
fun GinkgoHankoAlcove(modifier: Modifier = Modifier, still: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val ink = scheme.onSurface
    val card = scheme.surfaceContainerLowest
    val brass = scheme.primary
    val brassSoft = scheme.primaryContainer

    val sway = sineSigned(ambientPhase(4400, still))
    val breeze = ambientPhase(4800, still)

    Canvas(modifier) {
        val vw = 86f; val vh = 42f
        val sc = minOf(size.width / vw, size.height / vh)
        val dx = (size.width - vw * sc) / 2f; val dy = (size.height - vh * sc) / 2f
        withTransform({ translate(dx, dy); scale(sc, sc, Offset.Zero) }) {
            // Anchored hanko stamp.
            drawRoundRect(brassSoft, Offset(10f, 9f), Size(22f, 22f), CornerRadius(4f, 4f))
            drawRoundRect(brass, Offset(10f, 9f), Size(22f, 22f), CornerRadius(4f, 4f), style = Stroke(1.5f))
            listOf(15f, 20f, 25f).forEach { y ->
                drawLine(brass, Offset(16f, y), Offset(26f, y), 1.2f, StrokeCap.Round)
            }
            drawLine(brass, Offset(21f, 15f), Offset(21f, 25f), 1.2f, StrokeCap.Round)

            // Swaying ginkgo leaf.
            withTransform({ rotate(sway * 10f, Offset(52f, 34f)) }) {
                val stem = Path().apply { moveTo(52f, 34f); quadraticTo(54.5f, 28f, 59f, 22f) }
                val leaf = Path().apply {
                    moveTo(59f, 22f)
                    cubicTo(52f, 21f, 47f, 15f, 48f, 8f)
                    cubicTo(52f, 8f, 56f, 10f, 58f, 13f)
                    cubicTo(59f, 10f, 63f, 8f, 68f, 9f)
                    cubicTo(70f, 16f, 66f, 22f, 59f, 22f)
                    close()
                }
                drawPath(stem, ink, style = Stroke(1.3f, cap = StrokeCap.Round))
                drawPath(leaf, card)
                drawPath(leaf, ink, style = Stroke(1.3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawLine(ink.copy(alpha = 0.45f), Offset(59f, 21f), Offset(55f, 12f), 1.1f, StrokeCap.Round)
                drawLine(ink.copy(alpha = 0.45f), Offset(59f, 21f), Offset(62f, 12f), 1.1f, StrokeCap.Round)
            }

            // Drifting breeze stroke.
            val ba = when {
                breeze < 0.25f -> breeze / 0.25f
                breeze > 0.72f -> (1f - breeze) / 0.28f
                else -> 1f
            } * 0.8f
            withTransform({ translate(-6f + breeze * 14f, 2f - breeze * 5f) }) {
                val bp = Path().apply { moveTo(68f, 18f); quadraticTo(72.5f, 16.5f, 77f, 18f) }
                drawPath(bp, brass.copy(alpha = ba), style = Stroke(1.2f, cap = StrokeCap.Round))
            }
        }
    }
}

/**
 * Dynamic everyday decibel vignette for DecibelDial:
 * ≤ 50 dB: purring cat, 55–85 dB: umbrella under soft rain, 90–120 dB: swaying paper lantern, > 120 dB: humming rocket.
 */
@Composable
fun DecibelAlcove(db: Int, modifier: Modifier = Modifier, still: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val ink = scheme.onSurface
    val card = scheme.surfaceContainerLowest
    val brass = scheme.primary

    val breath = sine01(ambientPhase(3600, still))
    val purr = sine01(ambientPhase(2200, still))
    val rain = ambientPhase(1550, still)
    val lantern = sineSigned(ambientPhase(3800, still))
    val rocket = sineSigned(ambientPhase(320, still))

    Canvas(modifier) {
        val sc = minOf(size.width, size.height) / 44f
        val dx = (size.width - 44f * sc) / 2f; val dy = (size.height - 44f * sc) / 2f
        withTransform({ translate(dx, dy); scale(sc, sc, Offset.Zero) }) {
            val stroke = Stroke(1.35f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            when {
                db <= 50 -> {
                    withTransform({ scale(1f, 1f + 0.10f * breath, Offset(22f, 33f)) }) {
                        val cat = Path().apply {
                            moveTo(13f, 33f); cubicTo(10f, 33f, 8f, 30.5f, 8f, 27f)
                            cubicTo(8f, 24f, 10.5f, 21.5f, 14f, 21.5f)
                            lineTo(15.5f, 17.5f); lineTo(18.5f, 20.3f)
                            cubicTo(20f, 19.9f, 22f, 19.9f, 23.5f, 20.3f)
                            lineTo(26.5f, 17.5f); lineTo(28f, 21.5f)
                            cubicTo(32.5f, 21.9f, 36f, 24.5f, 37f, 28.5f)
                            cubicTo(37.8f, 31f, 36.2f, 33f, 33.5f, 33f); close()
                        }
                        drawPath(cat, card); drawPath(cat, ink, style = stroke)
                        val e1 = Path().apply { moveTo(14.5f, 25f); quadraticTo(16f, 26.2f, 17.5f, 25f) }
                        val e2 = Path().apply { moveTo(21f, 25f); quadraticTo(22.5f, 26.2f, 24f, 25f) }
                        drawPath(e1, ink, style = Stroke(1.15f, cap = StrokeCap.Round))
                        drawPath(e2, ink, style = Stroke(1.15f, cap = StrokeCap.Round))
                    }
                    val pa = 0.25f + 0.75f * purr
                    val pL = Path().apply { moveTo(7.5f, 14f); quadraticTo(10f, 11.4f, 12.5f, 14f) }
                    val pR = Path().apply { moveTo(31.5f, 13f); quadraticTo(34f, 10.4f, 36.5f, 13f) }
                    drawPath(pL, brass.copy(alpha = pa), style = Stroke(1.35f, cap = StrokeCap.Round))
                    drawPath(pR, brass.copy(alpha = pa), style = Stroke(1.35f, cap = StrokeCap.Round))
                }
                db <= 85 -> {
                    withTransform({ rotate(lantern * 3f, Offset(22f, 26f)) }) {
                        val canopy = Path().apply {
                            moveTo(9f, 24f)
                            cubicTo(9f, 15f, 35f, 15f, 35f, 24f)
                            quadraticTo(30.6f, 22f, 26.3f, 24f)
                            quadraticTo(22f, 22f, 17.7f, 24f)
                            quadraticTo(13.3f, 22f, 9f, 24f)
                            close()
                        }
                        drawPath(canopy, card); drawPath(canopy, ink, style = stroke)
                        val handle = Path().apply {
                            moveTo(22f, 24f); lineTo(22f, 35f)
                            cubicTo(22f, 38f, 16.4f, 38f, 16.4f, 35f)
                        }
                        drawPath(handle, ink, style = stroke)
                    }
                    listOf(13f to 0f, 21f to 0.35f, 29f to 0.68f, 35.5f to 0.18f).forEach { (x, off) ->
                        val p = (rain + off) % 1f
                        val a = (if (p < 0.2f) p / 0.2f else (1f - p) / 0.8f) * 0.92f
                        val y = 4f + p * 14f
                        val rx = x - p * 4.5f
                        drawLine(brass.copy(alpha = a), Offset(rx, y), Offset(rx - 2f, y + 4.5f), 1.35f, StrokeCap.Round)
                    }
                }
                db <= 120 -> {
                    drawLine(ink, Offset(22f, 5f), Offset(22f, 10f), 1.35f, StrokeCap.Round)
                    withTransform({ rotate(lantern * 9f, Offset(22f, 10f)) }) {
                        drawRoundRect(card, Offset(14f, 10f), Size(16f, 22f), CornerRadius(7f, 7f))
                        drawRoundRect(ink, Offset(14f, 10f), Size(16f, 22f), CornerRadius(7f, 7f), style = stroke)
                        drawLine(ink.copy(alpha = 0.45f), Offset(14.5f, 17f), Offset(29.5f, 17f), 1.2f)
                        drawLine(ink.copy(alpha = 0.45f), Offset(14.5f, 25f), Offset(29.5f, 25f), 1.2f)
                        drawCircle(brass.copy(alpha = 0.55f + 0.45f * purr), radius = 2.2f + 0.9f * purr, center = Offset(22f, 21f))
                        drawLine(ink, Offset(18f, 32f), Offset(26f, 32f), 1.35f, StrokeCap.Round)
                        drawLine(ink, Offset(22f, 32f), Offset(22f, 38f), 1.35f, StrokeCap.Round)
                    }
                }
                else -> {
                    withTransform({ translate(rocket * 1.1f, -rocket * 0.9f) }) {
                        val hull = Path().apply {
                            moveTo(29f, 10f)
                            cubicTo(33f, 10f, 34f, 11f, 34f, 15f)
                            cubicTo(34f, 22f, 28f, 28f, 21f, 30f)
                            lineTo(14f, 23f)
                            cubicTo(16f, 16f, 22f, 10f, 29f, 10f)
                            close()
                        }
                        drawPath(hull, card); drawPath(hull, ink, style = stroke)
                        drawCircle(brass, 2.3f, Offset(25f, 19f), style = stroke)
                        val fin1 = Path().apply { moveTo(14f, 23f); lineTo(9f, 25f); lineTo(12f, 29f) }
                        val fin2 = Path().apply { moveTo(21f, 30f); lineTo(19f, 35f); lineTo(15f, 32f) }
                        drawPath(fin1, ink, style = stroke); drawPath(fin2, ink, style = stroke)
                    }
                    val ea = 0.35f + 0.65f * purr
                    drawLine(brass.copy(alpha = ea), Offset(11f, 33f), Offset(6f, 38f), 1.45f, StrokeCap.Round)
                    drawLine(brass.copy(alpha = ea), Offset(15f, 35f), Offset(12f, 38f), 1.35f, StrokeCap.Round)
                }
            }
        }
    }
}
