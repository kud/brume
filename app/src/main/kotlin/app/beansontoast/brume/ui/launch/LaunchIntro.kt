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
    /** The splash icon's 288 dp box in window pixels, once the splash has handed over; null when there is nothing to play. */
    internal var icon by mutableStateOf<Rect?>(null)
        private set
    private var provider: SplashScreenViewProvider? = null

    fun takeOver(splash: SplashScreenViewProvider) {
        if (kind == IntroKind.NONE) {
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
    }

    /** The overlay has drawn the title card over the system splash: the swap is invisible. */
    internal fun covered() {
        provider?.remove()
        provider = null
    }

    internal fun finish() {
        covered()
        icon = null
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
 * The overlay: seamlessly covers the system splash on its first frame, then plays a calm 3-act
 * choreography: (1) Brume emblem glides up and the wordmark blooms, (2) the ink horizon draws and
 * the sleeping cat settles in, (3) everything lifts softly away to reveal Home underneath.
 * A tap skips smoothly straight to Act 3 (never a hard cut).
 */
@Composable
fun LaunchIntroOverlay(intro: LaunchIntro) {
    intro.icon ?: return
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
        withFrameNanos { }
        withFrameNanos { }
        intro.covered()
        val ease = FastOutSlowInEasing
        if (fullChoreo) {
            // Run Acts 1 & 2 inside a cancellable race against tap-to-skip so tapping never cuts hard.
            coroutineScope {
                val sequence = launch {
                    // Act 1: "le premier Brume" — emblem glides smoothly up, wordmark & hairline bloom.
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
                    // Quiet breath on Brume alone before the cat arrives.
                    delay(180L)
                    // Act 2: "puis le chat" — horizon draws outward and the living sleeping cat settles in.
                    val act2 = launch {
                        launch { horizonProgress.animateTo(1f, tween(420, easing = ease)) }
                        delay(140L)
                        launch { catAlpha.animateTo(1f, tween(520, easing = ease)) }
                        launch { catScale.animateTo(1f, tween(520, easing = ease)) }
                        catOffsetDp.animateTo(0f, tween(520, easing = ease))
                    }
                    act2.join()
                    // Calm hold so the user enjoys the breathing sleeping cat.
                    delay(920L)
                }
                val skipWatcher = launch {
                    snapshotFlow { skipped }.first { it }
                    sequence.cancel()
                }
                sequence.join()
                skipWatcher.cancel()
            }
            // Act 3: "puis la page" — staggered poetic lift into Home underneath.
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
            // A tap skips smoothly to Act 3's dissolve; nothing leaks through while the card is up.
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false).consume()
                skipped = true
            }
        },
    )
}

