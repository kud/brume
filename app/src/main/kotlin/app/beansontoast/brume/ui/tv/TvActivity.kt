package app.beansontoast.brume.ui.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import app.beansontoast.brume.BrumeApp
import app.beansontoast.brume.ui.AppStyle
import app.beansontoast.brume.ui.ThemeMode
import app.beansontoast.brume.ui.applyBrumeWindow
import app.beansontoast.brume.ui.isConfigurationDark
import app.beansontoast.brume.ui.launch.LaunchIntro
import app.beansontoast.brume.ui.resolvedDark
import app.beansontoast.brume.ui.syncBrumeSplashTheme

/**
 * Google TV / Android TV entry point (`LEANBACK_LAUNCHER`).
 * Shares Brume's exact audio synthesizer, breathing engine, meditation bells, and four flat styles,
 * laid out for 16:9 television screens, D-pad remote control, and pure-black OLED night mode.
 */
class TvActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        val graph = (application as BrumeApp).graph
        val initialMode = ThemeMode.fromStored(graph.settings.themeMode.value)
        val initialStyle = AppStyle.fromStored(graph.settings.appStyle.value)
        val initialNight = graph.settings.isNightNow()
        val initialDark = resolvedDark(initialMode, isConfigurationDark(resources.configuration), initialNight)
        applyBrumeWindow(dark = initialDark, style = initialStyle)
        syncBrumeSplashTheme(initialMode, initialStyle, nightActive = initialNight)
        super.onCreate(savedInstanceState)
        // As on the phone: the volume keys set the media volume, playing or not.
        volumeControlStream = android.media.AudioManager.STREAM_MUSIC
        val intro = LaunchIntro(LaunchIntro.kindFor(restored = savedInstanceState != null))
        splash.setOnExitAnimationListener(intro::takeOver)
        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                val mode = ThemeMode.fromStored(graph.settings.themeMode.value)
                val style = AppStyle.fromStored(graph.settings.appStyle.value)
                val nightNow = graph.settings.isNightNow()
                graph.settings.syncSystemNightMode(mode.name, nightActive = nightNow)
                syncBrumeSplashTheme(mode, style, nightActive = nightNow)
            }
        })
        setContent { BrumeTvRoot(graph, intro) }
    }
}
