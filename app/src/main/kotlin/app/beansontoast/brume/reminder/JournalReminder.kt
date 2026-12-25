package app.beansontoast.brume.reminder

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.beansontoast.brume.BrumeApp
import app.beansontoast.brume.R
import app.beansontoast.brume.core.journal.Reminder
import app.beansontoast.brume.ui.MainActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * One silent notification a day for the journal, off until it is asked for. An alarm the system may
 * move by a few minutes, set again each time it rings, after a restart and when the clock changes.
 * Nothing on a day already noted. A locked screen shows only Brume's name.
 */
object JournalReminder {
    private const val CHANNEL = "journal"
    internal const val ID = 2
    const val OPEN = "app.beansontoast.brume.OPEN_JOURNAL"

    /** Sets the next one, or none when it is off. */
    fun schedule(context: Context, now: ZonedDateTime = ZonedDateTime.now()) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val settings = (context.applicationContext as BrumeApp).graph.settings
        val ring = PendingIntent.getBroadcast(context, 0, Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.RING), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if (!settings.reminder) return alarms.cancel(ring)
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, Reminder.next(now, settings.reminderAt).toInstant().toEpochMilli(), ring)
    }

    internal fun show(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) return
        manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.reminder_title), NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(context, 1, Intent(context, MainActivity::class.java).setAction(OPEN), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        fun built(text: String?) = Notification.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_journal).setContentTitle(context.getString(R.string.app_name))
            .setContentIntent(open).setAutoCancel(true).apply { if (text != null) setContentText(text) }
        manager.notify(ID, built(context.getString(R.string.reminder_words)).setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(built(null).build()).build())
    }

    fun clear(context: Context) = context.getSystemService(NotificationManager::class.java).cancel(ID)
}

/** The alarm, and what makes it need setting again: a restart, an update, a clock or a zone that changed. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        JournalReminder.schedule(context)
        if (intent.action != RING) return
        val graph = (context.applicationContext as BrumeApp).graph
        if (!graph.settings.reminder) return
        val pending = goAsync()
        graph.scope.launch {
            try {
                val today = LocalDate.now().toString()
                if (graph.journal.checkIns.first().none { it.day == today }) JournalReminder.show(context)
            } finally { pending?.finish() }
        }
    }

    companion object { const val RING = "app.beansontoast.brume.REMIND" }
}
