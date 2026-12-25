package app.beansontoast.brume.core.sound

import java.time.LocalTime

/** The lengths a sound can be given, and the hour it can stop at. */
object SleepTimer {
    const val DAY = 24 * 60
    const val STEP = 5
    const val SHORTEST = 5
    const val LONGEST = 12 * 60
    /** 07:00, until another is chosen. */
    const val MORNING = 7 * 60
    val CHOICES = listOf(10, 20, 30, 45, 60, 90, 120, 180)

    /** How long the end can take to fade, in minutes. Five until another is chosen. */
    val FADES = listOf(1, 2, 5, 10, 15, 20)
    const val FADE = 5

    /** Minutes from [now] to the next time the clock shows [until]; a whole day when it is that minute now. */
    fun minutesTo(until: Int, now: LocalTime): Int = Math.floorMod(until - (now.hour * 60 + now.minute) - 1, DAY) + 1

    /** Five minutes more or less, on a multiple of five. */
    fun step(minutes: Int, up: Boolean): Int =
        (if (up) (minutes / STEP + 1) * STEP else (minutes - 1) / STEP * STEP).coerceIn(SHORTEST, LONGEST)
}
