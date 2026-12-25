package app.beansontoast.brume.playback

import android.content.Intent
import android.media.AudioManager
import androidx.test.core.app.ApplicationProvider
import app.beansontoast.brume.BrumeApp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper

/** The service's starts that lead to no sound: each must end cleanly, never stuck and never a crash. */
@RunWith(RobolectricTestRunner::class)
class PlaybackServiceTest {
    private val app = ApplicationProvider.getApplicationContext<BrumeApp>()
    private val player get() = app.graph.player
    private val controller = Robolectric.buildService(PlaybackService::class.java).create()
    private val service = controller.get()

    @After fun tearDown() { controller.destroy() }

    /** The pump is a real thread: wait for it, running what it posts back. */
    private fun until(what: String, condition: () -> Boolean) {
        val end = System.nanoTime() + 10_000_000_000
        while (!condition()) {
            assertTrue("timed out waiting: $what", System.nanoTime() < end)
            ShadowLooper.idleMainLooper()
            Thread.sleep(10)
        }
    }

    @Test fun `play from the notification with an empty mix still shows a notification and plays nothing`() {
        player.ui.value.sounds.forEach(player::remove)
        assertFalse(player.ui.value.hasSound)
        service.onStartCommand(Intent(app, PlaybackService::class.java).setAction(PlaybackService.ACTION_PLAY), 0, 1)
        assertFalse(player.ui.value.playing)
        assertNotNull("startForeground was never called", shadowOf(service).lastForegroundNotification)
        assertTrue("the service must not stay in the foreground", shadowOf(service).isForegroundStopped)
    }

    @Test fun `a start refused by audio focus stops in silence and says why`() {
        shadowOf(app.getSystemService(AudioManager::class.java)).setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        player.play()
        assertTrue(player.ui.value.playing)
        service.onStartCommand(Intent(app, PlaybackService::class.java), 0, 1)
        until("the refused start to stop") { !player.ui.value.playing }
        assertEquals(Status.FOCUS, player.ui.value.status)
        assertTrue("nothing may sound", player.engine.playedFrames <= 1)
    }
}
