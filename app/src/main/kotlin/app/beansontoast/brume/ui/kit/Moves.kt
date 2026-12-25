package app.beansontoast.brume.ui.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.beansontoast.design.LocalReducedMotion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Reduced motion sets the animator scale to 0, which would cut every change dead: a plain fade keeps its own clock. */
private object OwnClock : MotionDurationScale { override val scaleFactor = 1f }

/** Eases to [target] over [ms], or over the one short fade reduced motion keeps. Always from where it is. */
internal suspend fun Animatable<Float, AnimationVector1D>.ease(target: Float, ms: Int, reduced: Boolean) {
    if (value == target && !isRunning) return
    if (reduced) withContext(OwnClock) { animateTo(target, tween(Pace.REDUCED, easing = Pace.Curve)) }
    else animateTo(target, tween(ms, easing = Pace.Curve))
}

/** An opacity (or any amount told by opacity) following [target]; a new target takes over from the current value. */
@Composable
fun eased(target: Float, ms: Int): State<Float> {
    val at = remember { Animatable(target) }
    val reduced = LocalReducedMotion.current
    LaunchedEffect(target) { at.ease(target, ms, reduced) }
    return at.asState()
}

/** A place or a size following [target]; with reduced motion it is simply there. */
@Composable
fun travelled(target: Float, ms: Int): State<Float> {
    val at = remember { Animatable(target) }
    val reduced = LocalReducedMotion.current
    LaunchedEffect(target) { if (reduced) at.snapTo(target) else at.ease(target, ms, false) }
    return at.asState()
}

/** Held, a control shrinks a little; let go, it comes back from where it was. Nothing with reduced motion. */
@Composable
fun Modifier.pressed(source: InteractionSource): Modifier {
    val held by source.collectIsPressedAsState()
    val scale by travelled(if (held && !LocalReducedMotion.current) 0.97f else 1f, if (held) Pace.PRESS else Pace.RELEASE)
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

/** A ring [gap] outside this box, [width] thick, following its [radius]. */
internal fun DrawScope.ring(color: Color, gap: Dp, width: Dp, radius: Dp, alpha: Float = 1f) {
    if (alpha == 0f) return
    val out = (gap + width / 2).toPx()
    drawRoundRect(color, Offset(-out, -out), Size(size.width + 2 * out, size.height + 2 * out),
        CornerRadius(radius.toPx() + out), Stroke(width.toPx()), alpha)
}

/** The keyboard's or a switch's place: a ring on every control, outside it so it never hides its state. */
@Composable
fun Modifier.focusRing(source: InteractionSource, radius: Dp): Modifier {
    val focused by source.collectIsFocusedAsState()
    val color = LocalTokens.current.focus
    return drawBehind { if (focused) ring(color, 3.dp, 4.dp, radius) }
}

/** From 0, when a page starts from a part of the last one, to 1, when it has taken its place. Always 1 for a page that simply came in. */
val LocalArrival = staticCompositionLocalOf<State<Float>> { mutableFloatStateOf(1f) }

/** How far a back gesture has gone, 0 to 1. Let go, [Pages] takes over from here. */
class BackDrag { var at by mutableFloatStateOf(0f) }

/**
 * One page at a time. The page on screen fades out from wherever it is, then the new one fades in,
 * sliding [Pace.PAGE_SLIDE] dp from the side it lies on ([from]: 1 right, -1 left). Two texts never
 * overlap, and the newest [target] always wins. Each page keeps its state while it is away.
 * [back] is a back gesture under way: the page follows the finger, and leaves from where the finger left it.
 */
@Composable
fun <K : Any> Pages(target: K, from: (K, K) -> Int, modifier: Modifier = Modifier, back: BackDrag? = null, grows: (K, K) -> Boolean = { _, _ -> false }, page: @Composable (K) -> Unit) {
    var shown by remember { mutableStateOf(target) }
    val alpha = remember { Animatable(1f) }
    val slide = remember { Animatable(0f) }
    val arrival = remember { Animatable(1f) }
    val reduced = LocalReducedMotion.current
    val holder = rememberSaveableStateHolder()
    LaunchedEffect(target) {
        if (shown != target && !reduced && grows(shown, target)) {
            // Nothing leaves: what was touched is already the new page, and it grows from there.
            slide.snapTo(0f); alpha.snapTo(1f); arrival.snapTo(0f)
            shown = target
            arrival.ease(1f, Pace.GROW, false)
            return@LaunchedEffect
        }
        if (shown != target) {
            // Already on its way out, it only takes what is left.
            alpha.ease(0f, (Pace.PAGE_OUT * alpha.value).toInt(), reduced)
            slide.snapTo(if (reduced) 0f else from(shown, target).toFloat())
            shown = target
            arrival.snapTo(1f)
            back?.at = 0f
        }
        coroutineScope {
            launch { alpha.ease(1f, Pace.PAGE_IN, reduced) }
            launch { slide.ease(0f, Pace.PAGE_IN, reduced) }
        }
    }
    Box(modifier.graphicsLayer {
        val b = back?.at ?: 0f
        this.alpha = alpha.value * (1f - 0.5f * b)
        translationX = (slide.value + b) * Pace.PAGE_SLIDE.dp.toPx()
    }) { CompositionLocalProvider(LocalArrival provides arrival.asState()) { holder.SaveableStateProvider(shown.toString()) { page(shown) } } }
}
