package app.beansontoast.brume.ui

import android.graphics.drawable.Icon
import androidx.annotation.DrawableRes
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import app.beansontoast.brume.R
import app.beansontoast.brume.reminder.JournalReminder

/** What Brume can be opened for, besides being opened. */
enum class Asked(val action: String) {
    JOURNAL(JournalReminder.OPEN), SLEEP("app.beansontoast.brume.SLEEP"), SETTLE("app.beansontoast.brume.SETTLE");

    companion object { fun of(intent: Intent?): Asked? = entries.firstOrNull { it.action == intent?.action } }
}

/**
 * A long touch on Brume's icon: start Sleep, or Settle, without going through the app. They are set
 * at each opening, so their names follow the language.
 */
object Shortcuts {
    fun offer(context: Context) {
        val manager = context.getSystemService(ShortcutManager::class.java) ?: return
        fun one(asked: Asked, @StringRes title: Int, @StringRes long: Int, @DrawableRes icon: Int) = ShortcutInfo.Builder(context, asked.name)
            .setShortLabel(context.getString(title)).setLongLabel(context.getString(long)).setIcon(Icon.createWithResource(context, icon))
            .setIntent(Intent(context, MainActivity::class.java).setAction(asked.action).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)).build()
        // Android may refuse for a while an app that asks often: the old ones then stay.
        runCatching { manager.dynamicShortcuts = listOf(one(Asked.SLEEP, R.string.scene_sleep, R.string.shortcut_sleep, R.drawable.shortcut_sleep), one(Asked.SETTLE, R.string.scene_settle, R.string.shortcut_settle, R.drawable.shortcut_settle)) }
    }
}
