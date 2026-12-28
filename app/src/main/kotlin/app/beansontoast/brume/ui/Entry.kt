package app.beansontoast.brume.ui

import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import app.beansontoast.brume.ui.tv.TvActivity

/*
 * Which of Brume's two screens opens. Only a television's own launcher asks for `LEANBACK_LAUNCHER`
 * (TvActivity); the installer's Open and sideload launchers ask for the plain `LAUNCHER` entry,
 * MainActivity, which hands over to TvActivity on a television.
 */

/** True on a television: the interface mode says so, or the device declares Android TV's own feature. */
internal fun isTelevision(context: Context): Boolean =
    context.getSystemService(UiModeManager::class.java)?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)

/** Opens Brume on the screen made for this device. */
internal fun openBrumeIntent(context: Context): Intent =
    Intent(context, if (isTelevision(context)) TvActivity::class.java else MainActivity::class.java)
