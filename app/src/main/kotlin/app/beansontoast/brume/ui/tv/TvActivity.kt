package app.beansontoast.brume.ui.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import app.beansontoast.brume.BrumeApp
import app.beansontoast.brume.ui.launch.LaunchIntro

/**
 * Google TV / Android TV entry point (`LEANBACK_LAUNCHER`).
 * Shares Brume's exact audio synthesizer, breathing engine, meditation bells, and four flat styles,
 * laid out for 16:9 television screens, D-pad remote control, and pure-black OLED night mode.
 */
class TvActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val intro = LaunchIntro(LaunchIntro.kindFor(restored = savedInstanceState != null))
        splash.setOnExitAnimationListener(intro::takeOver)
        val graph = (application as BrumeApp).graph
        setContent { BrumeTvRoot(graph, intro) }
    }
}
