package app.beansontoast.brume.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.R
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.core.sound.SoundEngine.Mode
import app.beansontoast.brume.playback.FlavorSounds
import app.beansontoast.brume.playback.PlayerUi

@StringRes internal fun Ambience.musicMood(): Int = when (this) {
    Ambience.KISSATEN -> R.string.music_kissaten_mood
    Ambience.INTROSPECTION -> R.string.music_introspection_mood
    else -> R.string.fn_music_line
}

/**
 * Dedicated serene Music player for Erwann's ambient compositions: pick a track directly (swapping
 * tracks cleanly without stacking songs), let the phone's hardware media volume drive playback,
 * set a sleep timer, or optionally layer a soft background soundscape underneath via the mixer.
 * Fits 360×780 dp strictly without scrolling.
 */
@Composable
fun MusicScreen(
    all: PlayerUi,
    allActions: ListenActions,
    onSelectTrack: (Ambience) -> Unit,
    onToggleTrack: (Ambience) -> Unit,
    onOpenMixer: () -> Unit,
) {
    val (ui, actions) = forMode(all, allActions, Mode.SOUNDS)
    val tracks = FlavorSounds.music
    val activeAmbience = ui.sounds
        .filterIsInstance<Sound.Recorded>()
        .map { it.ambience }
        .firstOrNull { it.isMusic }
        ?: tracks.firstOrNull()
        ?: Ambience.KISSATEN
    val activeSound = Sound.Recorded(activeAmbience)
    val isPlayingTrack = ui.playing && !ui.pausing && activeSound in ui.sounds
    val extraLayers = ui.sounds.filterNot { it is Sound.Recorded && it.ambience.isMusic }

    val scheme = MaterialTheme.colorScheme
    val pigments = brumePigments()
    val feedback = app.beansontoast.brume.playback.LocalFeedback.current
    val muted = scheme.onSurfaceVariant
    var timerSheetOpen by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .padding(bottom = LocalChromeBottom.current + 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(0.35f))

            // Hero cover medallion for the active composition.
            val coverShape = CircleShape
            Box(
                Modifier
                    .size(116.dp)
                    .clip(coverShape)
                    .background(scheme.surfaceContainerLowest)
                    .border(
                        width = if (isPlayingTrack) 1.5.dp else pigments.borderWidth,
                        color = if (isPlayingTrack) scheme.primary.copy(alpha = 0.78f) else pigments.cardBorder,
                        shape = coverShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                SoundGlyph(
                    sound = activeSound,
                    modifier = Modifier.size(66.dp),
                    tint = scheme.onSurface,
                    accent = scheme.primary,
                )
            }

            Spacer(Modifier.height(14.dp))
            Text(
                stringResource(activeAmbience.label()),
                style = MaterialTheme.typography.headlineMedium,
                color = scheme.onBackground,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(activeAmbience.musicMood()),
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp, start = 12.dp, end = 12.dp),
            )

            // Primary play/pause control (follows the phone's own media volume directly).
            Spacer(Modifier.height(18.dp))
            val playDesc = stringResource(if (isPlayingTrack) R.string.action_pause else R.string.action_play)
            val transitionMs = if (ui.pausing) app.beansontoast.design.Motion.SLOW else app.beansontoast.design.Motion.CALM
            val discBg by androidx.compose.animation.animateColorAsState(
                targetValue = if (isPlayingTrack) scheme.primary else scheme.surfaceContainerLowest,
                animationSpec = app.beansontoast.design.Motion.tween(transitionMs),
                label = "musicDiscBg",
            )
            val discBorder by androidx.compose.animation.animateColorAsState(
                targetValue = if (isPlayingTrack) scheme.primary else scheme.primary.copy(alpha = 0.55f),
                animationSpec = app.beansontoast.design.Motion.tween(transitionMs),
                label = "musicDiscBorder",
            )
            val discTint by androidx.compose.animation.animateColorAsState(
                targetValue = if (isPlayingTrack) scheme.onPrimary else scheme.onSurface,
                animationSpec = app.beansontoast.design.Motion.tween(transitionMs),
                label = "musicDiscTint",
            )
            Box(
                Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(discBg)
                    .border(
                        width = 1.5.dp,
                        color = discBorder,
                        shape = CircleShape,
                    )
                    .clickable(role = Role.Button, onClickLabel = playDesc) {
                        if (isPlayingTrack) feedback?.settle() else feedback?.confirm()
                        onToggleTrack(activeAmbience)
                    }
                    .semantics { contentDescription = playDesc },
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.animation.Crossfade(
                    targetState = isPlayingTrack,
                    animationSpec = app.beansontoast.design.Motion.tween(app.beansontoast.design.Motion.CALM),
                    label = "musicPlayIcon",
                ) { playing ->
                    Icon(
                        painterResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play),
                        null,
                        tint = discTint,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }

            // Track list card.
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp)
                    .frosted()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
                    .selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    stringResource(R.string.music_tracks_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = muted,
                    modifier = Modifier.padding(start = 10.dp, top = 2.dp, bottom = 2.dp).semantics { heading() },
                )
                tracks.forEach { track ->
                    val selected = track == activeAmbience
                    val trackSound = Sound.Recorded(track)
                    val rowShape = RoundedCornerShape(pigments.tileRadius)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clip(rowShape)
                            .background(if (selected) scheme.primaryContainer.copy(alpha = 0.72f) else androidx.compose.ui.graphics.Color.Transparent)
                            .border(if (selected) 1.25.dp else 0.dp, if (selected) scheme.primary else androidx.compose.ui.graphics.Color.Transparent, rowShape)
                            .selectable(selected = selected, role = Role.RadioButton) {
                                feedback?.tap()
                                onSelectTrack(track)
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SoundGlyph(
                            sound = trackSound,
                            modifier = Modifier.size(34.dp),
                            tint = scheme.onSurface,
                            accent = scheme.primary,
                            discFill = if (selected) scheme.surfaceContainerLowest else scheme.surfaceContainerLow,
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(track.label()),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                stringResource(track.musicMood()),
                                style = MaterialTheme.typography.bodySmall,
                                color = muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (selected && isPlayingTrack) {
                            Icon(
                                painterResource(R.drawable.ic_pause),
                                null,
                                tint = scheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        } else if (selected) {
                            Icon(
                                painterResource(app.beansontoast.design.R.drawable.ic_check),
                                null,
                                tint = scheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.weight(0.65f))
            if (ui.playing) {
                TooLoudButton(actions.tooLoud, Modifier.padding(bottom = 10.dp))
            }

            // Optional ambient mixer shortcut + sleep timer row at bottom.
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TimerWord(ui, onClick = { timerSheetOpen = true })
                val mixShape = RoundedCornerShape(pigments.ctaRadius)
                val mixText = if (extraLayers.isEmpty()) {
                    stringResource(R.string.music_add_ambience)
                } else {
                    stringResource(R.string.music_with_ambience, extraLayers.size)
                }
                Row(
                    Modifier
                        .heightIn(min = 44.dp)
                        .clip(mixShape)
                        .background(scheme.surfaceContainerLowest.copy(alpha = 0.94f))
                        .border(pigments.borderWidth, pigments.cardBorder, mixShape)
                        .clickable(role = Role.Button) { feedback?.tap(); onOpenMixer() }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_plus), null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                    Text(
                        mixText,
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        TimerPickerSheet(
            open = timerSheetOpen,
            title = stringResource(R.string.listen_timer),
            currentMinutes = ui.timerMinutes,
            allowOff = true,
            onSelect = actions.timer,
            onClose = { timerSheetOpen = false },
        )
    }
}
