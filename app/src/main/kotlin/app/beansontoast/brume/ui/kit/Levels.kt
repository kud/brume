package app.beansontoast.brume.ui.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.beansontoast.design.tabular
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * A value moved by a finger, from where it stands: a touch alone never changes it. The picture
 * follows the finger exactly; what is heard, and where it settles, is the nearest of [steps].
 */
internal class Drag(initial: Float) {
    val shown = Animatable(initial)
    var holding by mutableStateOf(false)
    /** Where the finger has brought it, before any rounding. */
    var raw by mutableFloatStateOf(initial)
}

private fun nearest(value: Float, steps: Int) = (value.coerceIn(0f, 1f) * steps).roundToInt() / steps.toFloat()

@Composable
private fun rememberDrag(value: Float): Drag {
    val drag = remember { Drag(value) }
    // By − and +, TalkBack or « Too loud »: it slides there. Under a finger it is already there.
    LaunchedEffect(value, drag.holding) { if (!drag.holding) drag.shown.ease(value, Pace.RELEASE, false) }
    return drag
}

@Composable
private fun Modifier.dragged(drag: Drag, value: Float, steps: Int, orientation: Orientation, span: () -> Float, source: MutableInteractionSource, onValue: (Float) -> Unit): Modifier {
    val scope = rememberCoroutineScope()
    val now by rememberUpdatedState(value)
    val set by rememberUpdatedState(onValue)
    val state = rememberDraggableState { px ->
        drag.raw = (drag.raw + (if (orientation == Orientation.Vertical) -px else px) / span().coerceAtLeast(1f)).coerceIn(0f, 1f)
        scope.launch { drag.shown.snapTo(drag.raw) }
        nearest(drag.raw, steps).let { if (it != now) set(it) }
    }
    return draggable(state, orientation, interactionSource = source,
        onDragStarted = { drag.raw = now; drag.holding = true }, onDragStopped = { drag.holding = false })
}

/** TalkBack, a keyboard and a switch move it by one step. */
private fun Modifier.adjustable(value: Float, steps: Int, onValue: (Float) -> Unit, name: String, words: String, actions: List<CustomAccessibilityAction> = emptyList()): Modifier =
    onKeyEvent {
        val by = when (it.key) { Key.DirectionRight, Key.Plus -> 1; Key.DirectionLeft, Key.Minus -> -1; else -> 0 }
        if (by != 0 && it.type == KeyEventType.KeyDown) onValue(nearest(value + by / steps.toFloat(), steps))
        by != 0
    }.semantics {
        contentDescription = name; stateDescription = words
        progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f, steps - 1)
        setProgress { target -> onValue(nearest(target, steps)); true }
        if (actions.isNotEmpty()) customActions = actions
    }

private val FADER = 26.dp

/**
 * A sound's level, as its own tile grown tall: the motif at full strength up to the level, faint
 * above, a line between. Up is louder. [lying], it is a band dragged sideways, for pages that scroll.
 * A touch on the name opens the sound's own settings.
 */
@Composable
fun Fader(
    motif: Motif, name: String, level: Float, word: String, onLevel: (Float) -> Unit, onOpen: () -> Unit, modifier: Modifier = Modifier,
    lying: Boolean = false, spoken: String, spokenLevel: String, openLabel: String, actions: List<CustomAccessibilityAction> = emptyList(),
) {
    val t = LocalTokens.current
    val drag = rememberDrag(level)
    val source = remember { MutableInteractionSource() }
    var length by remember { mutableFloatStateOf(1f) }
    Box(modifier.focusRing(source, FADER).clip(RoundedCornerShape(FADER)).onSizeChanged { length = (if (lying) it.width else it.height).toFloat() }
        .drawWithCache {
            val laid = lay(motif, small = false)
            val faint = Paint().apply { alpha = UNFILLED }
            onDrawBehind {
                val at = drag.shown.value
                drawRect(t.ground)
                // One layer at 42 %, so a motif whose parts overlap fades as one picture.
                drawIntoCanvas { c -> c.saveLayer(Rect(Offset.Zero, size), faint); laid.draw(this, t.night); c.restore() }
                val line = 4.dp.toPx(); val edge = 2.dp.toPx()
                if (lying) {
                    val x = size.width * at
                    clipRect(right = x) { laid.draw(this, t.night) }
                    val left = (x - line / 2).coerceIn(0f, size.width - line)
                    drawRect(t.ground, Offset(left - edge, 0f), Size(line + 2 * edge, size.height)); drawRect(t.solid, Offset(left, 0f), Size(line, size.height))
                } else {
                    val y = size.height * (1 - at)
                    clipRect(top = y) { laid.draw(this, t.night) }
                    val top = (y - line / 2).coerceIn(0f, size.height - line)
                    drawRect(t.ground, Offset(0f, top - edge), Size(size.width, line + 2 * edge)); drawRect(t.solid, Offset(0f, top), Size(size.width, line))
                }
            }
        }
        .dragged(drag, level, 20, if (lying) Orientation.Horizontal else Orientation.Vertical, { length }, source, onLevel)
        .adjustable(level, 20, onLevel, spoken, spokenLevel, actions).focusable(interactionSource = source)) {
        val open = remember { MutableInteractionSource() }
        val name1: @Composable (String, Modifier) -> Unit = { text, m ->
            // The plate is 32 dp high; what is touched is 48.
            Box(m.focusRing(open, 16.dp).clickable(open, indication = null, onClickLabel = openLabel, role = Role.Button, onClick = onOpen)
                .semantics { contentDescription = openLabel }.padding(8.dp)) { Plate(text) }
        }
        if (lying) name1("$name, $word", Modifier.align(Alignment.BottomStart))
        else {
            Plate(word, Modifier.align(Alignment.TopStart).padding(8.dp))
            name1(name, Modifier.align(Alignment.BottomStart))
        }
    }
}

/**
 * A track with a thumb, filled from [from] (0 the start, 0.5 the middle). [word] is what TalkBack
 * says of it; the page writes it too.
 */
@Composable
fun Slider(value: Float, onValue: (Float) -> Unit, name: String, word: String, modifier: Modifier = Modifier, steps: Int = 20, from: Float = 0f) {
    val t = LocalTokens.current
    val drag = rememberDrag(value)
    val source = remember { MutableInteractionSource() }
    var length by remember { mutableFloatStateOf(1f) }
    Box(modifier.fillMaxWidth().height(48.dp).focusRing(source, 12.dp).onSizeChanged { length = it.width.toFloat() }
        .drawBehind {
            val at = drag.shown.value * size.width; val start = from * size.width; val mid = size.height / 2
            val h = 12.dp.toPx(); val r = CornerRadius(6.dp.toPx()); val w = 1.5.dp.toPx()
            drawRoundRect(t.line, Offset(w / 2, mid - h / 2 + w / 2), Size(size.width - w, h - w), r, Stroke(w))
            if (from > 0f) drawRect(t.line, Offset(start - 1.dp.toPx(), mid - 12.dp.toPx()), Size(2.dp.toPx(), 24.dp.toPx()))
            drawRoundRect(t.solid, Offset(minOf(at, start), mid - h / 2), Size(kotlin.math.abs(at - start), h), r)
            val tw = 14.dp.toPx(); val th = 28.dp.toPx(); val g = 3.dp.toPx()
            val x = (at - tw / 2).coerceIn(0f, size.width - tw)
            drawRoundRect(t.ground, Offset(x - g, mid - th / 2 - g), Size(tw + 2 * g, th + 2 * g), CornerRadius(7.dp.toPx() + g))
            drawRoundRect(t.solid, Offset(x, mid - th / 2), Size(tw, th), CornerRadius(7.dp.toPx()))
        }
        .dragged(drag, value, steps, Orientation.Horizontal, { length }, source, onValue)
        .adjustable(value, steps, onValue, name, word).focusable(interactionSource = source))
}

/** [Slider] with its name and value written above it, and what its ends mean below. */
@Composable
fun NamedSlider(name: String, word: String, value: Float, onValue: (Float) -> Unit, modifier: Modifier = Modifier, steps: Int = 20, from: Float = 0f, ends: Pair<String, String>? = null, spoken: String = name) {
    Column(modifier.fillMaxWidth()) {
        Between(name, word)
        Slider(value, onValue, spoken, word, steps = steps, from = from)
        if (ends != null) Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            val muted = LocalTokens.current.muted
            Text(ends.first, style = Type.small, color = muted); Text(ends.second, style = Type.small, color = muted)
        }
    }
}

/** A heading and what it stands at, on one line. */
@Composable
fun Between(name: String, word: String, style: TextStyle = Type.heading) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Text(name, Modifier.weight(1f), style = style)
    Text(word, style = Type.row.tabular())
}

/** « − » and « + »: 56 dp, and they repeat while held, a little faster as it goes. */
@Composable
fun StepButton(glyph: Glyph, label: String, onStep: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val t = LocalTokens.current
    val source = remember { MutableInteractionSource() }
    val held by source.collectIsPressedAsState()
    val step by rememberUpdatedState(onStep)
    // The click makes the first step on letting go; held past half a second, the steps come by themselves.
    var repeated by remember { mutableStateOf(false) }
    LaunchedEffect(held) {
        if (!held) return@LaunchedEffect
        repeated = false
        delay(500)
        var pause = 160L
        while (true) { repeated = true; step(); delay(pause); pause = (pause * 9 / 10).coerceAtLeast(60) }
    }
    val shape = RoundedCornerShape(18.dp)
    Box(modifier.size(56.dp).pressed(source).focusRing(source, 18.dp).clip(shape)
        .then(if (enabled) Modifier.border(2.dp, t.text, shape) else Modifier.dashed(t.line, 2.dp, 18.dp))
        .clickable(source, indication = null, enabled = enabled, role = Role.Button) { if (!repeated) step(); repeated = false }
        .semantics { contentDescription = label }, contentAlignment = Alignment.Center) { Icon(glyph, color = if (enabled) t.text else t.muted) }
}

/** A value between its two steps; at large text, above them, so it is never cut. */
@Composable
fun Stepper(value: String, down: String, up: String, onStep: (Boolean) -> Unit, modifier: Modifier = Modifier, canDown: Boolean = true, canUp: Boolean = true) {
    val figure: @Composable (Modifier) -> Unit = { m -> Text(value, m, style = capped(Type.value, TITLE_CAP).tabular(), textAlign = TextAlign.Center) }
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        val stacked = bigText()
        if (stacked) figure(Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
            StepButton(Glyph.MINUS, down, { onStep(false) }, enabled = canDown)
            if (!stacked) figure(Modifier.weight(1f))
            StepButton(Glyph.PLUS, up, { onStep(true) }, enabled = canUp)
        }
    }
}
