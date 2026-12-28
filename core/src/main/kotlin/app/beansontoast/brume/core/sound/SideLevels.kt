package app.beansontoast.brume.core.sound

/**
 * Music and bells play on tracks of their own, added to the sounds outside [SoundEngine]. The device
 * sets the loudness (see [LevelRules]), so these are fixed, and leave room for all three at once.
 */
object SideLevels {
    /** Zen music beside full-level sounds: about as loud as one of them. */
    const val MUSIC = 0.5f
    /** A bell at full strength: clear over the sounds, and not above them. */
    const val BELL = 0.25f
}
