package app.beansontoast.brume.reminder

import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import app.beansontoast.brume.BrumeApp
import app.beansontoast.brume.core.journal.CheckIn
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
class JournalReminderTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val graph = (app as BrumeApp).graph
    private val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
    private val notices = shadowOf(app.getSystemService(NotificationManager::class.java))

    private fun ring() {
        ReminderReceiver().onReceive(app, Intent(ReminderReceiver.RING))
        repeat(50) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(10) }
    }

    @Test fun `off, nothing is set and nothing shows`() {
        JournalReminder.schedule(app)
        assertNull(alarms.peekNextScheduledAlarm())
        ring()
        assertEquals(0, notices.size())
    }

    @Test fun `on, one is set for its hour, and turning it off takes it away`() {
        graph.settings.reminder = true; graph.settings.reminderAt = 21 * 60
        val now = ZonedDateTime.now().withHour(12)
        JournalReminder.schedule(app, now)
        assertEquals(now.toLocalDate().atTime(21, 0).atZone(now.zone).toInstant().toEpochMilli(), alarms.peekNextScheduledAlarm()!!.triggerAtMs)
        graph.settings.reminder = false
        JournalReminder.schedule(app)
        assertNull(alarms.peekNextScheduledAlarm())
    }

    @Test fun `it says so silently, only its name on a locked screen, and sets the next one`() {
        graph.settings.reminder = true
        ring()
        val n = notices.getNotification(JournalReminder.ID)
        assertNotNull(n)
        assertEquals(Notification.VISIBILITY_PRIVATE, n.visibility)
        assertNull(n.publicVersion.extras.getCharSequence(Notification.EXTRA_TEXT))
        val channel = app.getSystemService(NotificationManager::class.java).getNotificationChannel(n.channelId)
        assertEquals(NotificationManager.IMPORTANCE_LOW, channel.importance)
        assertNotNull(alarms.peekNextScheduledAlarm())
    }

    @Test fun `a day already noted is left in peace`() {
        graph.settings.reminder = true
        runBlocking { graph.journal.save(CheckIn(LocalDate.now().toString(), 1, 1)) }
        ring()
        assertEquals(0, notices.size())
    }

    @Test fun `after a restart it is set again, and shows nothing by itself`() {
        graph.settings.reminder = true
        ReminderReceiver().onReceive(app, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertTrue(alarms.scheduledAlarms.size == 1 && notices.size() == 0)
    }
}
