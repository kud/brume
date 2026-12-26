package app.beansontoast.brume.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import app.beansontoast.design.Motion
import app.beansontoast.design.rememberReducedMotion
import kotlin.math.PI
import kotlin.math.sin

/*
 * « Vélin & Souffle » atmospheric horizon behind every screen.
 *
 * Replaces static blue-grey raster hills with a whisper-quiet, aperiodic topographic horizon in
 * pure Compose Canvas over Vélin (#F4F0E8) by day and Encre de veille (#12110F) at night.
 *  - Land.HOME: soft warm paper/velvet mist wash + 4 engraved horizon strata anchored low.
 *  - Land.QUIET: airy atmospheric wash + 2 delicate distant contour lines (for scenes & practices).
 *  - Land.SKY: pure subtle tonal wash with zero lines behind reading screens.
 * Strata alpha and horizon depth animate smoothly so one persistent world travels with the user
 * across screens rather than cutting and reloading.
 */

/** Which atmospheric strata a screen shows. */
enum class Land(val far: Boolean, val mist: Boolean, val near: Boolean) {
    HOME(far = true, mist = true, near = true),
    QUIET(far = true, mist = true, near = false),
    SKY(far = false, mist = false, near = false),
}

/** Subtle Japanese pigment atmosphere for each sanctuary. */
enum class LandMood { DEFAULT, SLEEP, SETTLE, BREATHE, MEDITATE, TONES }

@Composable
internal fun duskTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

@Composable
fun Landscape(land: Land = Land.HOME, modifier: Modifier = Modifier, mood: LandMood = LandMood.DEFAULT) {
    val scheme = MaterialTheme.colorScheme
    val pigments = brumePigments()
    val night = duskTheme()
    val reduced = rememberReducedMotion()

    val spec = Motion.travel<Float>(reduced, 520)
    val farAlpha by animateFloatAsState(if (land.far) 1f else 0f, spec, label = "farAlpha")
    val mistAlpha by animateFloatAsState(if (land.mist) 1f else 0f, spec, label = "mistAlpha")
    val nearAlpha by animateFloatAsState(if (land.near) 1f else 0f, spec, label = "nearAlpha")
    val horizonDrop by animateFloatAsState(
        targetValue = when (land) {
            Land.HOME -> 0f
            Land.QUIET -> 0.045f
            Land.SKY -> 0.10f
        },
        animationSpec = spec,
        label = "horizonDrop",
    )

    val driftA: Float
    val driftB: Float
    if (reduced || (farAlpha <= 0.01f && mistAlpha <= 0.01f)) {
        driftA = 0f
        driftB = 0f
    } else {
        val transition = rememberInfiniteTransition(label = "horizon")
        val a by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(14_000, easing = LinearEasing), RepeatMode.Restart),
            label = "driftA",
        )
        val b by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(19_000, easing = LinearEasing), RepeatMode.Restart),
            label = "driftB",
        )
        driftA = sin(a * 2f * PI.toFloat())
        driftB = sin(b * 2f * PI.toFloat())
    }

    val ink = scheme.onSurface
    val accent = scheme.primary

    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val px = density

        // 1. Flat matte paper/sumi ground — zero muddy gradients or radial blurs.
        drawRect(color = scheme.background)

        // 2. Crisp technical stationery dot grid for Midori style.
        if (pigments.dottedGrid) {
            val step = 18.dp.toPx()
            val dotColor = ink.copy(alpha = if (night) 0.11f else 0.10f)
            val r = 0.85.dp.toPx()
            var y = step
            while (y < h) {
                var x = step
                while (x < w) {
                    drawCircle(dotColor, r, Offset(x, y))
                    x += step
                }
                y += step
            }
        }

        fun contour(
            yFrac: Float,
            ampFrac: Float,
            phase: Float,
            shiftX: Float,
            color: Color,
            strokeDp: Float,
            fillBelow: Color? = null,
        ) {
            val baseY = h * yFrac
            val amp = h * ampFrac
            val p = Path()
            val step = 12f
            var x = -24f
            fun evalY(pxX: Float): Float {
                val u = (pxX + shiftX) / w
                return baseY +
                    amp * sin(u * 2f * PI.toFloat() * 1.15f + phase) +
                    amp * 0.42f * sin(u * 2f * PI.toFloat() * 2.1f - phase * 0.7f)
            }
            p.moveTo(x, evalY(x))
            while (x <= w + 24f) {
                x += step
                p.lineTo(x, evalY(x))
            }
            if (fillBelow != null) {
                val filled = Path().apply {
                    addPath(p)
                    lineTo(w + 24f, h)
                    lineTo(-24f, h)
                    close()
                }
                drawPath(filled, fillBelow)
            }
            drawPath(p, color, style = Stroke(strokeDp * px, cap = StrokeCap.Round))
        }

        val lineScale = if (night) 0.7f else 1f
        if (farAlpha > 0.01f) {
            contour(
                yFrac = 0.77f + horizonDrop,
                ampFrac = 0.019f,
                phase = 0.4f,
                shiftX = driftA * 20f * px,
                color = ink.copy(alpha = 0.14f * lineScale * farAlpha),
                strokeDp = 1.0f,
                fillBelow = pigments.hillFar.copy(alpha = pigments.hillFar.alpha * farAlpha),
            )
        }
        if (mistAlpha > 0.01f) {
            contour(
                yFrac = 0.84f + horizonDrop,
                ampFrac = 0.015f,
                phase = 2.1f,
                shiftX = -driftB * 18f * px,
                color = accent.copy(alpha = 0.28f * lineScale * mistAlpha),
                strokeDp = 1.0f,
            )
        }
        if (nearAlpha > 0.01f) {
            contour(
                yFrac = 0.88f + horizonDrop,
                ampFrac = 0.014f,
                phase = 3.7f,
                shiftX = driftA * 14f * px,
                color = ink.copy(alpha = 0.14f * lineScale * nearAlpha),
                strokeDp = 1.0f,
                fillBelow = pigments.hillNear.copy(alpha = pigments.hillNear.alpha * nearAlpha),
            )
        }
    }
}

