package app.beansontoast.brume.renders

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import androidx.test.core.app.ApplicationProvider
import app.beansontoast.brume.R
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The splash as the theme declares it (Theme.Brume.Starting): `ic_launcher_foreground` on
 * `splash_ground`. Drawn by hand at the platform's sizes (288 dp, shown through a 192 dp circle),
 * since no system draws a splash here. Renders branch only.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SplashRenders {
    private fun splash(name: String) {
        assumeTrue(System.getenv("BRUME_RENDERS") != null)
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val bmp = Bitmap.createBitmap(720, 1560, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(ctx.getColor(R.color.splash_ground))
        c.clipPath(Path().apply { addCircle(360f, 780f, 192f, Path.Direction.CW) })
        ctx.getDrawable(R.drawable.ic_launcher_foreground)!!.apply { setBounds(360 - 288, 780 - 288, 360 + 288, 780 + 288) }.draw(c)
        writePng(bmp, File(System.getenv("BRUME_RENDERS")!!, "icon/shipping-splash-$name.png"))
    }
    @Test @Config(qualifiers = "notnight-xhdpi") fun day() = splash("day")
    @Test @Config(qualifiers = "night-xhdpi") fun night() = splash("night")
}
