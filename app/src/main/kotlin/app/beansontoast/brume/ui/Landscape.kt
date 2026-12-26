package app.beansontoast.brume.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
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
 * Drifts smoothly on incommensurate cycles when motion is enabled, and rests still under reduced motion.
 */

/** Which atmospheric strata a screen shows. */
enum class Land(val far: Boolean, val mist: Boolean, val near: Boolean) {
    HOME(far = true, mist = true, near = true),
    QUIET(far = true, mist = true, near = false),
    SKY(far = false, mist = false, near = false),
}

@Composable
internal fun duskTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

@Composable
fun Landscape(land: Land = Land.HOME, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val night = duskTheme()
    val reduced = rememberReducedMotion()

    val driftA: Float
    val driftB: Float
    if (reduced || !land.far) {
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

    val topTint = if (night) Color(0xFF141210) else Color(0xFFF3EEE4)
    val baseTint = scheme.background
    val footTint = if (night) Color(0xFF171411) else Color(0xFFE4DCCE)
    val ink = scheme.onSurface
    val brass = scheme.primary

    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val px = density

        // Soft vertical paper/charcoal wash: never a harsh gradient or bright halo.
        drawRect(
            brush = Brush.verticalGradient(
                0f to topTint,
                0.55f to baseTint,
                1f to if (land.near) footTint else baseTint,
            ),
        )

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

        val lineScale = if (night) 0.55f else 1f
        if (land.far) {
            contour(
                yFrac = if (land.near) 0.74f else 0.78f,
                ampFrac = 0.018f,
                phase = 0.4f,
                shiftX = driftA * 22f * px,
                color = ink.copy(alpha = 0.11f * lineScale),
                strokeDp = 1.15f,
                fillBelow = if (land.near) (if (night) Color(0xFF171512) else Color(0xFFEDE7DC)).copy(alpha = 0.5f) else null,
            )
        }
        if (land.mist) {
            contour(
                yFrac = if (land.near) 0.80f else 0.85f,
                ampFrac = 0.015f,
                phase = 2.1f,
                shiftX = -driftB * 20f * px,
                color = brass.copy(alpha = 0.16f * lineScale),
                strokeDp = 1.1f,
            )
        }
        if (land.near) {
            contour(
                yFrac = 0.86f,
                ampFrac = 0.014f,
                phase = 3.7f,
                shiftX = driftA * 16f * px,
                color = ink.copy(alpha = 0.09f * lineScale),
                strokeDp = 1.0f,
                fillBelow = (if (night) Color(0xFF151310) else Color(0xFFE7DFD0)).copy(alpha = 0.45f),
            )
            contour(
                yFrac = 0.92f,
                ampFrac = 0.011f,
                phase = 5.0f,
                shiftX = -driftB * 14f * px,
                color = brass.copy(alpha = 0.10f * lineScale),
                strokeDp = 0.95f,
            )
        }
    }
}
