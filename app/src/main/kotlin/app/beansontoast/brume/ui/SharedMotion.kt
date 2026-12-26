package app.beansontoast.brume.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import app.beansontoast.design.Motion

/*
 * Spatial storytelling across Brume's screens (mobile & Google TV):
 *  - Launch -> Home: emblem, wordmark, and sleeping cat fly physically into Home's header & horizon,
 *    while Home's sanctuary cards cascade softly up from the mist.
 *  - Home <-> Sanctuary: the tapped card expands smoothly without inner text reflow while its
 *    engraved medallion and optically scaled serif title glide straight into the top bar.
 *  - Setup <-> Session: BreathOrb and RestingOrb bloom continuously from preview to full screen.
 *  - TV Home <-> OLED Night Screen: the sleeping cat and clock glide softly to centre-black.
 *
 * Provided through [LocalSharedNav] so standalone renders and unit tests remain 100% decoupled.
 */

@OptIn(ExperimentalSharedTransitionApi::class)
data class SharedNav(
    val transition: SharedTransitionScope,
    val visibility: AnimatedVisibilityScope,
    val reduced: Boolean,
)

val LocalSharedNav = compositionLocalOf<SharedNav?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun isSharedTransitionActive(): Boolean = LocalSharedNav.current?.transition?.isTransitionActive == true

/** Shared motion duration for hero element flights & container transforms. */
internal const val STORY_MS = 380

/** Exponential-out curve: brisk departure, velvety zero-jitter landing, never overshoots. */
internal val StoryEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@OptIn(ExperimentalSharedTransitionApi::class)
private fun storyBounds(durationMs: Int = STORY_MS): BoundsTransform = BoundsTransform { _, _ ->
    tween(durationMillis = durationMs, easing = StoryEase)
}

/**
 * Links a source card/tile/row/button so it lifts and morphs cleanly into its destination frame,
 * fading out quickly as the destination container unfolds and returning smoothly on close.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.brumeSharedBounds(
    key: String,
    shape: Shape = RectangleShape,
    durationMs: Int = STORY_MS,
    zIndex: Float = 1f,
): Modifier {
    val nav = LocalSharedNav.current ?: return this
    if (nav.reduced) return this
    return with(nav.transition) {
        this@brumeSharedBounds.sharedBounds(
            sharedContentState = rememberSharedContentState(key = key),
            animatedVisibilityScope = nav.visibility,
            enter = fadeIn(tween(durationMs * 2 / 3, delayMillis = 40, easing = StoryEase)),
            exit = fadeOut(tween(durationMs / 3, easing = StoryEase)),
            boundsTransform = storyBounds(durationMs),
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            clipInOverlayDuringTransition = OverlayClip(shape),
            zIndexInOverlay = zIndex,
        )
    }
}

/**
 * Links a destination full-screen container (`FnFrame`) to the tapped card/tile/row that opened it.
 * Uses uniform aspect-preserving optical scaling (`ContentScale.Crop`, `Alignment.TopCenter`)
 * clipped to the card's rounded shape during flight so every pixel blooms directly outward from
 * the tapped element (never sliding in from off-screen) and folds straight back into it on close.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.brumeSharedContainer(
    key: String,
    shape: Shape = RectangleShape,
    durationMs: Int = STORY_MS,
    zIndex: Float = 1f,
): Modifier {
    val nav = LocalSharedNav.current ?: return this
    if (nav.reduced) return this
    return with(nav.transition) {
        this@brumeSharedContainer.sharedBounds(
            sharedContentState = rememberSharedContentState(key = key),
            animatedVisibilityScope = nav.visibility,
            enter = fadeIn(tween(durationMs * 2 / 3, delayMillis = 30, easing = StoryEase)),
            exit = fadeOut(tween(durationMs * 3 / 5, easing = StoryEase)),
            boundsTransform = storyBounds(durationMs),
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.Crop, Alignment.TopCenter),
            clipInOverlayDuringTransition = OverlayClip(shape),
            zIndexInOverlay = zIndex,
        )
    }
}

/**
 * Links a shared text element (e.g. "brume" wordmark, sanctuary title, TV clock) using GPU
 * optical scaling (`ScaleToBounds`) so glyphs scale smoothly with zero mid-flight re-wrapping.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.brumeSharedText(
    key: String,
    alignment: Alignment = Alignment.Center,
    durationMs: Int = STORY_MS,
    zIndex: Float = 2.5f,
): Modifier {
    val nav = LocalSharedNav.current ?: return this
    if (nav.reduced) return this
    return with(nav.transition) {
        this@brumeSharedText.sharedBounds(
            sharedContentState = rememberSharedContentState(key = key),
            animatedVisibilityScope = nav.visibility,
            enter = fadeIn(tween(durationMs * 2 / 3, easing = StoryEase)),
            exit = fadeOut(tween(durationMs / 2, easing = StoryEase)),
            boundsTransform = storyBounds(durationMs),
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.Fit, alignment),
            zIndexInOverlay = zIndex,
        )
    }
}

/**
 * Links a hero visual element (emblem, engraved medallion, sleeping cat, breathing orb)
 * so it glides continuously from its origin coordinates into its destination coordinates.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.brumeSharedElement(
    key: String,
    durationMs: Int = STORY_MS,
    zIndex: Float = 2f,
): Modifier {
    val nav = LocalSharedNav.current ?: return this
    if (nav.reduced) return this
    return with(nav.transition) {
        this@brumeSharedElement.sharedElement(
            sharedContentState = rememberSharedContentState(key = key),
            animatedVisibilityScope = nav.visibility,
            boundsTransform = storyBounds(durationMs),
            zIndexInOverlay = zIndex,
        )
    }
}

/**
 * Prevents inner content from reflowing or wrapping nervously while its parent card container
 * expands/contracts during a shared-bounds transition.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.brumeSkipLookahead(): Modifier {
    val nav = LocalSharedNav.current ?: return this
    if (nav.reduced) return this
    return with(nav.transition) {
        this@brumeSkipLookahead.skipToLookaheadSize()
    }
}

/**
 * Soft staggered entrance for secondary content (Home card rows, CloseBar disc, destination body)
 * settling calmly into place while shared hero elements land.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.brumeStaggerEnter(
    delayMs: Int = 70,
    offsetY: Int = 22,
    durationMs: Int = 340,
): Modifier {
    val nav = LocalSharedNav.current ?: return this
    if (nav.reduced) return this
    return with(nav.visibility) {
        this@brumeStaggerEnter.animateEnterExit(
            enter = fadeIn(tween(durationMs, delayMillis = delayMs, easing = StoryEase)) +
                if (offsetY != 0) slideInVertically(tween(durationMs, delayMillis = delayMs, easing = StoryEase)) { offsetY }
                else fadeIn(tween(durationMs, delayMillis = delayMs, easing = StoryEase)),
            exit = fadeOut(tween(180, easing = Motion.Ease)),
        )
    }
}
