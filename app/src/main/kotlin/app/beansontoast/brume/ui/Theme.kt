package app.beansontoast.brume.ui

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.beansontoast.brume.R
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.core.sound.NoiseColour
import app.beansontoast.design.GammeColors
import app.beansontoast.design.GammeTheme
import app.beansontoast.design.gammeTypography
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/*
 * « Vélin, Souffle & Alcôves Zen » — Brume's visual language.
 *
 * Day (Vélin): warm archival paper (#F4F0E8), lifted paper cards (#FBF9F5), recessed linen
 * (#EBE5D9), deep charcoal-sepia ink (#1D1B18), brushed brass accent (#8C5A2B), crisp hairlines.
 *
 * Night (Encre de veille): warm bedside charcoal (#12110F) with zero blue cast, low-luminance
 * cards (#1B1916), soft parchment ink (#EDE8DF), muted candle-brass (#C99A6B). Built for 3 a.m.
 * eyes. Colour is never the sole carrier of meaning: every state pairs form, hairline and words.
 */

private val veille = darkColorScheme(
    primary = Color(0xFFC99A6B), onPrimary = Color(0xFF1A140D),
    primaryContainer = Color(0xFF2D241A), onPrimaryContainer = Color(0xFFF2DFC8),
    secondary = Color(0xFFB5A894), onSecondary = Color(0xFF1D1A16),
    secondaryContainer = Color(0xFF28241E), onSecondaryContainer = Color(0xFFE6DEC9),
    tertiary = Color(0xFFD6A88A), onTertiary = Color(0xFF22160F),
    tertiaryContainer = Color(0xFF33251D), onTertiaryContainer = Color(0xFFF6E2D5),
    background = Color(0xFF12110F), onBackground = Color(0xFFEDE8DF),
    surface = Color(0xFF12110F), onSurface = Color(0xFFEDE8DF),
    surfaceVariant = Color(0xFF24211D), onSurfaceVariant = Color(0xFF9C9486),
    surfaceContainerLowest = Color(0xFF1B1916), surfaceContainerLow = Color(0xFF181613),
    surfaceContainer = Color(0xFF201D19), surfaceContainerHigh = Color(0xFF26231F),
    surfaceContainerHighest = Color(0xFF2E2A24),
    inverseSurface = Color(0xFFEDE8DF), inverseOnSurface = Color(0xFF12110F), inversePrimary = Color(0xFF8C5A2B),
    outline = Color(0xFF4C453C), outlineVariant = Color(0xFF2F2B25),
    error = Color(0xFFE09F8E), onError = Color(0xFF2A140F),
)

private val velin = lightColorScheme(
    primary = Color(0xFF8C5A2B), onPrimary = Color(0xFFFBF9F5),
    primaryContainer = Color(0xFFEFE4D4), onPrimaryContainer = Color(0xFF3A240E),
    secondary = Color(0xFF6B6254), onSecondary = Color(0xFFFBF9F5),
    secondaryContainer = Color(0xFFE8E1D4), onSecondaryContainer = Color(0xFF2A2620),
    tertiary = Color(0xFF7D5844), onTertiary = Color(0xFFFBF9F5),
    tertiaryContainer = Color(0xFFF2E2D7), onTertiaryContainer = Color(0xFF341F15),
    background = Color(0xFFF4F0E8), onBackground = Color(0xFF1D1B18),
    surface = Color(0xFFF4F0E8), onSurface = Color(0xFF1D1B18),
    surfaceVariant = Color(0xFFEBE5D9), onSurfaceVariant = Color(0xFF686258),
    surfaceContainerLowest = Color(0xFFFBF9F5), surfaceContainerLow = Color(0xFFF7F4EC),
    surfaceContainer = Color(0xFFEFEAE0), surfaceContainerHigh = Color(0xFFEBE5D9),
    surfaceContainerHighest = Color(0xFFE2DBD0),
    inverseSurface = Color(0xFF24211D), inverseOnSurface = Color(0xFFF4F0E8), inversePrimary = Color(0xFFC99A6B),
    outline = Color(0xFFC2B8A8), outlineVariant = Color(0xFFDED7C9),
    error = Color(0xFFA34736), onError = Color(0xFFFBF9F5),
)

val BrumeColors = GammeColors(light = velin, dark = veille)

@OptIn(ExperimentalTextApi::class)
private fun instrument(weight: Int) = Font(
    R.font.instrument_sans, FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

@OptIn(ExperimentalTextApi::class)
private fun lora(weight: Int) = Font(
    R.font.lora, FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

/** Instrument Sans at the four weights Brume uses, from the bundled OFL variable file. */
val InstrumentSans = FontFamily(instrument(400), instrument(500), instrument(600), instrument(700))

/** Lora editorial serif for wordmark, screen headings and quiet moments, from the bundled OFL variable file. */
val LoraSerif = FontFamily(lora(400), lora(500), lora(600))

private fun brumeTypography(): Typography {
    val base = gammeTypography()
    fun TextStyle.serif(weight: FontWeight = FontWeight.Normal, tracking: Float = -0.2f) =
        copy(fontFamily = LoraSerif, fontWeight = weight, letterSpacing = tracking.sp)
    fun TextStyle.sans(weight: FontWeight? = null, tracking: Float? = null) =
        copy(fontFamily = InstrumentSans, fontWeight = weight ?: fontWeight, letterSpacing = tracking?.sp ?: letterSpacing)
    return base.copy(
        displayLarge = base.displayLarge.serif(FontWeight.Normal, -0.6f),
        displayMedium = base.displayMedium.serif(FontWeight.Normal, -0.5f),
        displaySmall = base.displaySmall.serif(FontWeight.Normal, -0.3f),
        headlineLarge = base.headlineLarge.serif(FontWeight.Normal, -0.25f),
        headlineMedium = base.headlineMedium.serif(FontWeight.Normal, -0.15f),
        headlineSmall = base.headlineSmall.serif(FontWeight.Medium, -0.1f),
        titleLarge = base.titleLarge.serif(FontWeight.Medium, 0f),
        titleMedium = base.titleMedium.sans(FontWeight.SemiBold),
        titleSmall = base.titleSmall.sans(FontWeight.SemiBold),
        bodyLarge = base.bodyLarge.sans(),
        bodyMedium = base.bodyMedium.sans(),
        bodySmall = base.bodySmall.sans(),
        labelLarge = base.labelLarge.sans(FontWeight.Medium),
        labelMedium = base.labelMedium.sans(FontWeight.Medium),
        labelSmall = base.labelSmall.sans(FontWeight.Medium),
    )
}

/** Night forces the warm charcoal Veille scheme and dim tier; otherwise the system decides. Never true black. */
@Composable
fun BrumeTheme(dark: Boolean, night: Boolean, content: @Composable () -> Unit) {
    GammeTheme(colors = BrumeColors, darkTheme = dark || night, trueBlack = false, dim = night, typography = brumeTypography(), content = content)
}

/** A tiny deterministic sequence for the textures, so a sound always looks the same. */
private class Seq(seed: Int) {
    private var s = seed * 2654435761L + 1013904223L
    fun next(): Float { s = (s * 6364136223846793005L + 1442695040888963407L); return ((s ushr 33) % 10_000L).toFloat() / 10_000f }
}

private fun DrawScope.wave(y: Float, amplitude: Float, wavelength: Float, phase: Float, from: Float, to: Float, color: Color, width: Float) {
    val path = Path()
    var x = from
    path.moveTo(x, y + amplitude * sin(2 * PI.toFloat() * x / wavelength + phase))
    while (x < to) {
        x += 4f
        path.lineTo(x, y + amplitude * sin(2 * PI.toFloat() * x / wavelength + phase))
    }
    drawPath(path, color, style = Stroke(width = width, cap = StrokeCap.Round))
}

/**
 * The mist: long engraved topographic lines drifting gently. Drawn, not an image. [strength] lifts
 * the lines a little while sound plays; the words say so too, the lines only echo it.
 */
@Composable
fun Mist(modifier: Modifier, strength: Float = 0.5f, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        for (i in 0 until 5) {
            val t = i / 4f
            val alpha = (0.12f + 0.24f * strength) * (1f - abs(t - 0.5f))
            wave(h * (0.15f + 0.7f * t), h * 0.06f, w * (0.55f + 0.12f * i), i * 1.7f, w * (0.04f * (i % 3)), w * (1f - 0.05f * ((i + 1) % 3)),
                color.copy(alpha = alpha), 1.4f * density)
        }
    }
}

/**
 * Each sound's own quiet engraved texture — distinct in geometry alone (100% colourblind-safe):
 * - Brown: 2 deep, heavy slow swells
 * - Pink: 4 balanced harmonic ripples
 * - Grey: 3 straight, symmetrically tapered horizontal bars
 * - White: fine stippled dot grain
 * - Rain / Terrace / Storm: oblique 18° rain hatches (+ stepped drops / soft lightning ridge)
 * - Sea / Stream: arched wave crests / gentle S-meanders
 * - Wind: curled calligraphic wind ribbons
 * - Fire: quiet rising vertical sparks
 * - Birds / Night / Cafe / Train: distinct minimal motifs (arcs, crescents/dots, steam curls, twin rails)
 */
fun DrawScope.texture(noise: NoiseColour?, ambience: Ambience?, color: Color) {
    val w = size.width; val h = size.height; val px = density
    when {
        noise == NoiseColour.WHITE -> {
            val r = Seq(1)
            repeat(58) {
                val x = r.next() * w; val y = r.next() * h
                drawCircle(color, (0.9f + 0.6f * r.next()) * px, Offset(x, y))
            }
        }
        noise == NoiseColour.PINK -> for (i in 0 until 4) {
            wave(h * (0.18f + 0.21f * i), h * 0.065f, w * 0.30f, i * 1.15f, 0f, w, color.copy(alpha = color.alpha * (1f - 0.14f * i)), 1.35f * px)
        }
        noise == NoiseColour.BROWN -> for (i in 0 until 2) {
            wave(h * (0.34f + 0.34f * i), h * 0.15f, w * 0.95f, i * 2.1f, 0f, w, color, 2.3f * px)
        }
        noise == NoiseColour.GREY -> {
            // Straight tapered horizontal bars — unmistakable next to waved Brown/Pink.
            listOf(0.24f to 0.08f, 0.50f to 0.18f, 0.76f to 0.28f).forEachIndexed { i, (yf, inset) ->
                drawLine(color.copy(alpha = color.alpha * (1f - 0.18f * i)), Offset(w * inset, h * yf), Offset(w * (1f - inset), h * yf), 1.6f * px, StrokeCap.Round)
            }
        }
        ambience == Ambience.RAIN || ambience == Ambience.RAIN_TERRACE -> {
            val r = Seq(if (ambience == Ambience.RAIN) 7 else 13)
            repeat(28) {
                val x = r.next() * w; val y = r.next() * h * 0.82f; val l = (6f + 6f * r.next()) * px
                drawLine(color, Offset(x, y), Offset(x - l * 0.28f, y + l), 1.3f * px, StrokeCap.Round)
            }
            if (ambience == Ambience.RAIN_TERRACE) {
                drawLine(color.copy(alpha = color.alpha * 0.65f), Offset(0f, h * 0.86f), Offset(w, h * 0.86f), 1.4f * px)
            }
        }
        ambience == Ambience.STORM -> {
            val r = Seq(19)
            repeat(20) {
                val x = r.next() * w; val y = r.next() * h * 0.82f; val l = (7f + 7f * r.next()) * px
                drawLine(color, Offset(x, y), Offset(x - l * 0.34f, y + l), 1.45f * px, StrokeCap.Round)
            }
            wave(h * 0.28f, h * 0.11f, w * 0.6f, 0.4f, 0f, w, color.copy(alpha = color.alpha * 0.85f), 2.0f * px)
        }
        ambience == Ambience.SEA -> for (i in 0 until 3) {
            val y = h * (0.28f + 0.26f * i)
            val path = Path().apply {
                moveTo(0f, y)
                var x = 0f
                val swell = w / 2.2f
                while (x < w) { quadraticTo(x + swell * 0.5f, y - h * 0.22f, x + swell, y); x += swell }
            }
            drawPath(path, color.copy(alpha = color.alpha * (1f - 0.18f * i)), style = Stroke(1.45f * px, cap = StrokeCap.Round))
        }
        ambience == Ambience.STREAM -> for (i in 0 until 4) {
            val y = h * (0.18f + 0.20f * i)
            wave(y, h * 0.045f, w * 0.42f, i * 0.7f, w * (0.06f * (i % 2)), w, color, 1.25f * px)
        }
        ambience == Ambience.WIND -> {
            // Calligraphic curling wind ribbons — distinct from horizontal noise lines.
            listOf(0.28f to 0.72f, 0.56f to 0.84f, 0.78f to 0.58f).forEachIndexed { i, (yf, len) ->
                val y = h * yf
                val x0 = w * (0.06f + 0.08f * i)
                val x1 = w * len
                val r = (4.5f - i * 0.7f) * px
                val path = Path().apply {
                    moveTo(x0, y)
                    lineTo(x1, y)
                    if (i % 2 == 0) {
                        cubicTo(x1 + r, y, x1 + r, y - r * 1.8f, x1 - r * 0.5f, y - r * 1.6f)
                    } else {
                        cubicTo(x1 + r, y, x1 + r, y + r * 1.8f, x1 - r * 0.5f, y + r * 1.6f)
                    }
                }
                drawPath(path, color.copy(alpha = color.alpha * (1f - 0.16f * i)), style = Stroke(1.35f * px, cap = StrokeCap.Round))
            }
        }
        ambience == Ambience.FIRE -> {
            val r = Seq(23)
            repeat(18) {
                val x = w * (0.12f + 0.76f * r.next())
                val y0 = h * (0.45f + 0.48f * r.next())
                val len = (5f + 9f * r.next()) * px
                val p = Path().apply {
                    moveTo(x, y0)
                    quadraticTo(x + (r.next() - 0.5f) * 6f * px, y0 - len * 0.5f, x, y0 - len)
                }
                drawPath(p, color, style = Stroke(1.4f * px, cap = StrokeCap.Round))
            }
        }
        ambience == Ambience.BIRDS -> {
            val r = Seq(31)
            repeat(7) {
                val cx = w * (0.14f + 0.72f * r.next())
                val cy = h * (0.22f + 0.55f * r.next())
                val span = (5f + 4f * r.next()) * px
                val p = Path().apply {
                    moveTo(cx - span, cy)
                    quadraticTo(cx - span * 0.4f, cy - span * 0.6f, cx, cy)
                    quadraticTo(cx + span * 0.4f, cy - span * 0.6f, cx + span, cy)
                }
                drawPath(p, color, style = Stroke(1.25f * px, cap = StrokeCap.Round))
            }
        }
        ambience == Ambience.NIGHT -> {
            val r = Seq(41)
            repeat(14) {
                val x = w * (0.1f + 0.8f * r.next())
                val y = h * (0.14f + 0.72f * r.next())
                drawCircle(color, (1.1f + 0.8f * r.next()) * px, Offset(x, y))
            }
            val cx = w * 0.76f; val cy = h * 0.34f; val rad = 7f * px
            drawArc(color, 110f, 220f, false, Offset(cx - rad, cy - rad), androidx.compose.ui.geometry.Size(rad * 2, rad * 2), style = Stroke(1.35f * px, cap = StrokeCap.Round))
        }
        ambience == Ambience.CAFE -> {
            // Soft rising steam ribbons.
            listOf(0.28f, 0.50f, 0.72f).forEach { xf ->
                val x = w * xf
                val p = Path().apply {
                    moveTo(x, h * 0.82f)
                    cubicTo(x - 6f * px, h * 0.62f, x + 6f * px, h * 0.40f, x, h * 0.18f)
                }
                drawPath(p, color, style = Stroke(1.3f * px, cap = StrokeCap.Round))
            }
        }
        ambience == Ambience.TRAIN -> {
            // Parallel rails with steady ties.
            val y1 = h * 0.38f; val y2 = h * 0.62f
            drawLine(color, Offset(0f, y1), Offset(w, y1), 1.4f * px)
            drawLine(color, Offset(0f, y2), Offset(w, y2), 1.4f * px)
            var x = 8f * px
            while (x < w) {
                drawLine(color.copy(alpha = color.alpha * 0.75f), Offset(x, y1 - 3f * px), Offset(x, y2 + 3f * px), 1.2f * px, StrokeCap.Round)
                x += 14f * px
            }
        }
    }
}
