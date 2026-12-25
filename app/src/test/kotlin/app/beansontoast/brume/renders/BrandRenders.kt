package app.beansontoast.brume.renders

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import androidx.test.core.app.ApplicationProvider
import app.beansontoast.brume.R
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs
import kotlin.math.pow

/**
 * The launcher icon, its themed layer and the splash.
 * `BRUME_RENDERS=<dir> ./gradlew :app:testDebugUnitTest --tests '*BrandRenders*'`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h780dp-xxhdpi")
class BrandRenders {
    private val out get() = File(System.getenv("BRUME_RENDERS")!!)

    @Before fun only() = assumeTrue(System.getenv("BRUME_RENDERS") != null)

    /** [px] is the visible icon; the 108 layer overhangs it by 18 on each side, as on a launcher. */
    private fun icon(px: Int, mask: String, mono: Boolean): Bitmap {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.clipPath(maskPath(px.toFloat(), mask))
        val off = px * 18 / 72
        fun layer(id: Int, tint: Int? = null) = ctx.getDrawable(id)!!.apply {
            setBounds(-off, -off, px + off, px + off); tint?.let { colorFilter = PorterDuffColorFilter(it, PorterDuff.Mode.SRC_IN) }
        }.draw(c)
        if (mono) { c.drawColor(0xFFD5E3F2.toInt()); layer(R.drawable.ic_launcher_monochrome, 0xFF1B2B3A.toInt()) }
        else { layer(R.drawable.ic_launcher_background); layer(R.drawable.ic_launcher_foreground) }
        return bmp
    }

    private fun maskPath(s: Float, mask: String) = Path().apply {
        if (mask == "circle") addCircle(s / 2, s / 2, s / 2, Path.Direction.CW)
        else { // squircle: a superellipse, n = 4
            for (i in 0..360) {
                val a = Math.toRadians(i.toDouble()); val cs = kotlin.math.cos(a); val sn = kotlin.math.sin(a)
                val x = s / 2 + s / 2 * Math.signum(cs) * abs(cs).pow(0.5); val y = s / 2 + s / 2 * Math.signum(sn) * abs(sn).pow(0.5)
                if (i == 0) moveTo(x.toFloat(), y.toFloat()) else lineTo(x.toFloat(), y.toFloat())
            }
            close()
        }
    }

    @Test fun icons() {
        for (dp in listOf(48, 24)) for (scale in listOf(1, 3)) {
            val px = dp * scale
            for (mask in listOf("circle", "squircle")) writePng(icon(px, mask, false), File(out, "icon/icon-$dp-dp-x$scale-$mask.png"))
            writePng(icon(px, "circle", true), File(out, "icon/icon-$dp-dp-x$scale-mono.png"))
        }
        writePng(icon(432, "squircle", false), File(out, "icon/icon-large-squircle.png"))
        writePng(icon(432, "circle", true), File(out, "icon/icon-large-mono.png"))
    }

    /** The splash as the theme declares it: the emblem on its ground, 288 dp seen through a 192 dp circle, as the platform sizes it. */
    private fun splash(night: Boolean) {
        RuntimeEnvironment.setQualifiers(if (night) "+night" else "+notnight")
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val w = 1080; val h = 2340; val icon = 288 * 3; val shown = 192 * 3f
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(ctx.getColor(R.color.splash_ground))
        c.clipPath(Path().apply { addCircle(w / 2f, h / 2f, shown / 2, Path.Direction.CW) })
        ctx.getDrawable(R.drawable.ic_launcher_foreground)!!.apply { setBounds((w - icon) / 2, (h - icon) / 2, (w + icon) / 2, (h + icon) / 2) }.draw(c)
        writePng(bmp, File(out, "icon/splash-${if (night) "night" else "day"}.png"))
    }
    @Test fun splashDay() = splash(false)
    @Test fun splashNight() = splash(true)
}
