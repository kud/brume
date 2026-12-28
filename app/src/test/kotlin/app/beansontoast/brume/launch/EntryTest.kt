package app.beansontoast.brume.launch

import android.app.Activity
import android.app.UiModeManager
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import app.beansontoast.brume.BrumeApp
import app.beansontoast.brume.playback.PlaybackService
import app.beansontoast.brume.ui.MainActivity
import app.beansontoast.brume.ui.isTelevision
import app.beansontoast.brume.ui.tv.TvActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Every way into Brume lands on the television's screen on a television, and on the phone's elsewhere. */
@RunWith(RobolectricTestRunner::class)
class EntryTest {
    private val app = ApplicationProvider.getApplicationContext<BrumeApp>()
    private val packages get() = app.packageManager

    private fun televisionMode() {
        shadowOf(app.getSystemService(UiModeManager::class.java)).setCurrentModeType(Configuration.UI_MODE_TYPE_TELEVISION)
    }

    private fun leanback() {
        shadowOf(packages).setSystemFeature(PackageManager.FEATURE_LEANBACK, true)
    }

    private val Intent?.opens: String? get() = this?.component?.className

    private fun assertHandsOverToTheTelevision() {
        val main = Robolectric.buildActivity(MainActivity::class.java).create().get()
        assertEquals(TvActivity::class.java.name, shadowOf(main).nextStartedActivity.opens)
        assertNull("one hand-over only", shadowOf(main).nextStartedActivity)
        assertTrue("the phone's activity must close", main.isFinishing)
        assertNull("the phone's screen must never be composed", main.content())
    }

    private fun Activity.content() = findViewById<android.view.ViewGroup>(android.R.id.content)?.getChildAt(0)

    /** What the installer's Open and a sideload launcher ask for, against the television launcher's own. */
    @Test fun `the plain launch intent is the phone's entry even on a television`() {
        televisionMode(); leanback()
        assertEquals(MainActivity::class.java.name, packages.getLaunchIntentForPackage(app.packageName).opens)
        assertEquals(TvActivity::class.java.name, packages.getLeanbackLaunchIntentForPackage(app.packageName).opens)
    }

    @Test fun `on a television by its interface mode the phone's entry hands over`() {
        televisionMode()
        assertHandsOverToTheTelevision()
    }

    @Test fun `on a television by its declared feature the phone's entry hands over`() {
        leanback()
        assertHandsOverToTheTelevision()
    }

    /** The hand-over reuses a television screen already open only while these stay true. */
    @Test fun `both entries are single and share one task`() {
        val main = packages.getActivityInfo(Intent(app, MainActivity::class.java).component!!, 0)
        val tv = packages.getActivityInfo(Intent(app, TvActivity::class.java).component!!, 0)
        assertEquals(ActivityInfo.LAUNCH_SINGLE_TASK, main.launchMode)
        assertEquals(ActivityInfo.LAUNCH_SINGLE_TASK, tv.launchMode)
        assertEquals(main.taskAffinity, tv.taskAffinity)
    }

    @Test fun `the hand-over leaves what is playing alone`() {
        televisionMode()
        app.graph.player.play()
        val before = app.graph.player.ui.value
        assertTrue(before.playing)
        Robolectric.buildActivity(MainActivity::class.java).create().destroy()
        assertEquals(before, app.graph.player.ui.value)
    }

    private fun assertStaysOnThePhoneScreen() {
        assertFalse(isTelevision(app))
        val main = Robolectric.buildActivity(MainActivity::class.java).create().get()
        assertNull(shadowOf(main).nextStartedActivity)
        assertFalse(main.isFinishing)
        assertNotNull(main.content())
    }

    @Test fun `a phone keeps its screen`() = assertStaysOnThePhoneScreen()

    @Test @Config(qualifiers = "w840dp-h900dp") fun `an open foldable keeps the phone's screen`() = assertStaysOnThePhoneScreen()

    @Test @Config(qualifiers = "w1280dp-h800dp-land") fun `a tablet keeps the phone's screen`() = assertStaysOnThePhoneScreen()

    /** A tap on the playback notification: what it opens. */
    private fun notificationOpens(): String? {
        val controller = Robolectric.buildService(PlaybackService::class.java).create()
        val service = controller.get()
        service.onStartCommand(Intent(app, PlaybackService::class.java).setAction(PlaybackService.ACTION_PLAY), 0, 1)
        val tap = shadowOf(service).lastForegroundNotification.contentIntent
        return shadowOf(tap).savedIntent.opens.also { controller.destroy() }
    }

    @Test fun `the notification opens the television's screen on a television`() {
        televisionMode()
        assertEquals(TvActivity::class.java.name, notificationOpens())
    }

    @Test fun `the notification opens the phone's screen on a phone`() {
        assertEquals(MainActivity::class.java.name, notificationOpens())
    }
}
