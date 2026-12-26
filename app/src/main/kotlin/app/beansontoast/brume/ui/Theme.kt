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
 * « Vélin, Souffle & Pigments Nihonga » — Brume's visual language.
 *
 * Day (Vélin): sunlit archival washi (#F2ECE0), luminous ceramic cards (#FFFDF9), deep sumi ink
 * (#171512), brushed bronze (#854E1E), paired with soft natural Japanese pigments (midnight indigo
 * for Sleep, matcha sage for Settle & Meditate, warm terracotta-clay for Breathe, mist slate for Tones).
 *
 * Night (Encre de veille): deep warm bedside sumi (#0F0E0C) with zero harsh blue cast, quiet velvet
 * cards (#1C1916), warm ivory ink (#F5F0E6), glowing candle brass (#E5B883), and hushed nocturnal
 * pigment washes. Colour is never the sole carrier of meaning: every state pairs form, weight & words.
 */

private val veille = darkColorScheme(
    primary = Color(0xFFE5B883), onPrimary = Color(0xFF19120A),
    primaryContainer = Color(0xFF3A2B1C), onPrimaryContainer = Color(0xFFF9E6CE),
    secondary = Color(0xFFB5C4B6), onSecondary = Color(0xFF131B15),
    secondaryContainer = Color(0xFF212B23), onSecondaryContainer = Color(0xFFE7F0E8),
    tertiary = Color(0xFFE2B093), onTertiary = Color(0xFF24150D),
    tertiaryContainer = Color(0xFF39271D), onTertiaryContainer = Color(0xFFFAE6DA),
    background = Color(0xFF0F0E0C), onBackground = Color(0xFFF5F0E6),
    surface = Color(0xFF0F0E0C), onSurface = Color(0xFFF5F0E6),
    surfaceVariant = Color(0xFF25211C), onSurfaceVariant = Color(0xFFC5BAAA),
    surfaceContainerLowest = Color(0xFF1E1B17), surfaceContainerLow = Color(0xFF181613),
    surfaceContainer = Color(0xFF26221D), surfaceContainerHigh = Color(0xFF302B24),
    surfaceContainerHighest = Color(0xFF3B352D),
    inverseSurface = Color(0xFFF5F0E6), inverseOnSurface = Color(0xFF12100E), inversePrimary = Color(0xFF854E1E),
    outline = Color(0xFF5D5347), outlineVariant = Color(0xFF352F28),
    error = Color(0xFFEBAA98), onError = Color(0xFF2A120C),
)

private val velin = lightColorScheme(
    primary = Color(0xFF854E1E), onPrimary = Color(0xFFFFFDF9),
    primaryContainer = Color(0xFFF3E2CC), onPrimaryContainer = Color(0xFF331D08),
    secondary = Color(0xFF4B6350), onSecondary = Color(0xFFFFFDF9),
    secondaryContainer = Color(0xFFE0EAD9), onSecondaryContainer = Color(0xFF18261B),
    tertiary = Color(0xFF915538), onTertiary = Color(0xFFFFFDF9),
    tertiaryContainer = Color(0xFFF4E1D3), onTertiaryContainer = Color(0xFF331B0E),
    background = Color(0xFFF1EBE0), onBackground = Color(0xFF171512),
    surface = Color(0xFFF1EBE0), onSurface = Color(0xFF171512),
    surfaceVariant = Color(0xFFE7DFD1), onSurfaceVariant = Color(0xFF524A40),
    surfaceContainerLowest = Color(0xFFFFFDF9), surfaceContainerLow = Color(0xFFF8F4EC),
    surfaceContainer = Color(0xFFEAE2D4), surfaceContainerHigh = Color(0xFFE0D7C6),
    surfaceContainerHighest = Color(0xFFD5C9B6),
    inverseSurface = Color(0xFF211E1B), inverseOnSurface = Color(0xFFF7F2E8), inversePrimary = Color(0xFFE5B883),
    outline = Color(0xFFBBAE9C), outlineVariant = Color(0xFFDDD3C3),
    error = Color(0xFF9C3D2C), onError = Color(0xFFFFFDF9),
)

val BrumeColors = GammeColors(light = velin, dark = veille)

/**
 * Natural Japanese pigment tokens per sanctuary & medallion. Paired with distinct geometry and
 * typography so colour enriches atmosphere without ever carrying meaning alone.
 */
data class BrumePigments(
    val sleepTop: Color,
    val sleepBottom: Color,
    val sleepInk: Color,
    val sleepSub: Color,
    val sleepAccent: Color,
    val sleepBorder: Color,
    val settleTop: Color,
    val settleBottom: Color,
    val settleInk: Color,
    val settleSub: Color,
    val settleAccent: Color,
    val settleBorder: Color,
    val breathCard: Color,
    val breathChip: Color,
    val breathAccent: Color,
    val meditateCard: Color,
    val meditateChip: Color,
    val meditateAccent: Color,
    val tonesCard: Color,
    val tonesChip: Color,
    val tonesAccent: Color,
    val earChip: Color,
    val journalChip: Color,
    val learnChip: Color,
    val cardBorder: Color,
)

private val DayPigments = BrumePigments(
    sleepTop = Color(0xFF26232D),
    sleepBottom = Color(0xFF1A1822),
    sleepInk = Color(0xFFF7F2E8),
    sleepSub = Color(0xFFCBBFB0),
    sleepAccent = Color(0xFFE8BC87),
    sleepBorder = Color(0xFF3E3847),
    settleTop = Color(0xFFE4ECDE),
    settleBottom = Color(0xFFD5E1CD),
    settleInk = Color(0xFF1A251C),
    settleSub = Color(0xFF47574A),
    settleAccent = Color(0xFF536F56),
    settleBorder = Color(0xFFC2D0BA),
    breathCard = Color(0xFFF7EAE0),
    breathChip = Color(0xFFEDD6C4),
    breathAccent = Color(0xFFA05327),
    meditateCard = Color(0xFFE8EFE4),
    meditateChip = Color(0xFFD5E2CE),
    meditateAccent = Color(0xFF4B6850),
    tonesCard = Color(0xFFE6EBF0),
    tonesChip = Color(0xFFD3DCE5),
    tonesAccent = Color(0xFF485D75),
    earChip = Color(0xFFF2E2D8),
    journalChip = Color(0xFFF3E9D3),
    learnChip = Color(0xFFE3EBE0),
    cardBorder = Color(0xFFDFD5C5),
)

private val NightPigments = BrumePigments(
    sleepTop = Color(0xFF24202C),
    sleepBottom = Color(0xFF191620),
    sleepInk = Color(0xFFF6F1E7),
    sleepSub = Color(0xFFC6BCAF),
    sleepAccent = Color(0xFFE8BC87),
    sleepBorder = Color(0xFF3C3648),
    settleTop = Color(0xFF1E2721),
    settleBottom = Color(0xFF161E19),
    settleInk = Color(0xFFEEF3EC),
    settleSub = Color(0xFFB2C2B5),
    settleAccent = Color(0xFF9CC0A2),
    settleBorder = Color(0xFF2F3E34),
    breathCard = Color(0xFF261E18),
    breathChip = Color(0xFF382A20),
    breathAccent = Color(0xFFE5A979),
    meditateCard = Color(0xFF1A231D),
    meditateChip = Color(0xFF29372D),
    meditateAccent = Color(0xFF9CC0A2),
    tonesCard = Color(0xFF1B2027),
    tonesChip = Color(0xFF29313D),
    tonesAccent = Color(0xFF9EB4CC),
    earChip = Color(0xFF332620),
    journalChip = Color(0xFF332B1E),
    learnChip = Color(0xFF232E25),
    cardBorder = Color(0xFF332D26),
)

@Composable
fun brumePigments(): BrumePigments = if (duskTheme()) NightPigments else DayPigments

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
