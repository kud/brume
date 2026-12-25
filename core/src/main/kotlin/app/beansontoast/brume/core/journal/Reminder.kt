package app.beansontoast.brume.core.journal

import java.time.ZonedDateTime

/** One reminder a day, at a minute of the day. */
object Reminder {
    /** 21:30, until another is chosen. */
    const val DEFAULT = 21 * 60 + 30

    /**
     * The next time the clock shows [minute], strictly after [now], in its own zone. An hour that a
     * clock change skips comes as soon as it can, and one it repeats comes once.
     */
    fun next(now: ZonedDateTime, minute: Int): ZonedDateTime {
        val today = now.toLocalDate().atTime(minute / 60, minute % 60).atZone(now.zone)
        return if (today.isAfter(now)) today else now.toLocalDate().plusDays(1).atTime(minute / 60, minute % 60).atZone(now.zone)
    }
}
