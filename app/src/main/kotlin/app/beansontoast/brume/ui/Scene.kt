package app.beansontoast.brume.ui

import app.beansontoast.design.Motion
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import app.beansontoast.brume.core.breath.Pattern
import app.beansontoast.brume.core.breath.Technique
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import app.beansontoast.design.rememberReducedMotion
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.Modules
import app.beansontoast.brume.R
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.core.sound.Mix
import app.beansontoast.brume.core.sound.MixLayer
import app.beansontoast.brume.core.sound.NoiseColour
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.core.sound.SoundEngine.Mode
import app.beansontoast.brume.playback.PlayerUi
import app.beansontoast.design.tabular
import java.util.Locale

/*
 * A sound scene (Erwann, 2026-10-31; one screen each since 2026-11-01): Dormir, Se poser and Tons
 * each open from home in their own frame, over the landscape. What plays is the title, one light
 * disc plays or pauses it.
 *  - No volume: the phone's own keys set the loudness (Erwann, 2026-12-28).
 *  - Too loud is always on screen.
 *  - Sacha's sound thumbnails wait for a redo ([thumb]).
 */

enum class Scene(@StringRes val title: Int, val sounds: Boolean, @StringRes val purpose: Int) {
    SLEEP(R.string.scene_sleep, true, R.string.scene_sleep_purpose),
    SETTLE(R.string.scene_settle, true, R.string.scene_settle_purpose),
    TONES(R.string.scene_tones, false, R.string.scene_tones_purpose),
}

/**
 * What an empty sound scene offers (Iris, 2026-11-01, from Erwann on dev.15: « ça peut être
 * improve »): one tap on the disc plays it, so the first visit is never a dead end, and Sleep and
 * Settle no longer look the same. Sleep is deep and stops by itself; Settle is lighter, with no
 * timer. Nothing plays without that tap, and the start fades in as always.
 */
fun Scene.suggestion(): Mix? = when (this) {
    Scene.SLEEP -> Mix(listOf(MixLayer(Sound.Noise(NoiseColour.BROWN)), MixLayer(Sound.Recorded(Ambience.RAIN))), 45)
    Scene.SETTLE -> Mix(listOf(MixLayer(Sound.Noise(NoiseColour.PINK)), MixLayer(Sound.Recorded(Ambience.SEA))), null)
    else -> null
}

/** The scenes the modules leave on: Tones while both Tones and Tinnitus tools are on. */
fun Modules.scenes(): List<Scene> = Scene.entries.filter { it != Scene.TONES || (tones && tinnitus) }


/**
 * Sacha's sound thumbnails: a square image per sound, in the pills and the tiles. His first set (PR
 * #3) stays out (Iris, 2026-11-01): brown, pink, grey and wind are near-identical horizontal lines,
 * so they fail "distinguishable without colour". The pills keep their drawn textures until a redo.
 */
@DrawableRes internal fun NoiseColour.thumb(): Int? = null
@DrawableRes internal fun Ambience.thumb(): Int? = null

/** The mix a sound scene remembers: its layers and its timer. Percentages stay with the sounds. */
fun Mix.Companion.of(ui: PlayerUi) = Mix(ui.mix, ui.timerMinutes)

/**
 * One sound scene as its own screen (Iris, 2026-11-01, from Erwann's second screens): Dormir, Se
 * poser or Tons, over the landscape its frame draws. The page fills the screen; its length bottom
 * left and Too loud bottom right sit just above the navigation bar, one tap away.
 */
@Composable
fun SoloScene(
    scene: Scene,
    ui: PlayerUi,
    actions: ListenActions,
    onSounds: () -> Unit = {},
    onTonesSetup: () -> Unit = {},
    /** Plays an empty scene's [suggestion]: the disc's one tap on a first visit. */
    onSuggest: (Mix) -> Unit = {},
) {
    val density = LocalDensity.current
    var footPx by remember { mutableIntStateOf(0) }
    var timerSheetOpen by remember { mutableStateOf(false) }
    val (view, mine) = forMode(ui, actions, if (scene == Scene.TONES) Mode.TONES else Mode.SOUNDS)
    Box(Modifier.fillMaxSize()) {
        ScenePage(scene, ui, actions, onSounds, onTonesSetup, onSuggest, with(density) { PaddingValues(bottom = footPx.toDp()) })
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().onSizeChanged { footPx = it.height }
            .padding(bottom = LocalChromeBottom.current).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            TimerWord(view, onClick = { timerSheetOpen = true })
            Spacer(Modifier.weight(1f))
            TooLoudButton(actions.tooLoud)
        }
        TimerPickerSheet(
            open = timerSheetOpen,
            title = stringResource(R.string.listen_timer),
            currentMinutes = view.timerMinutes,
            allowOff = true,
            onSelect = mine.timer,
            onClose = { timerSheetOpen = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScenePage(
    scene: Scene, all: PlayerUi, allActions: ListenActions,
    onSounds: () -> Unit, onTonesSetup: () -> Unit,
    onSuggest: (Mix) -> Unit,
    insets: PaddingValues = PaddingValues(),
) {
    val (ui, actions) = forMode(all, allActions, if (scene == Scene.TONES) Mode.TONES else Mode.SOUNDS)
    val context = LocalContext.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    // An empty sound scene shows its suggestion, ready to play; once anything is chosen, the mix is his.
    val suggestion = scene.suggestion()?.takeIf { !ui.hasSound }
    val title: String
    val line: String
    // "Ready" said nothing: the line now holds only what is true and useful (Erwann, dev.15).
    when (scene) {
        Scene.TONES -> {
            title = stringResource(R.string.ux_tone_kind)
            // What it is doing over what it is: « En lecture · encore 12 min » / « À 6 200 Hz ».
            line = listOf(statusLine(stateWords(ui)), statusLine(listOf(stringResource(R.string.tones_at, ui.tones.pitch))))
                .filter { it.isNotEmpty() }.joinToString("\n")
        }
        else -> if (suggestion != null) {
            title = mixName(context, PlayerUi(mix = suggestion.layers)) ?: ""
            line = suggestion.timer?.let { stringResource(R.string.scene_suggest_timer, it) } ?: stringResource(R.string.scene_suggest_open)
        } else {
            title = when (ui.sounds.size) {
                0 -> stringResource(R.string.scene_no_sound)
                1 -> stringResource(ui.sounds[0].label())
                else -> stringResource(if (scene == Scene.SLEEP) R.string.scene_sleep_mix else R.string.scene_settle_mix)
            }
            val countWord = if (ui.sounds.size >= 2) listOf(stringResource(R.string.scene_layers_count, ui.sounds.size)) else emptyList()
            line = statusLine(stateWords(ui) + countWord)
        }
    }
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().padding(insets).padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(0.5f))
            // Keep one steady editorial title line so multi-sound mixes never truncate with awkward ellipses.
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                Text(" ", style = MaterialTheme.typography.displaySmall, minLines = 1, maxLines = 1, modifier = Modifier.clearAndSetSemantics { })
                Crossfade(title, animationSpec = Motion.tween(Motion.CALM), label = "title") { t ->
                    Text(t, style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth().semantics { heading() })
                }
            }
            Crossfade(line, Modifier.fillMaxWidth().padding(top = 6.dp), animationSpec = Motion.tween(Motion.CALM), label = "line") { l ->
                // Two lines kept for it, so « encore 12 min » is never cut and the disc never moves.
                Text(l, style = MaterialTheme.typography.bodyLarge.tabular(), color = muted, textAlign = TextAlign.Center, minLines = 2, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite })
            }
            Box(Modifier.fillMaxWidth().padding(top = 22.dp), contentAlignment = Alignment.Center) {
                if (suggestion != null) Disc(ui, ring = suggestion.timer?.let { 1f }, word = R.string.scene_suggest_play,
                    onClick = { onSuggest(suggestion) }, always = true)
                else Disc(ui, ring(ui), word = null, onClick = if (ui.hasSound) actions.toggle else onSounds)
            }
            Spacer(Modifier.weight(1f))
            // All active layers in the mix (up to 4 pills + overflow count) alongside +, never just the first sound.
            val dockKey = if (scene == Scene.TONES) "page_tones" else "page_sounds"
            Box(
                Modifier
                    .brumeSharedBounds(dockKey, androidx.compose.foundation.shape.RoundedCornerShape(24.dp), zIndex = 1f)
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                contentAlignment = Alignment.Center,
            ) {
                when (scene) {
                    Scene.TONES -> QuietMore(stringResource(R.string.scene_tones_setup), onTonesSetup)
                    else -> if (suggestion != null) QuietMore(stringResource(R.string.scene_choose_other), onSounds)
                    else MixPillsRow(ui.sounds, onSounds)
                }
            }
            if (scene != Scene.TONES) {
                val dioramaLayers = suggestion?.layers ?: ui.mix
                SoundscapeDiorama(
                    layers = dioramaLayers,
                    levels = ui.sounds.associateWith(ui::level),
                    playing = ui.playing,
                    showCat = true,
                    modifier = Modifier.padding(top = 6.dp).size(width = 216.dp, height = 56.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MixPillsRow(sounds: List<Sound>, onSounds: () -> Unit) {
    val compact = sounds.size >= 3
    val shown = sounds.take(MAX_SCENE_PILLS)
    val overflow = (sounds.size - shown.size).coerceAtLeast(0)
    val add = stringResource(R.string.scene_add)
    val btnSize = if (compact) 38.dp else 48.dp
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        shown.forEach { sound ->
            val name = stringResource(sound.label())
            val primary = MaterialTheme.colorScheme.primary
            val thumb: androidx.compose.ui.graphics.drawscope.DrawScope.(Color) -> Unit = { c ->
                drawSoundGlyph(sound, tint = c, accent = primary)
            }
            Pill(
                name = name,
                thumb = thumb,
                label = stringResource(R.string.scene_in_mix, name),
                compact = compact,
                onClick = onSounds,
            )
        }
        if (overflow > 0) {
            val scheme = MaterialTheme.colorScheme
            val pigments = brumePigments()
            Box(
                Modifier.heightIn(min = btnSize).clip(CircleShape)
                    .background(scheme.surfaceContainerLow)
                    .border(0.75.dp, pigments.cardBorder, CircleShape)
                    .clickable(role = Role.Button, onClickLabel = add, onClick = onSounds)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.scene_more_layers, overflow), style = MaterialTheme.typography.labelMedium.tabular(), color = scheme.onSurfaceVariant)
            }
        }
        Box(
            Modifier.size(btnSize).clip(CircleShape).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                .clickable(role = Role.Button, onClickLabel = add, onClick = onSounds).semantics { contentDescription = add },
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_plus), null, modifier = Modifier.size(if (compact) 18.dp else 22.dp))
        }
    }
}

private const val MAX_SCENE_PILLS = 4

/** « Brun + Pluie »: both rows of the picker, background first. */
internal fun mixName(context: android.content.Context, ui: PlayerUi): String? {
    val names = ui.sounds.map { context.getString(it.label()) }
    return when (names.size) {
        0 -> null
        1 -> names[0]
        else -> names.drop(1).fold(names[0]) { acc, n -> context.getString(R.string.scene_mix_and, acc, n) }
    }
}

@Composable
private fun stateWords(ui: PlayerUi): List<String> = when {
    ui.status != null && !ui.playing -> listOf(stringResource(ui.status.message()))
    ui.playing && ui.timerRemainingMinutes != null -> listOf(stringResource(R.string.play_state_playing), stringResource(R.string.timer_left, ui.timerRemainingMinutes))
    ui.playing -> listOf(stringResource(R.string.play_state_playing))
    else -> emptyList()
}

/**
 * The scene's status parts joined by « · », each held together by no-break spaces, so a line
 * that wraps breaks between parts, never inside « encore 12 min » or « À 6 200 Hz ». A status
 * sentence (a pause, the end of the timer) is longer than a part and wraps as prose.
 */
internal fun statusLine(parts: List<String>): String =
    parts.joinToString(" · ") { if (it.length <= 24) it.replace(' ', '\u00A0') else it }

/** The timer's share left, for the ring: null with no timer; whole until it runs. */
private fun ring(ui: PlayerUi): Float? {
    val total = ui.timerMinutes ?: return null
    val left = ui.timerRemainingMinutes ?: return 1f
    return (left.toFloat() / total).coerceIn(0f, 1f)
}

/** The play disc's face: sculpted tactile core inside the radial timepiece dial. */
private val DISC = 114.dp

/**
 * The Swiss-Japanese radial timepiece dial: 48 fine graduated ticks, an ambient halo that glows
 * warmly while playing, a brushed-brass timer progress arc with a leading bead, and a solid
 * high-contrast tactile disc at the centre.
 */
@Composable
private fun Disc(ui: PlayerUi, ring: Float?, @StringRes word: Int?, onClick: () -> Unit, always: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val night = duskTheme()
    val reduced = rememberReducedMotion()
    val has = always || ui.hasSound
    val active = ui.playing && !ui.pausing
    val label = stringResource(word ?: when {
        !has -> R.string.action_pick
        active -> R.string.action_pause
        else -> R.string.action_play
    })
    val targetBg = when {
        !has -> scheme.surfaceContainerLowest.copy(alpha = 0.72f)
        active -> scheme.primary
        night -> Color(0xFFEDE5D8)
        else -> Color(0xFF231E1A)
    }
    val targetTint = when {
        !has -> scheme.onSurface
        active -> scheme.onPrimary
        night -> Color(0xFF171310)
        else -> Color(0xFFF8F3EA)
    }
    val transitionMs = if (ui.pausing) Motion.SLOW else Motion.CALM
    val discBg by androidx.compose.animation.animateColorAsState(
        targetValue = targetBg,
        animationSpec = Motion.tween(transitionMs),
        label = "discBg",
    )
    val iconTint by androidx.compose.animation.animateColorAsState(
        targetValue = targetTint,
        animationSpec = Motion.tween(transitionMs),
        label = "discTint",
    )
    val borderAlpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (active) 0.75f else 0.35f,
        animationSpec = Motion.tween(transitionMs),
        label = "discBorder",
    )
    // Gentle exhale halo expanding and dissolving into the dial when pausing an ambience.
    val exhale = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(ui.pausing, reduced) {
        if (ui.pausing && !reduced) {
            exhale.snapTo(0f)
            exhale.animateTo(1f, animationSpec = Motion.tween(1_200))
        } else {
            exhale.snapTo(0f)
        }
    }
    val tickColor = if (night) scheme.primary else scheme.onSurface
    Box(Modifier.size(204.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerR = size.minDimension / 2f - 2.dp.toPx()

            // 48 precision radial timepiece ticks (every 4th is a longer accent cardinal tick — 100% flat).
            val count = 48
            for (i in 0 until count) {
                val angle = Math.toRadians((i * (360.0 / count)) - 90.0)
                val major = i % 4 == 0
                val r1 = outerR - (if (major) 13.dp.toPx() else 7.5.dp.toPx())
                val r2 = outerR - 1.dp.toPx()
                val cosA = kotlin.math.cos(angle).toFloat()
                val sinA = kotlin.math.sin(angle).toFloat()
                drawLine(
                    color = if (major) scheme.primary.copy(alpha = if (night) 0.82f else 0.78f) else tickColor.copy(alpha = if (night) 0.30f else 0.24f),
                    start = Offset(cx + r1 * cosA, cy + r1 * sinA),
                    end = Offset(cx + r2 * cosA, cy + r2 * sinA),
                    strokeWidth = (if (major) 1.5f else 1.0f).dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Quiet inner track ring and flat timer arc.
            val arcR = outerR - 22.dp.toPx()
            val arcStroke = 2.4.dp.toPx()
            val arcBox = Size(arcR * 2f, arcR * 2f)
            val arcTopLeft = Offset(cx - arcR, cy - arcR)
            drawCircle(
                color = tickColor.copy(alpha = 0.14f),
                radius = arcR,
                center = Offset(cx, cy),
                style = Stroke(1.0.dp.toPx()),
            )
            if (ui.pausing && exhale.value in 0.001f..0.999f) {
                val p = exhale.value
                val startR = DISC.toPx() / 2f
                val haloR = startR + (arcR - startR) * p
                val haloAlpha = (1f - p) * (1f - p) * 0.42f
                drawCircle(
                    color = scheme.primary.copy(alpha = haloAlpha),
                    radius = haloR,
                    center = Offset(cx, cy),
                    style = Stroke(width = (2.0f - 1.0f * p).dp.toPx()),
                )
            }
            if (ring != null) {
                val sweep = 360f * ring
                drawArc(
                    color = scheme.primary,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcBox,
                    style = Stroke(arcStroke, cap = StrokeCap.Round),
                )
                val endRad = Math.toRadians((-90f + sweep).toDouble())
                val tip = Offset(cx + arcR * kotlin.math.cos(endRad).toFloat(), cy + arcR * kotlin.math.sin(endRad).toFloat())
                drawCircle(scheme.primary, 3.5.dp.toPx(), tip)
            }
        }
        val feedback = app.beansontoast.brume.playback.LocalFeedback.current
        val iconState = when {
            !has -> 0
            active -> 1
            else -> 2
        }
        Box(
            Modifier.size(DISC).clip(CircleShape)
                .background(discBg)
                .then(
                    if (!has) Modifier.border(1.25.dp, scheme.outline, CircleShape)
                    else Modifier.border(1.25.dp, scheme.primary.copy(alpha = borderAlpha), CircleShape),
                )
                .clickable(role = Role.Button, onClickLabel = label) {
                    if (active) feedback?.settle() else feedback?.confirm()
                    onClick()
                }
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(targetState = iconState, animationSpec = Motion.tween(Motion.CALM), label = "discIcon") { state ->
                when (state) {
                    0 -> Icon(painterResource(R.drawable.ic_plus), null, tint = iconTint, modifier = Modifier.size(30.dp))
                    1 -> Icon(painterResource(R.drawable.ic_pause), null, tint = iconTint, modifier = Modifier.size(34.dp))
                    else -> Icon(painterResource(R.drawable.ic_play), null, tint = iconTint, modifier = Modifier.size(38.dp))
                }
            }
        }
    }
}

/** An active sound in the mix: its pigment glyph badge and its name. Tapping opens the sounds. */
@Composable
private fun Pill(
    name: String,
    thumb: (androidx.compose.ui.graphics.drawscope.DrawScope.(Color) -> Unit)?,
    label: String?,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val ink = scheme.onSurface
    val minH = if (compact) 38.dp else 48.dp
    val thumbSize = if (compact) 24.dp else 36.dp
    Row(
        Modifier.heightIn(min = minH).clip(CircleShape)
            .background(scheme.surfaceContainerLowest)
            .border(1.25.dp, scheme.primary.copy(alpha = 0.75f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .then(if (label != null) Modifier.semantics(mergeDescendants = true) { contentDescription = label } else Modifier)
            .padding(
                start = if (thumb != null) 6.dp else 14.dp,
                end = if (compact) 12.dp else 16.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (thumb != null) Canvas(Modifier.size(thumbSize).clip(CircleShape).background(scheme.primaryContainer.copy(alpha = 0.55f))) { thumb(ink.copy(alpha = 0.85f)) }
        Text(
            name,
            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = ink,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = if (thumb != null) (if (compact) 7.dp else 10.dp) else 0.dp),
        )
    }
}

/** A tactile flat outlined button: words and a brass arrow, 48 dp tall. */
@Composable
private fun QuietMore(text: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val pigments = brumePigments()
    val feedback = app.beansontoast.brume.playback.LocalFeedback.current
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(pigments.ctaRadius)
    Row(
        Modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(scheme.surfaceContainerLowest.copy(alpha = 0.94f))
            .border(pigments.borderWidth, pigments.cardBorder, shape)
            .clickable(role = Role.Button) { feedback?.tap(); onClick() }
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$text  →", style = MaterialTheme.typography.labelLarge, color = scheme.onSurface)
    }
}

/** The timer in a soft ceramic pill: the hourglass and its value; tapping opens [TimerPickerSheet]. */
@Composable
internal fun TimerWord(ui: PlayerUi, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val pigments = brumePigments()
    val feedback = app.beansontoast.brume.playback.LocalFeedback.current
    val value = when {
        ui.playing && ui.timerRemainingMinutes != null -> stringResource(R.string.timer_left, ui.timerRemainingMinutes)
        else -> formatDurationLabel(ui.timerMinutes)
    }
    val title = stringResource(R.string.listen_timer)
    Row(
        Modifier.heightIn(min = 48.dp).clip(CircleShape)
            .background(scheme.surfaceContainerLowest.copy(alpha = 0.88f))
            .border(0.75.dp, pigments.cardBorder, CircleShape)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.timer_change)) {
                feedback?.tap()
                onClick()
            }
            .semantics(mergeDescendants = true) { contentDescription = title; stateDescription = value }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_timer), null, tint = scheme.primary, modifier = Modifier.size(18.dp))
        Text(value, style = MaterialTheme.typography.labelLarge.tabular(), color = scheme.onSurface, modifier = Modifier.padding(start = 8.dp))
    }
}

