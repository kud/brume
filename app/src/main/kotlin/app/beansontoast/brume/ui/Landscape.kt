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

/** Subtle Japanese pigment atmosphere for each sanctuary. */
enum class LandMood { DEFAULT, SLEEP, SETTLE, BREATHE, MEDITATE, TONES }

@Composable
internal fun duskTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

@Composable
fun Landscape(land: Land = Land.HOME, modifier: Modifier = Modifier, mood: LandMood = LandMood.DEFAULT) {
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

    val baseTint = scheme.background
    val topTint = when (mood) {
        LandMood.SLEEP -> if (night) Color(0xFF15121B) else Color(0xFFEBE6EE)
        LandMood.SETTLE -> if (night) Color(0xFF121814) else Color(0xFFEDF2E8)
        LandMood.BREATHE -> if (night) Color(0xFF181310) else Color(0xFFF6ECE1)
        LandMood.MEDITATE -> if (night) Color(0xFF121714) else Color(0xFFECF1EA)
        LandMood.TONES -> if (night) Color(0xFF12151A) else Color(0xFFECEFF3)
        LandMood.DEFAULT -> if (night) Color(0xFF151310) else Color(0xFFF6F1E6)
    }
    val footTint = when (mood) {
        LandMood.SLEEP -> if (night) Color(0xFF1B1722) else Color(0xFFE1DBE5)
        LandMood.SETTLE -> if (night) Color(0xFF162019) else Color(0xFFDFE8D8)
        LandMood.BREATHE -> if (night) Color(0xFF211812) else Color(0xFFEEDBCA)
        LandMood.MEDITATE -> if (night) Color(0xFF17201A) else Color(0xFFDFE7DC)
        LandMood.TONES -> if (night) Color(0xFF171B22) else Color(0xFFDFE5EC)
        LandMood.DEFAULT -> if (night) Color(0xFF191612) else Color(0xFFE6DDD0)
    }
    val auraColor = when (mood) {
        LandMood.SLEEP -> if (night) Color(0xFF3A2D4A) else Color(0xFFCBBFD6)
        LandMood.SETTLE -> if (night) Color(0xFF26382B) else Color(0xFFC8DAC0)
        LandMood.BREATHE -> if (night) Color(0xFF472F1E) else Color(0xFFEBC8A6)
        LandMood.MEDITATE -> if (night) Color(0xFF26362B) else Color(0xFFC6D8C3)
        LandMood.TONES -> if (night) Color(0xFF253040) else Color(0xFFC5D2E0)
        LandMood.DEFAULT -> if (night) Color(0xFF3E2E1D) else Color(0xFFE6CEAE)
    }
    val hillFar = when (mood) {
        LandMood.SLEEP -> if (night) Color(0xFF1D1A26) else Color(0xFFDFD8E3)
        LandMood.SETTLE, LandMood.MEDITATE -> if (night) Color(0xFF18221C) else Color(0xFFDCE6D6)
        LandMood.BREATHE -> if (night) Color(0xFF221A14) else Color(0xFFECDAC8)
        LandMood.TONES -> if (night) Color(0xFF181D25) else Color(0xFFDCE3EB)
        LandMood.DEFAULT -> if (night) Color(0xFF1B1814) else Color(0xFFE2E5DB)
    }
    val hillNear = when (mood) {
        LandMood.SLEEP -> if (night) Color(0xFF16131C) else Color(0xFFD5CEDB)
        LandMood.SETTLE, LandMood.MEDITATE -> if (night) Color(0xFF141C17) else Color(0xFFD2DEC9)
        LandMood.BREATHE -> if (night) Color(0xFF1A140F) else Color(0xFFE4CFBA)
        LandMood.TONES -> if (night) Color(0xFF141820) else Color(0xFFD2DBE4)
        LandMood.DEFAULT -> if (night) Color(0xFF161310) else Color(0xFFE5DAC9)
    }
    val ink = scheme.onSurface
    val brass = scheme.primary

    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val px = density

        // 1. Painterly vertical atmosphere wash.
        drawRect(
            brush = Brush.verticalGradient(
                0f to topTint,
                0.52f to baseTint,
                1f to footTint,
            ),
        )

        // 2. Soft sunlit / candlelit ambient halo in the upper canopy.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(auraColor.copy(alpha = if (night) 0.28f else 0.36f), auraColor.copy(alpha = 0f)),
                center = Offset(w * 0.82f, h * 0.14f),
                radius = w * 0.92f,
            ),
            radius = w * 0.92f,
            center = Offset(w * 0.82f, h * 0.14f),
        )

        // 3. Whisper-fine deterministic washi paper grain (or hushed starlight motes at night).
        var seed = 42197L
        fun nextRand(): Float {
            seed = seed * 6364136223846793005L + 1442695040888963407L
            return ((seed ushr 33) % 10_000L).toFloat() / 10_000f
        }
        val grainColor = if (night) brass.copy(alpha = 0.045f) else ink.copy(alpha = 0.032f)
        repeat(72) {
            val gx = nextRand() * w
            val gy = nextRand() * h
            val gr = (0.55f + 0.75f * nextRand()) * px
            drawCircle(grainColor, gr, Offset(gx, gy))
        }
        if (night || mood == LandMood.SLEEP) {
            val starColor = brass.copy(alpha = if (night) 0.34f else 0.22f)
            repeat(10) {
                val sx = (0.08f + 0.84f * nextRand()) * w
                val sy = (0.06f + 0.26f * nextRand()) * h
                val sr = (0.7f + 0.7f * nextRand()) * px
                drawCircle(starColor, sr, Offset(sx, sy))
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

        val lineScale = if (night) 0.65f else 1f
        if (land.far) {
            contour(
                yFrac = if (land.near) 0.73f else 0.78f,
                ampFrac = 0.022f,
                phase = 0.4f,
                shiftX = driftA * 22f * px,
                color = ink.copy(alpha = 0.10f * lineScale),
                strokeDp = 1.1f,
                fillBelow = hillFar.copy(alpha = if (land.near) 0.72f else 0.48f),
            )
        }
        if (land.mist) {
            contour(
                yFrac = if (land.near) 0.80f else 0.85f,
                ampFrac = 0.017f,
                phase = 2.1f,
                shiftX = -driftB * 20f * px,
                color = brass.copy(alpha = 0.24f * lineScale),
                strokeDp = 1.2f,
            )
        }
        if (land.near) {
            contour(
                yFrac = 0.85f,
                ampFrac = 0.016f,
                phase = 3.7f,
                shiftX = driftA * 16f * px,
                color = ink.copy(alpha = 0.09f * lineScale),
                strokeDp = 1.0f,
                fillBelow = hillNear.copy(alpha = 0.78f),
            )
            contour(
                yFrac = 0.92f,
                ampFrac = 0.012f,
                phase = 5.0f,
                shiftX = -driftB * 14f * px,
                color = brass.copy(alpha = 0.16f * lineScale),
                strokeDp = 1.0f,
            )
        }
    }
}

