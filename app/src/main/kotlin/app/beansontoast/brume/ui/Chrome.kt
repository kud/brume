package app.beansontoast.brume.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.R

/*
 * The frame: each function opens full screen over its topographic horizon, with a crisp hairline
 * ✕ (or ‹ back) top-left and the serif screen name centred on the same 56 dp row.
 */

/** The room the navigation bar takes at the bottom: pages pad by it so nothing ends under it. */
val LocalChromeBottom = compositionLocalOf { 0.dp }

/** Bottom padding inside a page, so its end clears the navigation bar. */
@Composable
fun Modifier.underChrome(): Modifier = padding(bottom = LocalChromeBottom.current + 8.dp)

/** For pages whose last row is pinned (the Tones dock): the room the navigation bar takes. */
@Composable
internal fun chromeBottom(): Dp = LocalChromeBottom.current

/**
 * A function's own screen: its [land] behind, the ✕ (or ‹ [onBack] for a page inside it) and the
 * [title] on one 56 dp row below the status bar, then [content]. Neither draws no row (a session).
 */
@Composable
fun FnFrame(
    onClose: (() -> Unit)?,
    title: String? = null,
    onBack: (() -> Unit)? = null,
    land: Land = Land.QUIET,
    mood: LandMood = LandMood.DEFAULT,
    sharedFn: Fn? = null,
    sharedKey: String? = null,
    sharedShape: androidx.compose.ui.graphics.Shape? = null,
    drawBackdrop: Boolean = true,
    content: @Composable () -> Unit,
) {
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val inner = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<InnerClaim?>(null) }
    val pigments = brumePigments()
    val effectiveKey = sharedKey ?: sharedFn?.let { "fn_card:${it.name}" }
    val effectiveShape = sharedShape ?: RoundedCornerShape(if (sharedFn == Fn.SETTINGS) 24.dp else pigments.cardRadius)
    val frameMod = Modifier
        .then(if (effectiveKey != null) Modifier.brumeSharedContainer(effectiveKey, effectiveShape, zIndex = 1f) else Modifier)
        .fillMaxSize()
        .then(
            if (drawBackdrop || effectiveKey != null) Modifier.background(MaterialTheme.colorScheme.background)
            else Modifier,
        )
    Box(frameMod) {
        if (drawBackdrop) Landscape(land, mood = mood)
        CompositionLocalProvider(LocalChromeBottom provides nav, LocalInnerBack provides inner) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                val claimed = inner.value
                if (claimed != null) CloseBar(title, claimed.onBack, back = !claimed.close, sharedFn = sharedFn)
                else if (onClose != null) CloseBar(title, onClose, sharedFn = sharedFn)
                else if (onBack != null) CloseBar(title, onBack, back = true, sharedFn = sharedFn)
                Box(Modifier.fillMaxWidth().weight(1f)) { content() }
            }
        }
    }
}

/**
 * The ✕ home (or ‹ back, for a page inside a function), top-left, a 48 dp target inside a soft
 * tactile ceramic disc, with the screen's serif name centred on the same row and the sanctuary's
 * engraved medallion landing symmetrically on the right.
 */
@Composable
fun CloseBar(title: String?, onClose: () -> Unit, back: Boolean = false, sharedFn: Fn? = null) {
    val scheme = MaterialTheme.colorScheme
    val pigments = brumePigments()
    val close = stringResource(if (back) R.string.learn_back else R.string.home_close)
    Box(Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 14.dp)) {
        Box(
            Modifier.align(Alignment.CenterStart).size(48.dp).clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = close, onClick = onClose)
                .semantics { contentDescription = close },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(40.dp).clip(CircleShape)
                    .background(scheme.surfaceContainerLowest.copy(alpha = 0.92f))
                    .border(0.75.dp, pigments.cardBorder, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(if (back) R.drawable.ic_back else R.drawable.ic_close), null, tint = scheme.onSurface, modifier = Modifier.size(18.dp))
            }
        }
        if (title != null) Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = scheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 58.dp)
                .then(if (sharedFn != null) Modifier.brumeSharedText("fn_title:${sharedFn.name}", Alignment.Center, zIndex = 2.5f) else Modifier)
                .semantics { heading() },
        )
        if (sharedFn != null) {
            Box(
                Modifier.align(Alignment.CenterEnd).size(48.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (sharedFn == Fn.SETTINGS) {
                    Box(
                        Modifier
                            .brumeSharedElement("fn_icon:${sharedFn.name}", zIndex = 2f)
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(scheme.surfaceContainerLowest.copy(alpha = 0.92f))
                            .border(0.75.dp, pigments.cardBorder, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(painterResource(R.drawable.ic_tune), null, tint = scheme.onSurface, modifier = Modifier.size(16.dp))
                    }
                } else {
                    val accent = when (sharedFn) {
                        Fn.SLEEP -> pigments.sleepAccent
                        Fn.SETTLE -> pigments.settleAccent
                        Fn.BREATHE -> pigments.breathAccent
                        Fn.MEDITATE -> pigments.meditateAccent
                        Fn.TONES -> pigments.tonesAccent
                        Fn.EAR -> pigments.breathAccent
                        Fn.JOURNAL -> scheme.primary
                        else -> pigments.meditateAccent
                    }
                    EngravedMedallion(
                        fn = sharedFn,
                        modifier = Modifier.brumeSharedElement("fn_icon:${sharedFn.name}", zIndex = 2f).size(34.dp),
                        tint = scheme.onSurface,
                        accent = accent,
                        discFill = accent.copy(alpha = 0.14f),
                        ringColor = accent.copy(alpha = 0.34f),
                    )
                }
            }
        }
    }
}

/**
 * "Too loud", one drawing everywhere: words and edge in full ink on a ground of its own, so what is
 * behind it (a pale sky, a dimmed session) never makes it hard to find. It cuts to silence at once.
 */
@Composable
fun TooLoudButton(onTooLoud: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.heightIn(min = 48.dp).clip(shape).background(scheme.surfaceContainerLowest).border(2.dp, scheme.onSurface, shape)
            .clickable(role = Role.Button, onClick = onTooLoud).padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_too_loud), null, tint = scheme.onSurface, modifier = Modifier.size(20.dp))
        Text(
            stringResource(R.string.action_too_loud),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            color = scheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

/**
 * The sound playing, on Home: sculpted warm sumi-ink dock with glowing brass pulse dot, mix title,
 * Pause, and Too loud. Tapping the title reopens its scene.
 */
@Composable
fun MiniPlayer(
    name: String,
    onPause: () -> Unit,
    onTooLoud: () -> Unit,
    onOpen: () -> Unit = {},
    pausing: Boolean = false,
) {
    val pigments = brumePigments()
    val feedback = app.beansontoast.brume.playback.LocalFeedback.current
    val pause = stringResource(R.string.action_pause)
    val shape = RoundedCornerShape(pigments.cardRadius)
    val contentAlpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pausing) 0.55f else 1f,
        animationSpec = app.beansontoast.design.Motion.tween(app.beansontoast.design.Motion.SLOW),
        label = "miniPause",
    )
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(shape)
            .background(pigments.sleepSurface)
            .border(pigments.borderWidth, pigments.sleepBorder, shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier.weight(1f).heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onOpen)
                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(pigments.sleepAccent.copy(alpha = contentAlpha)))
                Text(stringResource(R.string.home_playing), style = MaterialTheme.typography.labelSmall, color = pigments.sleepAccent.copy(alpha = contentAlpha))
            }
            Text(name, style = MaterialTheme.typography.titleSmall, color = pigments.sleepInk.copy(alpha = contentAlpha), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Box(
            Modifier.size(48.dp).clip(CircleShape)
                .clickable(enabled = !pausing, role = Role.Button, onClickLabel = pause) {
                    feedback?.settle()
                    onPause()
                }
                .semantics { contentDescription = pause },
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_pause), null, tint = pigments.sleepAccent.copy(alpha = contentAlpha), modifier = Modifier.size(22.dp))
        }
        TooLoudButton(onTooLoud, Modifier.padding(4.dp))
    }
}

/** A view's claim on the frame's corner: what the corner does, and whether it reads ✕ rather than ‹. */
internal class InnerClaim(val onBack: () -> Unit, val close: Boolean)

/** Where a view inside a screen puts its own back, so the frame's corner can carry it. */
internal val LocalInnerBack = compositionLocalOf<androidx.compose.runtime.MutableState<InnerClaim?>?> { null }

@Composable
internal fun InnerBack(onBack: () -> Unit, close: Boolean = false) {
    val slot = LocalInnerBack.current
    val current = androidx.compose.runtime.rememberUpdatedState(onBack)
    androidx.activity.compose.BackHandler { current.value() }
    if (slot != null) androidx.compose.runtime.DisposableEffect(slot, close) {
        val claim = InnerClaim({ current.value() }, close)
        slot.value = claim
        onDispose { if (slot.value === claim) slot.value = null }
    }
}
