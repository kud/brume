package app.beansontoast.brume.ui.kit

import androidx.compose.ui.graphics.lerp
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.beansontoast.brume.R
import app.beansontoast.design.LocalReducedMotion
import app.beansontoast.design.rememberReducedMotion

/*
 * The Motifs look: every sound is a pattern, on a plain ground. Colours, type and motion in one place;
 * nothing else in the app picks a colour or a duration of its own.
 */

/** The interface colours. Meaning never rests on one: each is doubled by a word, a mark or a weight. */
@Immutable
class Tokens(
    val night: Boolean,
    val ground: Color, val card: Color, val line: Color, val text: Color, val muted: Color,
    val solid: Color, val onSolid: Color, val blue: Color, val ochre: Color, val focus: Color,
)

val NightTokens = Tokens(
    night = true,
    ground = Color(0xFF0C0E13), card = Color(0xFF1A1E27), line = Color(0xFF7A8190), text = Color(0xFFEDEAE2), muted = Color(0xFFB4B7BE),
    solid = Color(0xFFEDEAE2), onSolid = Color(0xFF12141A), blue = Color(0xFF8FB2D8), ochre = Color(0xFFDDB473), focus = Color(0xFFFFFFFF),
)

val DayTokens = Tokens(
    night = false,
    ground = Color(0xFFF2EEE4), card = Color(0xFFE2DCCD), line = Color(0xFF6E695D), text = Color(0xFF1B1D22), muted = Color(0xFF4E5158),
    solid = Color(0xFF1B1D22), onSolid = Color(0xFFF2EEE4), blue = Color(0xFF2C5B8A), ochre = Color(0xFF8A5C14), focus = Color(0xFF000000),
)

/** Between two palettes, [at] 0 to 1. A motif takes the side it is nearer to. */
internal fun between(a: Tokens, b: Tokens, at: Float): Tokens = when {
    at <= 0f || a.night == b.night -> a
    at >= 1f -> b
    else -> Tokens(if (at < 0.5f) a.night else b.night, lerp(a.ground, b.ground, at), lerp(a.card, b.card, at), lerp(a.line, b.line, at), lerp(a.text, b.text, at), lerp(a.muted, b.muted, at),
        lerp(a.solid, b.solid, at), lerp(a.onSolid, b.onSolid, at), lerp(a.blue, b.blue, at), lerp(a.ochre, b.ochre, at), lerp(a.focus, b.focus, at))
}

val LocalTokens = staticCompositionLocalOf { NightTokens }

/** The part of a fader above its level: decoration, so it has no contrast to keep. */
const val UNFILLED = 0.42f
/** The veil behind a sheet. */
const val VEIL = 0.6f

// --- Type ---------------------------------------------------------------------------------------

@OptIn(ExperimentalTextApi::class)
private fun bricolage(weight: Int) = Font(R.font.bricolage_grotesque, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

/** One variable file; its width (100) and optical size (14) are fixed in it, only the weight varies. */
val Bricolage = FontFamily(bricolage(500), bricolage(600), bricolage(650), bricolage(700), bricolage(750))

object Type {
    private fun style(size: Int, line: Int, weight: Int, tracking: Double = 0.0) = TextStyle(
        fontFamily = Bricolage, fontSize = size.sp, lineHeight = line.sp, fontWeight = FontWeight(weight), letterSpacing = tracking.em,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )

    /** The breathing cue. */ val display = style(58, 58, 700, -0.03)
    /** A tab's title. */ val title = style(38, 41, 700, -0.03)
    /** A page inside a tab. */ val titleSub = style(30, 32, 700, -0.02)
    /** The breathing count. */ val figure = style(34, 40, 600)
    val heading = style(18, 23, 700)
    /** The name on the resume tile. */ val resume = style(21, 25, 700)
    /** The name on a sheet. */ val sheet = style(24, 30, 700)
    /** A value between − and +. */ val value = style(40, 46, 700, -0.02)
    /** A mix's name in the list. */ val mix = style(19, 24, 650)
    /** What is typed. */ val field = style(19, 25, 600)
    /** A meditation's line, read from a distance. */ val said = style(30, 38, 600, -0.015)
    /** A card's title, a step's question. */ val question = style(28, 33, 700, -0.02)
    val body = style(17, 23, 500)
    val button = style(17, 23, 700)
    val row = style(17, 23, 650)
    /** Second lines. */ val label = style(16, 22, 500)
    val tile = style(16, 20, 650)
    val choice = style(16, 20, 600)
    val choiceOn = style(16, 20, 750)
    val small = style(15, 20, 500)
    /** A figure of the 0 to 10 scale. */ val cell = style(15, 20, 600)
    val cellOn = style(15, 20, 750)
    /** A day's figure in the thirty days. */ val day = style(20, 26, 700)
    val tab = style(14, 14, 600)
    val tabOn = style(14, 14, 750)
}

/** The line height as a share of the size, so the lines stay as close whatever the size becomes. */
private fun TextStyle.leading() = if (lineHeight.isEm) lineHeight else (lineHeight.value / fontSize.value).em

/** [style] no larger than it would be at font scale [cap]: for titles, large already, and the tab names, which share one line. */
@Composable
fun capped(style: TextStyle, cap: Float): TextStyle {
    val density = LocalDensity.current
    if (density.fontScale <= cap) return style
    return with(density) { style.copy(fontSize = (style.fontSize.value * cap).dp.toSp(), lineHeight = style.leading()) }
}

/**
 * Large words, made smaller when the longest one would not fit its line: a word is never broken.
 * [among] are the others that take its place, so the size doesn't change from one to the next.
 */
@Composable
fun Fitted(text: String, style: TextStyle, modifier: Modifier = Modifier, among: List<String> = listOf(text), align: TextAlign = TextAlign.Start) = BoxWithConstraints(modifier) {
    val measure = rememberTextMeasurer()
    val room = constraints.maxWidth
    val fit = remember(among, style, room) {
        val widest = among.flatMap { it.split(' ') }.maxOf { measure.measure(it, style, softWrap = false).size.width }
        if (widest <= room) 1f else 0.98f * room / widest
    }
    // Through pixels: large sizes grow less than small ones with the font scale, so a size in sp can't simply be multiplied.
    val fitted = with(LocalDensity.current) { style.copy(fontSize = (style.fontSize.toPx() * fit).toSp(), lineHeight = style.leading()) }
    Text(text, Modifier.fillMaxWidth(), style = if (fit == 1f) style else fitted, textAlign = align)
}

const val TITLE_CAP = 1.25f
const val TAB_CAP = 1.3f

/** From here the bottom buttons stack, tiles go two per row, choices wrap and faders lie down. */
@Composable fun bigText(): Boolean = LocalDensity.current.fontScale >= 1.3f
/** From here choices go one per line. */
@Composable fun hugeText(): Boolean = LocalDensity.current.fontScale >= 1.7f

// --- Space --------------------------------------------------------------------------------------

object Space {
    val margin = 20.dp
    /** The widest the content gets; from a 600 dp window it stays in this column, centred. */
    val column = 560.dp
}

/** Tiles, faders and day cells keep their proportion to the window's width, up to 600 dp. */
val LocalProportion = staticCompositionLocalOf { 1f }

// --- Motion -------------------------------------------------------------------------------------

/** What a finger starts: one curve, never more than 230 ms, always from where things are. */
object Pace {
    val Curve = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    const val PRESS = 80
    const val RELEASE = 120
    const val SELECT = 120
    const val PAGE_OUT = 70
    const val PAGE_IN = 130
    const val PAGE_SLIDE = 28
    const val TAB = 200
    const val GROW = 230
    const val BAR = 180
    /** Day turning to the night colours as a page dims, and back: nobody tapped for it, so it takes its time. */
    const val DUSK = 600
    const val BAR_RISE = 24
    const val SHEET = 220
    const val SHEET_SETTLE = 180
    const val LAUNCH = 180
    const val LAUNCH_DELAY = 40
    /** With reduced motion every change is this fade and nothing else. */
    const val REDUCED = 100
}

/** Material's own styles in the one typeface, for the few Material parts left. */
private val material = Typography().run {
    fun TextStyle.ours() = copy(fontFamily = Bricolage)
    Typography(displayLarge.ours(), displayMedium.ours(), displaySmall.ours(), headlineLarge.ours(), headlineMedium.ours(), headlineSmall.ours(),
        titleLarge.ours(), titleMedium.ours(), titleSmall.ours(), bodyLarge.ours(), bodyMedium.ours(), bodySmall.ours(), labelLarge.ours(), labelMedium.ours(), labelSmall.ours())
}

/**
 * The Motifs theme. Material's own scheme is filled from the same tokens, so a text field or a
 * dialog can't bring another colour in.
 */
@Composable
fun MotifsTheme(night: Boolean, content: @Composable () -> Unit) = Painted(if (night) NightTokens else DayTokens, content)

/** Everything in [content] in the colours of [t]. */
@Composable
internal fun Painted(t: Tokens, content: @Composable () -> Unit) {
    val width = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val scheme = MaterialTheme.colorScheme.copy(
        primary = t.solid, onPrimary = t.onSolid, primaryContainer = t.card, onPrimaryContainer = t.text,
        secondary = t.blue, onSecondary = t.onSolid, secondaryContainer = t.card, onSecondaryContainer = t.text,
        tertiary = t.ochre, onTertiary = t.onSolid, tertiaryContainer = t.card, onTertiaryContainer = t.text,
        background = t.ground, onBackground = t.text, surface = t.ground, onSurface = t.text, surfaceVariant = t.card, onSurfaceVariant = t.muted,
        surfaceContainerLowest = t.ground, surfaceContainerLow = t.ground, surfaceContainer = t.card, surfaceContainerHigh = t.card, surfaceContainerHighest = t.card,
        inverseSurface = t.solid, inverseOnSurface = t.onSolid, inversePrimary = t.onSolid,
        outline = t.line, outlineVariant = t.line, error = t.text, onError = t.onSolid,
    )
    MaterialTheme(colorScheme = scheme, typography = material) {
        CompositionLocalProvider(
            LocalTokens provides t,
            LocalContentColor provides t.text,
            LocalTextStyle provides Type.body,
            LocalReducedMotion provides rememberReducedMotion(),
            LocalProportion provides if (width.value > 0) (minOf(width.value, 600f) / 412f) else 1f,
            content = content,
        )
    }
}
