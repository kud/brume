package app.beansontoast.brume.launch

import app.beansontoast.brume.ui.launch.IntroKind
import app.beansontoast.brume.ui.launch.LaunchCounter
import app.beansontoast.brume.ui.launch.LaunchIntro
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which launch gets the title card's full hold, the short one, or none. */
class LaunchKindTest {
    @Test fun firstActivityOfAProcessIsColdThenWarmAndRecreatedIsNone() {
        val c = LaunchCounter()
        assertEquals(IntroKind.COLD, c.kindFor(restored = false))
        assertEquals(IntroKind.WARM, c.kindFor(restored = false))
        assertEquals(IntroKind.NONE, c.kindFor(restored = true))
    }

    @Test fun launchIntroIsActiveFromFrameOneUntilFinished() {
        val cold = LaunchIntro(IntroKind.COLD)
        assertTrue(cold.active)
        cold.finish()
        assertFalse(cold.active)

        val warm = LaunchIntro(IntroKind.WARM)
        assertTrue(warm.active)
        warm.finish()
        assertFalse(warm.active)

        val none = LaunchIntro(IntroKind.NONE)
        assertFalse(none.active)
    }
}
