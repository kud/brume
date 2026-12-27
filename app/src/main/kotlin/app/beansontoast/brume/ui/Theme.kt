package app.beansontoast.brume.ui

import androidx.activity.enableEdgeToEdge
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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Brume's four 100% flat & schematic visual styles, each available in Light and Dark:
 *  - CALQUE  (Calque & Encre): warm rice paper, fine 1dp ink hairlines, dotted astrolabe breathing.
 *  - RISO    (Aplat Risographie): flat matte Japanese mineral colour blocks (indigo, sage, clay, slate).
 *  - MIDORI  (Instrument Midori): subtle dotted grid, crisp technical crosshairs, single vermilion signal.
 *  - ESTAMPE (Estampe Moderne): structured low-radius geometry, strong ink borders, framed flat emblems.
 *
 * Zero glossy 3D "bombé" effects or murky gradients; colour is always paired with form, weight & words.
 */

enum class ThemeMode {
    SYSTEM, LIGHT, DARK;
    companion object {
        fun fromStored(name: String?): ThemeMode = entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

enum class AppStyle {
    CALQUE, RISO, MIDORI, ESTAMPE;
    companion object {
        fun fromStored(name: String?): AppStyle = entries.firstOrNull { it.name == name } ?: CALQUE
    }
}

val LocalAppStyle = staticCompositionLocalOf { AppStyle.CALQUE }

/** Effective rendered dark state: DARK or Night Hours (22:00–06:00) always render dark; SYSTEM follows the OS. */
fun resolvedDark(themeMode: ThemeMode, systemDark: Boolean, nightActive: Boolean): Boolean = when (themeMode) {
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> nightActive
    ThemeMode.SYSTEM -> systemDark || nightActive
}

/** Exact ARGB ground color for [style] and [dark], matching [BrumeTheme]'s background slot. */
fun groundColorArgb(style: AppStyle, dark: Boolean): Int {
    val scheme = colorsFor(style).let { if (dark) it.dark else it.light }
    val c = scheme.background
    val a = (c.alpha * 255f + 0.5f).toInt().coerceIn(0, 255)
    val r = (c.red * 255f + 0.5f).toInt().coerceIn(0, 255)
    val g = (c.green * 255f + 0.5f).toInt().coerceIn(0, 255)
    val b = (c.blue * 255f + 0.5f).toInt().coerceIn(0, 255)
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}

/**
 * Exact Android 12+ SplashScreen theme resource for the active [themeMode], [style], and [nightActive].
 * Using [android.window.SplashScreen.setSplashScreenTheme] persists the exact ground colour on all
 * launchers (including OEM launchers that ignore [android.app.UiModeManager.setApplicationNightMode])
 * and supports Night Hours even under [ThemeMode.SYSTEM] without poisoning [android.content.res.Configuration.uiMode].
 */
fun splashThemeResId(themeMode: ThemeMode, style: AppStyle, nightActive: Boolean): Int = when {
    themeMode == ThemeMode.DARK || nightActive -> when (style) {
        AppStyle.CALQUE -> R.style.Theme_Brume_Starting_Calque_Dark
        AppStyle.RISO -> R.style.Theme_Brume_Starting_Riso_Dark
        AppStyle.MIDORI -> R.style.Theme_Brume_Starting_Midori_Dark
        AppStyle.ESTAMPE -> R.style.Theme_Brume_Starting_Estampe_Dark
    }
    themeMode == ThemeMode.LIGHT -> when (style) {
        AppStyle.CALQUE -> R.style.Theme_Brume_Starting_Calque_Light
        AppStyle.RISO -> R.style.Theme_Brume_Starting_Riso_Light
        AppStyle.MIDORI -> R.style.Theme_Brume_Starting_Midori_Light
        AppStyle.ESTAMPE -> R.style.Theme_Brume_Starting_Estampe_Light
    }
    else -> when (style) {
        AppStyle.CALQUE -> R.style.Theme_Brume_Starting_Calque
        AppStyle.RISO -> R.style.Theme_Brume_Starting_Riso
        AppStyle.MIDORI -> R.style.Theme_Brume_Starting_Midori
        AppStyle.ESTAMPE -> R.style.Theme_Brume_Starting_Estampe
    }
}

/** True when [configuration] currently reports Android's system night mode. */
fun isConfigurationDark(configuration: android.content.res.Configuration): Boolean =
    (configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
        android.content.res.Configuration.UI_MODE_NIGHT_YES

/** Aligns the window ground and edge-to-edge system bar icon contrast with the active Brume theme. */
fun androidx.activity.ComponentActivity.applyBrumeWindow(dark: Boolean, style: AppStyle) {
    window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(groundColorArgb(style, dark)))
    val barStyle = if (dark) {
        androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
    } else {
        androidx.activity.SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
    }
    enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
}

/** Persists the matching SplashScreen theme on Android 12+ so the next cold start opens on the exact ground. */
fun androidx.activity.ComponentActivity.syncBrumeSplashTheme(
    themeMode: ThemeMode,
    style: AppStyle,
    nightActive: Boolean,
) {
    if (android.os.Build.VERSION.SDK_INT < 31) return
    val themeId = splashThemeResId(themeMode, style, nightActive)
    try {
        splashScreen.setSplashScreenTheme(themeId)
    } catch (_: Throwable) {
        // Some OEM wrappers or Robolectric shadows may not support setSplashScreenTheme.
    }
}

// ── 01. Calque & Encre (architectural paper & ink) ──
private val calqueLight = lightColorScheme(
    primary = Color(0xFF8E6238), onPrimary = Color(0xFFFAF7F1),
    primaryContainer = Color(0xFFF0E4D2), onPrimaryContainer = Color(0xFF2B1C0D),
    secondary = Color(0xFF4F6152), onSecondary = Color(0xFFFAF7F1),
    secondaryContainer = Color(0xFFE6ECE4), onSecondaryContainer = Color(0xFF1A241C),
    tertiary = Color(0xFF965134), onTertiary = Color(0xFFFAF7F1),
    tertiaryContainer = Color(0xFFF3E2D8), onTertiaryContainer = Color(0xFF2E170C),
    background = Color(0xFFF5F1E8), onBackground = Color(0xFF1B1917),
    surface = Color(0xFFF5F1E8), onSurface = Color(0xFF1B1917),
    surfaceVariant = Color(0xFFE9E2D4), onSurfaceVariant = Color(0xFF5D554B),
    surfaceContainerLowest = Color(0xFFFAF7F1), surfaceContainerLow = Color(0xFFF3EEE3),
    surfaceContainer = Color(0xFFEBE4D7), surfaceContainerHigh = Color(0xFFE1D8C8),
    surfaceContainerHighest = Color(0xFFD5CCBE),
    inverseSurface = Color(0xFF1B1917), inverseOnSurface = Color(0xFFF5F1E8), inversePrimary = Color(0xFFD4B083),
    outline = Color(0xFFB5AA9A), outlineVariant = Color(0xFFD5CCBE),
    error = Color(0xFF9C3D2C), onError = Color(0xFFFAF7F1),
)

private val calqueDark = darkColorScheme(
    primary = Color(0xFFD4B083), onPrimary = Color(0xFF12110F),
    primaryContainer = Color(0xFF33281C), onPrimaryContainer = Color(0xFFF5E6D0),
    secondary = Color(0xFFAEC0B0), onSecondary = Color(0xFF121813),
    secondaryContainer = Color(0xFF1F2721), onSecondaryContainer = Color(0xFFE4EFE5),
    tertiary = Color(0xFFDFAA8A), onTertiary = Color(0xFF21130B),
    tertiaryContainer = Color(0xFF342319), onTertiaryContainer = Color(0xFFF8E5D8),
    background = Color(0xFF12110F), onBackground = Color(0xFFEDE7DC),
    surface = Color(0xFF12110F), onSurface = Color(0xFFEDE7DC),
    surfaceVariant = Color(0xFF221F1B), onSurfaceVariant = Color(0xFFA89E90),
    surfaceContainerLowest = Color(0xFF191714), surfaceContainerLow = Color(0xFF161411),
    surfaceContainer = Color(0xFF23201C), surfaceContainerHigh = Color(0xFF2D2924),
    surfaceContainerHighest = Color(0xFF38332C),
    inverseSurface = Color(0xFFEDE7DC), inverseOnSurface = Color(0xFF12110F), inversePrimary = Color(0xFF8E6238),
    outline = Color(0xFF5A5247), outlineVariant = Color(0xFF2E2A25),
    error = Color(0xFFEBAA98), onError = Color(0xFF2A120C),
)

// ── 02. Aplat Risographie (flat Japanese mineral blocks) ──
private val risoLight = lightColorScheme(
    primary = Color(0xFFA65433), onPrimary = Color(0xFFFCF9F2),
    primaryContainer = Color(0xFFEFE0D5), onPrimaryContainer = Color(0xFF31170B),
    secondary = Color(0xFF47644C), onSecondary = Color(0xFFFCF9F2),
    secondaryContainer = Color(0xFFD8E4D8), onSecondaryContainer = Color(0xFF1A261B),
    tertiary = Color(0xFF455A73), onTertiary = Color(0xFFFCF9F2),
    tertiaryContainer = Color(0xFFDDE4EE), onTertiaryContainer = Color(0xFF172230),
    background = Color(0xFFF4EFE4), onBackground = Color(0xFF191817),
    surface = Color(0xFFF4EFE4), onSurface = Color(0xFF191817),
    surfaceVariant = Color(0xFFE8E0D0), onSurfaceVariant = Color(0xFF564F46),
    surfaceContainerLowest = Color(0xFFFCF9F2), surfaceContainerLow = Color(0xFFF2ECE0),
    surfaceContainer = Color(0xFFE8E0D2), surfaceContainerHigh = Color(0xFFDDD4C4),
    surfaceContainerHighest = Color(0xFFD0C6B4),
    inverseSurface = Color(0xFF232836), inverseOnSurface = Color(0xFFF4EFE4), inversePrimary = Color(0xFFDF8B64),
    outline = Color(0xFFA89F90), outlineVariant = Color(0xFFC8BFAF),
    error = Color(0xFFA33928), onError = Color(0xFFFCF9F2),
)

private val risoDark = darkColorScheme(
    primary = Color(0xFFDF8B64), onPrimary = Color(0xFF131417),
    primaryContainer = Color(0xFF34241D), onPrimaryContainer = Color(0xFFFAE4D8),
    secondary = Color(0xFF9AC1A1), onSecondary = Color(0xFF121C15),
    secondaryContainer = Color(0xFF1D2921), onSecondaryContainer = Color(0xFFE3EDE4),
    tertiary = Color(0xFF9CB4CF), onTertiary = Color(0xFF121A24),
    tertiaryContainer = Color(0xFF1E2430), onTertiaryContainer = Color(0xFFE2EBF5),
    background = Color(0xFF131417), onBackground = Color(0xFFEFEAE0),
    surface = Color(0xFF131417), onSurface = Color(0xFFEFEAE0),
    surfaceVariant = Color(0xFF23262E), onSurfaceVariant = Color(0xFFA6A29A),
    surfaceContainerLowest = Color(0xFF1B1D22), surfaceContainerLow = Color(0xFF17191E),
    surfaceContainer = Color(0xFF23262D), surfaceContainerHigh = Color(0xFF2D313A),
    surfaceContainerHighest = Color(0xFF393E49),
    inverseSurface = Color(0xFFEFEAE0), inverseOnSurface = Color(0xFF131417), inversePrimary = Color(0xFFA65433),
    outline = Color(0xFF545A68), outlineVariant = Color(0xFF323640),
    error = Color(0xFFEB9C8A), onError = Color(0xFF28120C),
)

// ── 03. Instrument Midori (technical stationery + vermilion signal) ──
private val midoriLight = lightColorScheme(
    primary = Color(0xFFC84727), onPrimary = Color(0xFFF9F8F4),
    primaryContainer = Color(0xFFF5E1DB), onPrimaryContainer = Color(0xFF3A1208),
    secondary = Color(0xFF3A3A37), onSecondary = Color(0xFFF9F8F4),
    secondaryContainer = Color(0xFFE8E5DD), onSecondaryContainer = Color(0xFF161615),
    tertiary = Color(0xFF54524C), onTertiary = Color(0xFFF9F8F4),
    tertiaryContainer = Color(0xFFECEAE3), onTertiaryContainer = Color(0xFF1F1E1B),
    background = Color(0xFFF3F1EC), onBackground = Color(0xFF161615),
    surface = Color(0xFFF3F1EC), onSurface = Color(0xFF161615),
    surfaceVariant = Color(0xFFE7E4DC), onSurfaceVariant = Color(0xFF5D5B56),
    surfaceContainerLowest = Color(0xFFF9F8F4), surfaceContainerLow = Color(0xFFF0EEE8),
    surfaceContainer = Color(0xFFE6E3DB), surfaceContainerHigh = Color(0xFFDCD8CE),
    surfaceContainerHighest = Color(0xFFD0CCC2),
    inverseSurface = Color(0xFF161615), inverseOnSurface = Color(0xFFF3F1EC), inversePrimary = Color(0xFFE66A46),
    outline = Color(0xFF9C9990), outlineVariant = Color(0xFFCBC8C0),
    error = Color(0xFFB3321C), onError = Color(0xFFF9F8F4),
)

private val midoriDark = darkColorScheme(
    primary = Color(0xFFE66A46), onPrimary = Color(0xFF101010),
    primaryContainer = Color(0xFF381E17), onPrimaryContainer = Color(0xFFFCE2DA),
    secondary = Color(0xFFC8C5BC), onSecondary = Color(0xFF101010),
    secondaryContainer = Color(0xFF232321), onSecondaryContainer = Color(0xFFECEAE4),
    tertiary = Color(0xFFA8A59C), onTertiary = Color(0xFF101010),
    tertiaryContainer = Color(0xFF252522), onTertiaryContainer = Color(0xFFE5E3DC),
    background = Color(0xFF101010), onBackground = Color(0xFFECEAE4),
    surface = Color(0xFF101010), onSurface = Color(0xFFECEAE4),
    surfaceVariant = Color(0xFF21211F), onSurfaceVariant = Color(0xFF9E9C95),
    surfaceContainerLowest = Color(0xFF181817), surfaceContainerLow = Color(0xFF141413),
    surfaceContainer = Color(0xFF222220), surfaceContainerHigh = Color(0xFF2C2C29),
    surfaceContainerHighest = Color(0xFF383834),
    inverseSurface = Color(0xFFECEAE4), inverseOnSurface = Color(0xFF101010), inversePrimary = Color(0xFFC84727),
    outline = Color(0xFF565652), outlineVariant = Color(0xFF2D2D2B),
    error = Color(0xFFF28B72), onError = Color(0xFF260F09),
)

// ── 04. Estampe Moderne (structured woodblock geometry) ──
private val estampeLight = lightColorScheme(
    primary = Color(0xFF2D5A4C), onPrimary = Color(0xFFF8F4EB),
    primaryContainer = Color(0xFFCAD9CE), onPrimaryContainer = Color(0xFF10241E),
    secondary = Color(0xFF14171A), onSecondary = Color(0xFFEFE9DC),
    secondaryContainer = Color(0xFFE6C9A8), onSecondaryContainer = Color(0xFF1E140B),
    tertiary = Color(0xFF385068), onTertiary = Color(0xFFF8F4EB),
    tertiaryContainer = Color(0xFFCFD8E3), onTertiaryContainer = Color(0xFF121F2D),
    background = Color(0xFFEFE9DC), onBackground = Color(0xFF14171A),
    surface = Color(0xFFEFE9DC), onSurface = Color(0xFF14171A),
    surfaceVariant = Color(0xFFE2DAC8), onSurfaceVariant = Color(0xFF4C504D),
    surfaceContainerLowest = Color(0xFFF8F4EB), surfaceContainerLow = Color(0xFFEDE6D7),
    surfaceContainer = Color(0xFFE1D9C6), surfaceContainerHigh = Color(0xFFD6CCB6),
    surfaceContainerHighest = Color(0xFFC9BEA5),
    inverseSurface = Color(0xFF141C24), inverseOnSurface = Color(0xFFEFE9DC), inversePrimary = Color(0xFF79B39E),
    outline = Color(0xFF4A4E50), outlineVariant = Color(0xFF14171A),
    error = Color(0xFF9C3527), onError = Color(0xFFF8F4EB),
)

private val estampeDark = darkColorScheme(
    primary = Color(0xFF79B39E), onPrimary = Color(0xFF0F1316),
    primaryContainer = Color(0xFF1F3E35), onPrimaryContainer = Color(0xFFE6F3EE),
    secondary = Color(0xFFE2BA8B), onSecondary = Color(0xFF1A120A),
    secondaryContainer = Color(0xFF30241A), onSecondaryContainer = Color(0xFFF7E7D5),
    tertiary = Color(0xFF93AFCB), onTertiary = Color(0xFF0F1821),
    tertiaryContainer = Color(0xFF1D2733), onTertiaryContainer = Color(0xFFE3EDF7),
    background = Color(0xFF0F1316), onBackground = Color(0xFFEFE9DC),
    surface = Color(0xFF0F1316), onSurface = Color(0xFFEFE9DC),
    surfaceVariant = Color(0xFF1E262B), onSurfaceVariant = Color(0xFFA2AAAF),
    surfaceContainerLowest = Color(0xFF161C20), surfaceContainerLow = Color(0xFF13181C),
    surfaceContainer = Color(0xFF1E262C), surfaceContainerHigh = Color(0xFF28323A),
    surfaceContainerHighest = Color(0xFF33404A),
    inverseSurface = Color(0xFFEFE9DC), inverseOnSurface = Color(0xFF0F1316), inversePrimary = Color(0xFF2D5A4C),
    outline = Color(0xFF6B7780), outlineVariant = Color(0xFF3E484F),
    error = Color(0xFFEC9B8B), onError = Color(0xFF26110C),
)

val BrumeColors = GammeColors(light = calqueLight, dark = calqueDark)

private fun colorsFor(style: AppStyle): GammeColors = when (style) {
    AppStyle.CALQUE -> GammeColors(light = calqueLight, dark = calqueDark)
    AppStyle.RISO -> GammeColors(light = risoLight, dark = risoDark)
    AppStyle.MIDORI -> GammeColors(light = midoriLight, dark = midoriDark)
    AppStyle.ESTAMPE -> GammeColors(light = estampeLight, dark = estampeDark)
}

/**
 * 100% flat surface, border, and geometric rhythm tokens for the active [AppStyle].
 * Zero gradients or glossy fills; colour always rides alongside form, weight, and words.
 */
data class BrumePigments(
    val sleepSurface: Color,
    val sleepInk: Color,
    val sleepSub: Color,
    val sleepAccent: Color,
    val sleepBorder: Color,
    val settleSurface: Color,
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
    val strongBorder: Color,
    val hillFar: Color,
    val hillNear: Color,
    val cardRadius: Dp = 14.dp,
    val tileRadius: Dp = 12.dp,
    val ctaRadius: Dp = 12.dp,
    val borderWidth: Dp = 1.dp,
    val dottedGrid: Boolean = false,
    val numberedHero: Boolean = false,
)

private val CalqueDayPigments = BrumePigments(
    sleepSurface = Color(0xFFFAF7F1), sleepInk = Color(0xFF1B1917), sleepSub = Color(0xFF6E665C),
    sleepAccent = Color(0xFF8E6238), sleepBorder = Color(0xFFD5CCBE),
    settleSurface = Color(0xFFFAF7F1), settleInk = Color(0xFF1B1917), settleSub = Color(0xFF6E665C),
    settleAccent = Color(0xFF4F6152), settleBorder = Color(0xFFD5CCBE),
    breathCard = Color(0xFFFAF7F1), breathChip = Color(0xFFF0E4D2), breathAccent = Color(0xFF8E6238),
    meditateCard = Color(0xFFFAF7F1), meditateChip = Color(0xFFE6ECE4), meditateAccent = Color(0xFF4F6152),
    tonesCard = Color(0xFFFAF7F1), tonesChip = Color(0xFFE6EBF0), tonesAccent = Color(0xFF4A5C70),
    earChip = Color(0xFFF2E6DC), journalChip = Color(0xFFF2EAD8), learnChip = Color(0xFFE7EDE4),
    cardBorder = Color(0xFFD5CCBE), strongBorder = Color(0xFF1B1917),
    hillFar = Color(0xFFE9E2D4), hillNear = Color(0xFFDFD6C5),
    cardRadius = 14.dp, tileRadius = 12.dp, ctaRadius = 12.dp, borderWidth = 1.dp,
)

private val CalqueNightPigments = BrumePigments(
    sleepSurface = Color(0xFF191714), sleepInk = Color(0xFFEDE7DC), sleepSub = Color(0xFF9A9184),
    sleepAccent = Color(0xFFD4B083), sleepBorder = Color(0xFF2E2A25),
    settleSurface = Color(0xFF191714), settleInk = Color(0xFFEDE7DC), settleSub = Color(0xFF9A9184),
    settleAccent = Color(0xFFAEC0B0), settleBorder = Color(0xFF2E2A25),
    breathCard = Color(0xFF191714), breathChip = Color(0xFF2D251C), breathAccent = Color(0xFFD4B083),
    meditateCard = Color(0xFF191714), meditateChip = Color(0xFF202821), meditateAccent = Color(0xFFAEC0B0),
    tonesCard = Color(0xFF191714), tonesChip = Color(0xFF20252C), tonesAccent = Color(0xFFA0B3C8),
    earChip = Color(0xFF2B221C), journalChip = Color(0xFF2A251B), learnChip = Color(0xFF1F2721),
    cardBorder = Color(0xFF2E2A25), strongBorder = Color(0xFFD4B083),
    hillFar = Color(0xFF1C1916), hillNear = Color(0xFF231F1B),
    cardRadius = 14.dp, tileRadius = 12.dp, ctaRadius = 12.dp, borderWidth = 1.dp,
)

private val RisoDayPigments = BrumePigments(
    sleepSurface = Color(0xFF232836), sleepInk = Color(0xFFF4EFE4), sleepSub = Color(0xFFB8BECD),
    sleepAccent = Color(0xFFE6B686), sleepBorder = Color(0xFF191817),
    settleSurface = Color(0xFFD8E4D8), settleInk = Color(0xFF1A261B), settleSub = Color(0xFF445847),
    settleAccent = Color(0xFF3B5A40), settleBorder = Color(0xFF8FA690),
    breathCard = Color(0xFFEFE0D5), breathChip = Color(0xFFE3C8B5), breathAccent = Color(0xFFA65433),
    meditateCard = Color(0xFFDCE6DC), meditateChip = Color(0xFFC5D8C6), meditateAccent = Color(0xFF47644C),
    tonesCard = Color(0xFFDDE4EE), tonesChip = Color(0xFFC6D3E3), tonesAccent = Color(0xFF455A73),
    earChip = Color(0xFFEFE0D5), journalChip = Color(0xFFF0E6CF), learnChip = Color(0xFFDCE6DC),
    cardBorder = Color(0xFFC8BFAF), strongBorder = Color(0xFF191817),
    hillFar = Color(0xFFE5DEC9), hillNear = Color(0xFFD8DFD3),
    cardRadius = 18.dp, tileRadius = 14.dp, ctaRadius = 16.dp, borderWidth = 1.dp,
)

private val RisoNightPigments = BrumePigments(
    sleepSurface = Color(0xFF1D2335), sleepInk = Color(0xFFEFEAE0), sleepSub = Color(0xFFA7B1C9),
    sleepAccent = Color(0xFFDF8B64), sleepBorder = Color(0xFF3F4B6B),
    settleSurface = Color(0xFF1D2921), settleInk = Color(0xFFE3EDE4), settleSub = Color(0xFFA3BCA7),
    settleAccent = Color(0xFF9AC1A1), settleBorder = Color(0xFF3E5745),
    breathCard = Color(0xFF2B201C), breathChip = Color(0xFF3D2C25), breathAccent = Color(0xFFDF8B64),
    meditateCard = Color(0xFF1D2921), meditateChip = Color(0xFF2B3D31), meditateAccent = Color(0xFF9AC1A1),
    tonesCard = Color(0xFF1E2430), tonesChip = Color(0xFF2C3648), tonesAccent = Color(0xFF9CB4CF),
    earChip = Color(0xFF352620), journalChip = Color(0xFF342C1F), learnChip = Color(0xFF233227),
    cardBorder = Color(0xFF323640), strongBorder = Color(0xFFE5B283),
    hillFar = Color(0xFF191C22), hillNear = Color(0xFF1E2522),
    cardRadius = 18.dp, tileRadius = 14.dp, ctaRadius = 16.dp, borderWidth = 1.dp,
)

private val MidoriDayPigments = BrumePigments(
    sleepSurface = Color(0xFF161615), sleepInk = Color(0xFFF3F1EC), sleepSub = Color(0xFFA3A098),
    sleepAccent = Color(0xFFE66A46), sleepBorder = Color(0xFF161615),
    settleSurface = Color(0xFFF9F8F4), settleInk = Color(0xFF161615), settleSub = Color(0xFF696762),
    settleAccent = Color(0xFFC84727), settleBorder = Color(0xFF161615),
    breathCard = Color(0xFFF9F8F4), breathChip = Color(0xFFF5E1DB), breathAccent = Color(0xFFC84727),
    meditateCard = Color(0xFFF9F8F4), meditateChip = Color(0xFFEAE7DF), meditateAccent = Color(0xFF3A3A37),
    tonesCard = Color(0xFFF9F8F4), tonesChip = Color(0xFFEAE7DF), tonesAccent = Color(0xFF3A3A37),
    earChip = Color(0xFFF3E6E2), journalChip = Color(0xFFECEAE3), learnChip = Color(0xFFECEAE3),
    cardBorder = Color(0xFFCBC8C0), strongBorder = Color(0xFF161615),
    hillFar = Color(0xFFE8E5DD), hillNear = Color(0xFFDEDAD0),
    cardRadius = 10.dp, tileRadius = 8.dp, ctaRadius = 8.dp, borderWidth = 1.dp,
    dottedGrid = true, numberedHero = true,
)

private val MidoriNightPigments = BrumePigments(
    sleepSurface = Color(0xFF1F1F1D), sleepInk = Color(0xFFECEAE4), sleepSub = Color(0xFF999790),
    sleepAccent = Color(0xFFE66A46), sleepBorder = Color(0xFFECEAE4),
    settleSurface = Color(0xFF181817), settleInk = Color(0xFFECEAE4), settleSub = Color(0xFF8E8C86),
    settleAccent = Color(0xFFE66A46), settleBorder = Color(0xFF3C3C39),
    breathCard = Color(0xFF181817), breathChip = Color(0xFF331D17), breathAccent = Color(0xFFE66A46),
    meditateCard = Color(0xFF181817), meditateChip = Color(0xFF252522), meditateAccent = Color(0xFFC8C5BC),
    tonesCard = Color(0xFF181817), tonesChip = Color(0xFF252522), tonesAccent = Color(0xFFC8C5BC),
    earChip = Color(0xFF301D18), journalChip = Color(0xFF262623), learnChip = Color(0xFF262623),
    cardBorder = Color(0xFF2D2D2B), strongBorder = Color(0xFFECEAE4),
    hillFar = Color(0xFF161615), hillNear = Color(0xFF1D1D1B),
    cardRadius = 10.dp, tileRadius = 8.dp, ctaRadius = 8.dp, borderWidth = 1.dp,
    dottedGrid = true, numberedHero = true,
)

private val EstampeDayPigments = BrumePigments(
    sleepSurface = Color(0xFF141C24), sleepInk = Color(0xFFEFE9DC), sleepSub = Color(0xFF9FB0BD),
    sleepAccent = Color(0xFFE2BA8B), sleepBorder = Color(0xFF14171A),
    settleSurface = Color(0xFF2D5A4C), settleInk = Color(0xFFF4F1E8), settleSub = Color(0xFFCBDCD5),
    settleAccent = Color(0xFFF4F1E8), settleBorder = Color(0xFF14171A),
    breathCard = Color(0xFFE6C9A8), breathChip = Color(0xFFD8B68F), breathAccent = Color(0xFF2D5A4C),
    meditateCard = Color(0xFFCAD9CE), meditateChip = Color(0xFFB3C7B9), meditateAccent = Color(0xFF2D5A4C),
    tonesCard = Color(0xFFCFD8E3), tonesChip = Color(0xFFB9C6D6), tonesAccent = Color(0xFF141C24),
    earChip = Color(0xFFE6C9A8), journalChip = Color(0xFFE4D8BE), learnChip = Color(0xFFCAD9CE),
    cardBorder = Color(0xFF14171A), strongBorder = Color(0xFF14171A),
    hillFar = Color(0xFFDDD5C3), hillNear = Color(0xFFC7D3C9),
    cardRadius = 8.dp, tileRadius = 6.dp, ctaRadius = 6.dp, borderWidth = 1.35.dp,
)

private val EstampeNightPigments = BrumePigments(
    sleepSurface = Color(0xFF1B2733), sleepInk = Color(0xFFEFE9DC), sleepSub = Color(0xFFA5B8C9),
    sleepAccent = Color(0xFFE2BA8B), sleepBorder = Color(0xFF506478),
    settleSurface = Color(0xFF1F3E35), settleInk = Color(0xFFEFE9DC), settleSub = Color(0xFFAFCEC4),
    settleAccent = Color(0xFF79B39E), settleBorder = Color(0xFF497A6C),
    breathCard = Color(0xFF30241A), breathChip = Color(0xFF423224), breathAccent = Color(0xFFE2BA8B),
    meditateCard = Color(0xFF1C2E26), meditateChip = Color(0xFF294237), meditateAccent = Color(0xFF79B39E),
    tonesCard = Color(0xFF1D2733), tonesChip = Color(0xFF2B3A4D), tonesAccent = Color(0xFF93AFCB),
    earChip = Color(0xFF382A1E), journalChip = Color(0xFF322C20), learnChip = Color(0xFF21362D),
    cardBorder = Color(0xFF3E484F), strongBorder = Color(0xFFEFE9DC),
    hillFar = Color(0xFF151D22), hillNear = Color(0xFF192622),
    cardRadius = 8.dp, tileRadius = 6.dp, ctaRadius = 6.dp, borderWidth = 1.35.dp,
)

@Composable
fun brumePigments(): BrumePigments {
    val night = duskTheme()
    return when (LocalAppStyle.current) {
        AppStyle.CALQUE -> if (night) CalqueNightPigments else CalqueDayPigments
        AppStyle.RISO -> if (night) RisoNightPigments else RisoDayPigments
        AppStyle.MIDORI -> if (night) MidoriNightPigments else MidoriDayPigments
        AppStyle.ESTAMPE -> if (night) EstampeNightPigments else EstampeDayPigments
    }
}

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

/** Night forces the warm charcoal scheme and dim tier; otherwise [dark] decides. Never true black. */
@Composable
fun BrumeTheme(dark: Boolean, night: Boolean, style: AppStyle = AppStyle.CALQUE, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAppStyle provides style) {
        GammeTheme(colors = colorsFor(style), darkTheme = dark || night, trueBlack = false, dim = night, typography = brumeTypography(), content = content)
    }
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
        noise == NoiseColour.BLUE -> {
            // Fine rising ripples — airy upper-band companion to Pink and White.
            for (i in 0 until 5) {
                wave(h * (0.14f + 0.18f * i), h * 0.032f, w * 0.17f, i * 0.9f, 0f, w, color.copy(alpha = color.alpha * (1f - 0.12f * i)), 1.05f * px)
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
        ambience == Ambience.OM_HUM -> {
            // Warm deep monastic resonance waves + singing-bowl rim.
            for (i in 0 until 3) {
                wave(h * (0.28f + 0.22f * i), h * (0.09f - 0.015f * i), w * 0.72f, i * 1.4f, 0f, w, color.copy(alpha = color.alpha * (1f - 0.16f * i)), 1.6f * px)
            }
        }
        ambience == Ambience.KISSATEN -> {
            // Concentric vinyl grooves & gentle tonearm line.
            val cx = w * 0.50f; val cy = h * 0.54f
            listOf(0.16f, 0.27f, 0.38f).forEachIndexed { i, rf ->
                val rad = minOf(w, h) * rf
                drawCircle(color.copy(alpha = color.alpha * (1f - 0.16f * i)), rad, Offset(cx, cy), style = Stroke(1.25f * px))
            }
            drawCircle(color, 1.8f * px, Offset(cx, cy))
            drawLine(color.copy(alpha = color.alpha * 0.85f), Offset(w * 0.82f, h * 0.16f), Offset(cx + minOf(w, h) * 0.24f, cy - minOf(w, h) * 0.08f), 1.3f * px, StrokeCap.Round)
        }
        ambience == Ambience.INTROSPECTION -> {
            // Slow-drifting ambient arcs & floating harmonics.
            val cx = w * 0.50f; val cy = h * 0.52f
            listOf(0.20f, 0.34f, 0.48f).forEachIndexed { i, rf ->
                val rad = minOf(w, h) * rf
                drawArc(
                    color.copy(alpha = color.alpha * (0.95f - 0.22f * i)),
                    startAngle = 195f + i * 12f,
                    sweepAngle = 150f - i * 16f,
                    useCenter = false,
                    topLeft = Offset(cx - rad, cy - rad),
                    size = androidx.compose.ui.geometry.Size(rad * 2, rad * 2),
                    style = Stroke(1.3f * px, cap = StrokeCap.Round),
                )
            }
            drawCircle(color.copy(alpha = color.alpha * 0.85f), 2.0f * px, Offset(cx, cy - minOf(w, h) * 0.04f))
        }
    }
}
