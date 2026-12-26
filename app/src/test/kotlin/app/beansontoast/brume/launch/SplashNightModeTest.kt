package app.beansontoast.brume.launch

import android.app.UiModeManager
import app.beansontoast.brume.R
import app.beansontoast.brume.targetApplicationNightMode
import app.beansontoast.brume.ui.AppStyle
import app.beansontoast.brume.ui.ThemeMode
import app.beansontoast.brume.ui.groundColorArgb
import app.beansontoast.brume.ui.resolvedDark
import app.beansontoast.brume.ui.splashThemeResId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the OS SplashScreen & UiModeManager mapping across ThemeMode × Night Hours × AppStyle so
 * cold launches never flash white-to-black or black-to-white, and SYSTEM never poisons isSystemInDarkTheme.
 */
class SplashNightModeTest {
    @Test fun applicationNightModeHonoursThemeAndNightHoursWithoutPoisoningSystem() {
        assertEquals(UiModeManager.MODE_NIGHT_YES, targetApplicationNightMode("DARK", nightActive = false))
        assertEquals(UiModeManager.MODE_NIGHT_YES, targetApplicationNightMode("DARK", nightActive = true))

        assertEquals(UiModeManager.MODE_NIGHT_NO, targetApplicationNightMode("LIGHT", nightActive = false))
        assertEquals(UiModeManager.MODE_NIGHT_YES, targetApplicationNightMode("LIGHT", nightActive = true))

        // SYSTEM must remain MODE_NIGHT_AUTO even during Night Hours so the next morning's
        // Configuration.uiMode still reflects the phone's real Light/Dark setting.
        assertEquals(UiModeManager.MODE_NIGHT_AUTO, targetApplicationNightMode("SYSTEM", nightActive = false))
        assertEquals(UiModeManager.MODE_NIGHT_AUTO, targetApplicationNightMode("SYSTEM", nightActive = true))
        assertEquals(UiModeManager.MODE_NIGHT_AUTO, targetApplicationNightMode("UNKNOWN", nightActive = false))
    }

    @Test fun resolvedDarkHonoursNightHoursEvenInLightMode() {
        assertTrue(resolvedDark(ThemeMode.DARK, systemDark = false, nightActive = false))
        assertTrue(resolvedDark(ThemeMode.DARK, systemDark = true, nightActive = true))

        assertFalse(resolvedDark(ThemeMode.LIGHT, systemDark = true, nightActive = false))
        assertTrue(resolvedDark(ThemeMode.LIGHT, systemDark = false, nightActive = true))

        assertFalse(resolvedDark(ThemeMode.SYSTEM, systemDark = false, nightActive = false))
        assertTrue(resolvedDark(ThemeMode.SYSTEM, systemDark = true, nightActive = false))
        assertTrue(resolvedDark(ThemeMode.SYSTEM, systemDark = false, nightActive = true))
    }

    @Test fun splashThemeMatchesEveryStyleModeAndNightHoursCombination() {
        assertEquals(R.style.Theme_Brume_Starting_Calque, splashThemeResId(ThemeMode.SYSTEM, AppStyle.CALQUE, nightActive = false))
        assertEquals(R.style.Theme_Brume_Starting_Calque_Dark, splashThemeResId(ThemeMode.SYSTEM, AppStyle.CALQUE, nightActive = true))
        assertEquals(R.style.Theme_Brume_Starting_Calque_Light, splashThemeResId(ThemeMode.LIGHT, AppStyle.CALQUE, nightActive = false))
        assertEquals(R.style.Theme_Brume_Starting_Calque_Dark, splashThemeResId(ThemeMode.LIGHT, AppStyle.CALQUE, nightActive = true))
        assertEquals(R.style.Theme_Brume_Starting_Calque_Dark, splashThemeResId(ThemeMode.DARK, AppStyle.CALQUE, nightActive = false))

        assertEquals(R.style.Theme_Brume_Starting_Riso, splashThemeResId(ThemeMode.SYSTEM, AppStyle.RISO, nightActive = false))
        assertEquals(R.style.Theme_Brume_Starting_Riso_Light, splashThemeResId(ThemeMode.LIGHT, AppStyle.RISO, nightActive = false))
        assertEquals(R.style.Theme_Brume_Starting_Riso_Dark, splashThemeResId(ThemeMode.LIGHT, AppStyle.RISO, nightActive = true))

        assertEquals(R.style.Theme_Brume_Starting_Midori, splashThemeResId(ThemeMode.SYSTEM, AppStyle.MIDORI, nightActive = false))
        assertEquals(R.style.Theme_Brume_Starting_Midori_Light, splashThemeResId(ThemeMode.LIGHT, AppStyle.MIDORI, nightActive = false))
        assertEquals(R.style.Theme_Brume_Starting_Midori_Dark, splashThemeResId(ThemeMode.DARK, AppStyle.MIDORI, nightActive = false))

        assertEquals(R.style.Theme_Brume_Starting_Estampe, splashThemeResId(ThemeMode.SYSTEM, AppStyle.ESTAMPE, nightActive = false))
        assertEquals(R.style.Theme_Brume_Starting_Estampe_Light, splashThemeResId(ThemeMode.LIGHT, AppStyle.ESTAMPE, nightActive = false))
        assertEquals(R.style.Theme_Brume_Starting_Estampe_Dark, splashThemeResId(ThemeMode.SYSTEM, AppStyle.ESTAMPE, nightActive = true))
    }

    @Test fun windowGroundArgbMatchesThemeColorsXml() {
        assertEquals(0xFFF5F1E8.toInt(), groundColorArgb(AppStyle.CALQUE, dark = false))
        assertEquals(0xFF12110F.toInt(), groundColorArgb(AppStyle.CALQUE, dark = true))
        assertEquals(0xFFF4EFE4.toInt(), groundColorArgb(AppStyle.RISO, dark = false))
        assertEquals(0xFF131417.toInt(), groundColorArgb(AppStyle.RISO, dark = true))
        assertEquals(0xFFF3F1EC.toInt(), groundColorArgb(AppStyle.MIDORI, dark = false))
        assertEquals(0xFF101010.toInt(), groundColorArgb(AppStyle.MIDORI, dark = true))
        assertEquals(0xFFEFE9DC.toInt(), groundColorArgb(AppStyle.ESTAMPE, dark = false))
        assertEquals(0xFF0F1316.toInt(), groundColorArgb(AppStyle.ESTAMPE, dark = true))
    }
}
