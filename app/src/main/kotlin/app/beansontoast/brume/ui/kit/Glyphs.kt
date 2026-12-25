package app.beansontoast.brume.ui.kit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The icons: a 24 grid, a 2.2 line with round ends, or a filled shape when [stroke] is null. [size] is where each is at home. */
enum class Glyph(val d: String, val stroke: Float?, val size: Int) {
    SOUNDS("M4 15v-6M9.3 19V5M14.7 16V8M20 14v-4", 2.2f, 24),
    BREATH("M3 19a9 9 0 0 1 18 0M7.5 19a4.5 4.5 0 0 1 9 0", 2.2f, 24),
    JOURNAL("M5 4h14v16H5zM9 9h6M9 13h6", 2.2f, 24),
    SETTINGS("M4 8h9M17 8h3M4 16h3M11 16h9M12.8 8a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0 -4.4 0M6.8 16a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0 -4.4 0", 2.2f, 24),
    OPEN("M9 5l7 7-7 7", 2.2f, 18),
    BACK("M15 4l-8 8 8 8", 2.2f, 26),
    PLUS("M12 5v14M5 12h14", 2.2f, 22),
    MINUS("M5 12h14", 2.2f, 22),
    CHECK("M5 13l5 5 9-11", 3.4f, 18),
    CLOCK("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0M12 7v5l3 2", 2.2f, 20),
    PHONE("M6 3h4l2 5-2.5 2a12 12 0 0 0 4.5 4.5L16 12l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 4 5a2 2 0 0 1 2-2z", 2.2f, 22),
    MORE("M9.8 5a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0 -4.4 0M9.8 12a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0 -4.4 0M9.8 19a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0 -4.4 0", null, 24),
    PAUSE("M5.6 2.7h2.8a1.6 1.6 0 0 1 1.6 1.6v15.4a1.6 1.6 0 0 1 -1.6 1.6h-2.8a1.6 1.6 0 0 1 -1.6 -1.6v-15.4a1.6 1.6 0 0 1 1.6 -1.6zM15.6 2.7h2.8a1.6 1.6 0 0 1 1.6 1.6v15.4a1.6 1.6 0 0 1 -1.6 1.6h-2.8a1.6 1.6 0 0 1 -1.6 -1.6v-15.4a1.6 1.6 0 0 1 1.6 -1.6z", null, 18),
    PLAY("M6.5 3.5v17a1.1 1.1 0 0 0 1.7.9l13.7-8.5a1.1 1.1 0 0 0 0-1.8L8.2 2.6A1.1 1.1 0 0 0 6.5 3.5z", null, 22),
    LOUD("M3 9.5h3.5L12 5v14l-5.5-4.5H3zM16 9.5l5 5M21 9.5l-5 5", 2.2f, 24);

    val path: Path by lazy(LazyThreadSafetyMode.NONE) { PathParser().parsePathString(d).toPath() }
}

/** [glyph], always beside a word or on a control that says its own name: nothing here speaks. */
@Composable
fun Icon(glyph: Glyph, modifier: Modifier = Modifier, size: Dp = glyph.size.dp, color: Color = LocalContentColor.current) {
    Canvas(modifier.size(size)) {
        val unit = this.size.width / 24f
        withTransform({ scale(unit, unit, Offset.Zero) }) {
            drawPath(glyph.path, color, style = glyph.stroke?.let { Stroke(it, cap = StrokeCap.Round, join = StrokeJoin.Round) } ?: Fill)
        }
    }
}
