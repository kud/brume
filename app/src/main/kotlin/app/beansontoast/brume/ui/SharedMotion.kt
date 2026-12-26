package app.beansontoast.brume.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import app.beansontoast.design.Motion

/*
 * Spatial storytelling across Brume's screens (mobile & Google TV):
 *  - Launch -> Home: emblem, wordmark, and sleeping cat fly physically into Home's header & horizon.
 *  - Home <-> Sanctuary: the tapped card expands into the destination screen while its engraved
 *    medallion and serif title travel straight into the top bar.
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

/** Shared motion duration for hero element flights & container transforms. */
internal const val STORY_MS = 460

@OptIn(ExperimentalSharedTransitionApi::class)
private fun storyBounds(durationMs: Int = STORY_MS): BoundsTransform = BoundsTransform { _, _ ->
    tween(durationMillis = durationMs, easing = Motion.Glide)
}

/**
 * Links a container (e.g. a Home sanctuary card and its full-screen destination frame) so it
 * physically morphs in bounds and corner shape across the transition.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.brumeSharedBounds(
    key: String,
    shape: Shape = RectangleShape,
    durationMs: Int = STORY_MS,
    zIndex: Float = 0f,
): Modifier {
    val nav = LocalSharedNav.current ?: return this
    if (nav.reduced) return this
    return with(nav.transition) {
        this@brumeSharedBounds.sharedBounds(
            sharedContentState = rememberSharedContentState(key = key),
            animatedVisibilityScope = nav.visibility,
            enter = fadeIn(tween(durationMs * 2 / 3, easing = Motion.Ease)),
            exit = fadeOut(tween(durationMs / 2, easing = Motion.Ease)),
            boundsTransform = storyBounds(durationMs),
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            clipInOverlayDuringTransition = OverlayClip(shape),
            zIndexInOverlay = zIndex,
        )
    }
}

/**
 * Links a hero visual element (emblem, engraved medallion, sleeping cat, breathing orb, title)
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
