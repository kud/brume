package app.beansontoast.brume.ui.launch

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.core.splashscreen.SplashScreenViewProvider
import app.beansontoast.design.Motion
import app.beansontoast.design.rememberReducedMotion
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/*
 * The launch: the system splash shows the emblem still (Sacha's logo as a vector, res/drawable/
 * ic_launcher_foreground.xml); once the app has drawn its first frame, the title card (TitleCard.kt) covers
 * it on its first frame, the system splash is removed underneath, and the card fades into the
 * screen already composed below. A tap only shortens the hold.
 */

/** The splash icon's box on screen (no icon background), in dp: 108 units at 288/108 dp each. */
private const val SPLASH_ICON_DP = 288f

/** Which intro a launch gets. */
enum class IntroKind {
    /** A fresh process: the full hold. */
    COLD,

    /** A live process, a new activity (after Back): the short one. */
    WARM,

    /** A recreated activity: none. */
    NONE,
}

/** Tells cold from warm: the first activity of a process is cold. One instance per process. */
class LaunchCounter {
    private var started = false

    @Synchronized
    fun kindFor(restored: Boolean): IntroKind {
        val cold = !started
        started = true
        return when {
            restored -> IntroKind.NONE
            cold -> IntroKind.COLD
            else -> IntroKind.WARM
        }
    }
}

/** Hand-over from the system splash. MainActivity passes [takeOver] to setOnExitAnimationListener. */
class LaunchIntro(val kind: IntroKind) {
    /**
     * True from Frame 1 for COLD/WARM launches until [finish] completes, so the launch stage
     * renders before the OS splash exits and Home never flashes in between.
     */
    var active by mutableStateOf(kind != IntroKind.NONE)
        private set

    /** True once the OS SplashScreen has handed its view to [takeOver]. */
    internal var handedOver by mutableStateOf(false)
        private set

    /** The splash icon's 288 dp box in window pixels, once the splash has handed over; null when there is nothing to play. */
    internal var icon by mutableStateOf<Rect?>(null)
        private set
    private var provider: SplashScreenViewProvider? = null
    private var removing: SplashScreenViewProvider? = null

    fun takeOver(splash: SplashScreenViewProvider) {
        if (!active || kind == IntroKind.NONE) {
            splash.remove()
            return
        }
        provider = splash
        val metrics = splash.view.resources.displayMetrics
        val half = SPLASH_ICON_DP * metrics.density / 2f
        // The system centres the icon; an icon view not yet laid out falls back to the splash's
        // centre, then the screen's (tutti's lesson: a warm start can hand over before layout).
        val centre = splash.iconView.centreInWindow() ?: splash.view.centreInWindow()
            ?: Offset(metrics.widthPixels / 2f, metrics.heightPixels / 2f)
        icon = Rect(centre.x - half, centre.y - half, centre.x + half, centre.y + half)
        handedOver = true
    }

    /** The overlay has drawn the title card over the system splash: dissolve the bridge cleanly. */
    internal fun covered(fade: Boolean = true) {
        val p = provider ?: return
        provider = null
        val view = p.view
        view.animate().cancel()
        if (!fade || !view.isAttachedToWindow) {
            p.remove()
            return
        }
        removing = p
        view.animate()
            .alpha(0f)
            .setDuration(220L)
            .setInterpolator(android.view.animation.DecelerateInterpolator())
            .withEndAction {
                if (removing === p) removing = null
                p.remove()
            }
            .start()
    }

    internal fun finish() {
        covered(fade = false)
        removing?.let { p ->
            removing = null
            p.view.animate().cancel()
            p.remove()
        }
        icon = null
        active = false
    }

    companion object {
        // Process-wide: savedInstanceState is null after Back too, so it cannot tell cold from warm.
        private val launches = LaunchCounter()

        fun kindFor(restored: Boolean): IntroKind = launches.kindFor(restored)
    }
}

private fun android.view.View.centreInWindow(): Offset? {
    if (!isLaidOut || width == 0 || height == 0) return null
    val at = IntArray(2).also(::getLocationInWindow)
    return Offset(at[0] + width / 2f, at[1] + height / 2f)
}

/**
 * Shared-transition launch stage: plays Act 1 (Brume emblem & wordmark) and Act 2 (horizon &
 * sleeping cat), then finishes so [SharedTransitionLayout] physically flies the emblem, wordmark,
 * and sleeping cat straight into Home's header and horizon line.
 */
@Composable
fun LaunchIntroStage(intro: LaunchIntro, drawBackdrop: Boolean = false) {
    val reduced = rememberReducedMotion()
    val fullChoreo = intro.kind == IntroKind.COLD && !reduced
    val emblemScale = remember { Animatable(if (fullChoreo) 1.24f else 1f) }
    val emblemOffsetDp = remember { Animatable(if (fullChoreo) 42f else 0f) }
    val brandAlpha = remember { Animatable(if (fullChoreo) 0f else 1f) }
    val brandOffsetDp = remember { Animatable(if (fullChoreo) 16f else 0f) }
    val ruleProgress = remember { Animatable(if (fullChoreo) 0f else 1f) }
    val horizonProgress = remember { Animatable(if (fullChoreo) 0f else 1f) }
    val catAlpha = remember { Animatable(if (fullChoreo) 0f else 1f) }
    val catScale = remember { Animatable(if (fullChoreo) 0.94f else 1f) }
    val catOffsetDp = remember { Animatable(if (fullChoreo) 14f else 0f) }
    var skipped by remember { mutableStateOf(false) }

    LaunchedEffect(intro) {
        // Wait for the OS SplashScreen exit handoff (capped so an OEM/warm launch that skips
        // onExitAnimationListener never stalls), then let one committed frame settle before
        // dissolving the system splash cleanly over TitleCard.
        withTimeoutOrNull(350L) {
            snapshotFlow { intro.handedOver }.first { it }
        }
        withFrameNanos { }
        intro.covered(fade = !reduced)
        val ease = FastOutSlowInEasing
        if (fullChoreo) {
            coroutineScope {
                val sequence = launch {
                    val act1 = launch {
                        launch { emblemScale.animateTo(1f, tween(500, easing = ease)) }
                        launch { emblemOffsetDp.animateTo(0f, tween(500, easing = ease)) }
                        delay(140L)
                        launch { brandAlpha.animateTo(1f, tween(440, easing = ease)) }
                        launch { brandOffsetDp.animateTo(0f, tween(440, easing = ease)) }
                        delay(110L)
                        ruleProgress.animateTo(1f, tween(380, easing = ease))
                    }
                    act1.join()
                    delay(140L)
                    val act2 = launch {
                        launch { horizonProgress.animateTo(1f, tween(380, easing = ease)) }
                        delay(120L)
                        launch { catAlpha.animateTo(1f, tween(460, easing = ease)) }
                        launch { catScale.animateTo(1f, tween(460, easing = ease)) }
                        catOffsetDp.animateTo(0f, tween(460, easing = ease))
                    }
                    act2.join()
                    delay(760L)
                }
                val skipWatcher = launch {
                    snapshotFlow { skipped }.first { it }
                    sequence.cancel()
                }
                sequence.join()
                skipWatcher.cancel()
            }
            // Ensure hero elements are visible before they fly into Home on tap-to-skip.
            if (skipped) {
                emblemScale.snapTo(1f)
                emblemOffsetDp.snapTo(0f)
                brandAlpha.snapTo(1f)
                brandOffsetDp.snapTo(0f)
                catAlpha.snapTo(1f)
                catScale.snapTo(1f)
                catOffsetDp.snapTo(0f)
            }
        } else {
            val hold = if (intro.kind == IntroKind.COLD) 900L else 600L
            withTimeoutOrNull(hold) {
                snapshotFlow { skipped }.first { it }
            }
        }
        intro.finish()
    }

    TitleCard(
        stage = TitleStage(
            groundAlpha = 1f,
            landscapeAlpha = 1f,
            emblemAlpha = 1f,
            emblemScale = emblemScale.value,
            emblemOffsetDp = emblemOffsetDp.value,
            brandAlpha = brandAlpha.value,
            brandOffsetDp = brandOffsetDp.value,
            ruleProgress = ruleProgress.value,
            horizonProgress = horizonProgress.value,
            catAlpha = catAlpha.value,
            catScale = catScale.value,
            catOffsetDp = catOffsetDp.value,
        ),
        drawBackdrop = drawBackdrop,
        modifier = Modifier.pointerInput(intro) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false).consume()
                skipped = true
            }
        },
    )
}

/**
 * Overlay variant used where launch sits above a non-shared host.
 */
@Composable
fun LaunchIntroOverlay(intro: LaunchIntro) {
    if (!intro.active) return
    val reduced = rememberReducedMotion()
    val fullChoreo = intro.kind == IntroKind.COLD && !reduced
    val groundAlpha = remember { Animatable(1f) }
    val landscapeAlpha = remember { Animatable(if (fullChoreo) 0f else 1f) }
    val emblemAlpha = remember { Animatable(1f) }
    val emblemScale = remember { Animatable(if (fullChoreo) 1.24f else 1f) }
    val emblemOffsetDp = remember { Animatable(if (fullChoreo) 42f else 0f) }
    val brandAlpha = remember { Animatable(if (fullChoreo) 0f else 1f) }
    val brandOffsetDp = remember { Animatable(if (fullChoreo) 16f else 0f) }
    val ruleProgress = remember { Animatable(if (fullChoreo) 0f else 1f) }
    val horizonProgress = remember { Animatable(if (fullChoreo) 0f else 1f) }
    val catAlpha = remember { Animatable(if (fullChoreo) 0f else 1f) }
    val catScale = remember { Animatable(if (fullChoreo) 0.94f else 1f) }
    val catOffsetDp = remember { Animatable(if (fullChoreo) 14f else 0f) }
    var skipped by remember { mutableStateOf(false) }

    LaunchedEffect(intro) {
        withTimeoutOrNull(350L) {
            snapshotFlow { intro.handedOver }.first { it }
        }
        withFrameNanos { }
        intro.covered(fade = !reduced)
        val ease = FastOutSlowInEasing
        if (fullChoreo) {
            coroutineScope {
                val sequence = launch {
                    val act1 = launch {
                        launch { emblemScale.animateTo(1f, tween(540, easing = ease)) }
                        launch { emblemOffsetDp.animateTo(0f, tween(540, easing = ease)) }
                        launch { landscapeAlpha.animateTo(1f, tween(620, easing = ease)) }
                        delay(160L)
                        launch { brandAlpha.animateTo(1f, tween(480, easing = ease)) }
                        launch { brandOffsetDp.animateTo(0f, tween(480, easing = ease)) }
                        delay(120L)
                        ruleProgress.animateTo(1f, tween(420, easing = ease))
                    }
                    act1.join()
                    delay(180L)
                    val act2 = launch {
                        launch { horizonProgress.animateTo(1f, tween(420, easing = ease)) }
                        delay(140L)
                        launch { catAlpha.animateTo(1f, tween(520, easing = ease)) }
                        launch { catScale.animateTo(1f, tween(520, easing = ease)) }
                        catOffsetDp.animateTo(0f, tween(520, easing = ease))
                    }
                    act2.join()
                    delay(920L)
                }
                val skipWatcher = launch {
                    snapshotFlow { skipped }.first { it }
                    sequence.cancel()
                }
                sequence.join()
                skipWatcher.cancel()
            }
            coroutineScope {
                launch { emblemOffsetDp.animateTo(-18f, tween(380, easing = ease)) }
                launch { emblemAlpha.animateTo(0f, tween(360, easing = ease)) }
                launch { brandOffsetDp.animateTo(-16f, tween(380, easing = ease)) }
                launch { brandAlpha.animateTo(0f, tween(360, easing = ease)) }
                delay(110L)
                launch { catOffsetDp.animateTo(-10f, tween(380, easing = ease)) }
                launch { catAlpha.animateTo(0f, tween(380, easing = ease)) }
                launch { horizonProgress.animateTo(0f, tween(340, easing = ease)) }
                delay(130L)
                groundAlpha.animateTo(0f, tween(420, easing = ease))
            }
        } else {
            val hold = if (intro.kind == IntroKind.COLD) 1200L else 900L
            withTimeoutOrNull(hold) {
                snapshotFlow { skipped }.first { it }
            }
            groundAlpha.animateTo(0f, Motion.tween(Motion.SLOW))
        }
        intro.finish()
    }

    TitleCard(
        stage = TitleStage(
            groundAlpha = groundAlpha.value,
            landscapeAlpha = landscapeAlpha.value,
            emblemAlpha = emblemAlpha.value,
            emblemScale = emblemScale.value,
            emblemOffsetDp = emblemOffsetDp.value,
            brandAlpha = brandAlpha.value,
            brandOffsetDp = brandOffsetDp.value,
            ruleProgress = ruleProgress.value,
            horizonProgress = horizonProgress.value,
            catAlpha = catAlpha.value,
            catScale = catScale.value,
            catOffsetDp = catOffsetDp.value,
        ),
        modifier = Modifier.pointerInput(intro) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false).consume()
                skipped = true
            }
        },
    )
}

