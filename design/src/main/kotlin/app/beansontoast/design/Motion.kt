package app.beansontoast.design

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow

/*
 * Brume's one motion spec (Iris, 2026-11-01, from Erwann on dev.21: « extrêmement douce… smooth…
 * pas trop flashy… je veux pas des jumping de layout »). Written out in docs/motion.md.
 *  - Smooth but quick (Erwann, 2026-11-01: « smooth mais rapide. Là c'est lent »): anything a tap
 *    starts is done within about 340 ms. One curve ([Ease]): a fast start and a long soft landing,
 *    never past the target. No spring, no overshoot, nothing bounces.
 *  - Three lengths: [QUICK] for a word or a mark changing, [CALM] for content swapping or a row
 *    growing, [SLOW] only for ambient things nobody waited on (a title card leaving, a drift);
 *    never for an answer to a tap. The breathing orb keeps the breath's own timing.
 *  - Navigation glides like vellum sheets ([push]): opening a screen glides softly in from the
 *    right with subtle depth and opacity while the outgoing screen breathes softly left; going back
 *    mirrors it. Sessions enter with a calm upward bloom ([immerse]), and multi-step flows step
 *    horizontally ([step]).
 *  - Space is reserved: a state that comes and goes keeps its room, so nothing around it moves.
 *    Where room really has to change (the mini player joining the bar), it grows over [CALM].
 *  - Ticking numbers use tabular figures ([tabular]), so their width never wobbles.
 *  - Reduced motion: opacity only, resting on the final state; sizes snap, nothing travels.
 */
object Motion {
    /** Material's standard curve: moves at once, lands softly, never past the target. */
    val Ease = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** Decelerate-heavy, for a screen gliding in: most of the way in the first third, then a soft landing. */
    val Glide = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

    const val QUICK = 180
    const val CALM = 280
    const val SLOW = 900

    fun <T> tween(ms: Int = CALM): FiniteAnimationSpec<T> = androidx.compose.animation.core.tween(ms, easing = Ease)

    /** A size or a place: eased, or snapped with reduced motion (opacity is the only thing that moves then). */
    fun <T> travel(reduced: Boolean, ms: Int = CALM): FiniteAnimationSpec<T> = if (reduced) snap() else tween(ms)

    /** A screen pushed or popped: long enough to follow, short enough not to wait on. */
    const val PUSH = 340

    private fun <T> glide(ms: Int = PUSH): FiniteAnimationSpec<T> = androidx.compose.animation.core.tween(ms, easing = Glide)

    /**
     * Opening a screen ([forward]) glides it softly in from the right like a sheet of vellum over
     * the outgoing screen, which eases gently left with subtle depth; going back mirrors it cleanly.
     * Eased, never a spring. With reduced motion it is a cross-fade: nothing travels.
     */
    fun push(reduced: Boolean, forward: Boolean): ContentTransform = when {
        reduced -> crossfade(CALM)
        forward -> (
            (slideInHorizontally(glide(PUSH)) { it / 3 } +
                fadeIn(tween(260)) +
                scaleIn(glide(PUSH), initialScale = 0.985f)) togetherWith
            (slideOutHorizontally(glide(PUSH)) { -it / 6 } +
                fadeOut(tween(220)) +
                scaleOut(glide(PUSH), targetScale = 0.975f))
        ).apply { targetContentZIndex = 1f }
        else -> (
            (slideInHorizontally(glide(PUSH)) { -it / 6 } +
                fadeIn(tween(260)) +
                scaleIn(glide(PUSH), initialScale = 0.975f)) togetherWith
            (slideOutHorizontally(glide(PUSH)) { it / 3 } +
                fadeOut(tween(220)) +
                scaleOut(glide(PUSH), targetScale = 0.985f))
        ).apply { targetContentZIndex = -1f }
    }

    /**
     * Entering a full-screen ritual (Breath, Meditation, Prelude): the session rises gently into
     * place as Home exhales softly behind it; leaving mirrors it with a calm settle back to Home.
     */
    fun immerse(reduced: Boolean, entering: Boolean): ContentTransform = when {
        reduced -> crossfade(CALM)
        entering -> (
            (fadeIn(tween(380)) +
                slideInVertically(glide(380)) { it / 16 } +
                scaleIn(glide(380), initialScale = 0.965f)) togetherWith
            (fadeOut(tween(260)) +
                scaleOut(glide(340), targetScale = 1.02f))
        ).apply { targetContentZIndex = 1f }
        else -> (
            (fadeIn(tween(340)) +
                scaleIn(glide(380), initialScale = 1.015f)) togetherWith
            (fadeOut(tween(280)) +
                slideOutVertically(glide(340)) { it / 18 } +
                scaleOut(glide(340), targetScale = 0.97f))
        ).apply { targetContentZIndex = -1f }
    }

    /** Stepping forward or back inside a multi-step flow (Onboarding, Mon acouphène). */
    fun step(reduced: Boolean, forward: Boolean): ContentTransform = when {
        reduced -> crossfade(CALM)
        forward -> (slideInHorizontally(glide(CALM)) { it / 7 } + fadeIn(tween(240))) togetherWith
            (slideOutHorizontally(glide(CALM)) { -it / 9 } + fadeOut(tween(180)))
        else -> (slideInHorizontally(glide(CALM)) { -it / 7 } + fadeIn(tween(240))) togetherWith
            (slideOutHorizontally(glide(CALM)) { it / 9 } + fadeOut(tween(180)))
    }

    /**
     * Gentle handoff for container-transform and hero-element stories (Launch -> Home,
     * Home <-> Sanctuary, Card <-> Detail, Setup <-> Session): the origin screen stays visible
     * and gently recedes behind the expanding card on open, then returns from behind as the
     * screen folds back into its origin element on close.
     */
    fun story(reduced: Boolean, ms: Int = 380, opening: Boolean = true): ContentTransform = when {
        reduced -> crossfade(CALM)
        opening -> (
            fadeIn(tween(ms)) togetherWith
                (fadeOut(tween(ms)) + scaleOut(tween(ms), targetScale = 0.96f))
            ).apply { targetContentZIndex = 1f }
        else -> (
            (fadeIn(tween(ms)) + scaleIn(tween(ms), initialScale = 0.96f)) togetherWith
                fadeOut(tween(ms))
            ).apply { targetContentZIndex = -1f }
    }

    /** A cross-fade, the same with reduced motion: it is opacity alone. */
    fun crossfade(ms: Int = CALM): ContentTransform = fadeIn(tween(ms)) togetherWith fadeOut(tween(ms))

    /** Something that has to take room arriving: it grows and fades in; with reduced motion it only fades. */
    fun enter(reduced: Boolean): EnterTransition =
        if (reduced) fadeIn(tween(CALM)) else fadeIn(tween(CALM)) + expandVertically(tween(CALM), expandFrom = Alignment.Top)

    fun exit(reduced: Boolean): ExitTransition =
        if (reduced) fadeOut(tween(CALM)) else fadeOut(tween(CALM)) + shrinkVertically(tween(CALM), shrinkTowards = Alignment.Top)
}

/** For AnimatedContent: every change is a calm cross-fade, the old and the new in the same place. */
fun <S> AnimatedContentTransitionScope<S>.calmCrossfade(ms: Int = Motion.CALM): ContentTransform = Motion.crossfade(ms)

/** A column or box whose height follows its content smoothly (snapped with reduced motion). */
@Composable
fun Modifier.calmSize(): Modifier = animateContentSize(Motion.travel(LocalReducedMotion.current))

/** Opacity eased towards [shown]: for a reserved place whose content comes and goes. */
@Composable
fun calmAlpha(shown: Boolean, ms: Int = Motion.CALM): Float =
    animateFloatAsState(if (shown) 1f else 0f, Motion.tween(ms), label = "calmAlpha").value

/**
 * A word that is chosen or not, told by weight (and size): both looks are laid out on top of each
 * other and cross-faded, so the box never changes width and nothing beside it moves. TalkBack reads it once.
 */
@Composable
fun WeightSwap(
    text: String,
    on: Boolean,
    onStyle: TextStyle,
    offStyle: TextStyle = onStyle,
    onColor: Color = Color.Unspecified,
    offColor: Color = onColor,
    onWeight: FontWeight = FontWeight.SemiBold,
    offWeight: FontWeight = FontWeight.Normal,
    modifier: Modifier = Modifier,
    align: Alignment = Alignment.Center,
    textAlign: TextAlign? = null,
) {
    val a by animateFloatAsState(if (on) 1f else 0f, Motion.tween(Motion.QUICK), label = "weight")
    Box(modifier, contentAlignment = align) {
        Text(text, style = onStyle, color = onColor, fontWeight = onWeight, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = textAlign, modifier = Modifier.alpha(a))
        Text(text, style = offStyle, color = offColor, fontWeight = offWeight, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = textAlign, modifier = Modifier.alpha(1f - a).clearAndSetSemantics { })
    }
}
