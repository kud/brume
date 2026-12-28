package app.beansontoast.brume.core.sound

/**
 * On a television Brume plays at full level and the television or its soundbar sets the loudness
 * (Erwann, 2026-12-28), so nothing here is stored. Music and bells play on tracks of their own,
 * added to the sounds outside [SoundEngine]: their gains leave room for all three at once.
 */
object TvLevels {
    /** Every sound, whatever level was stored: the top [LevelRules] allows. */
    const val SOUND = 1f
    /** Zen music beside full-level sounds: about as loud as one of them. */
    const val MUSIC = 0.5f
    /** A bell at full strength: clear over the sounds, and not above them. */
    const val BELL = 0.25f
}
