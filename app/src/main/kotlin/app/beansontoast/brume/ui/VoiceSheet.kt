package app.beansontoast.brume.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.R
import app.beansontoast.brume.voice.Voice
import app.beansontoast.brume.voice.VoiceConfig
import app.beansontoast.brume.voice.VoiceOption
import app.beansontoast.design.SelectChip
import kotlin.math.abs

/** Callbacks and live state for the offline guide voice picker & tuning sheet. */
data class VoicePickerState(
    val state: Voice.State = Voice.State.IDLE,
    val voices: List<VoiceOption> = emptyList(),
    val config: VoiceConfig = VoiceConfig(),
    val onConfig: (VoiceConfig) -> Unit = {},
    val onPreview: (VoiceConfig) -> Unit = {},
    val onHush: () -> Unit = {},
)

/** Concise label for the Settings trailing slot showing the active voice selection. */
@Composable
fun voiceSummaryLabel(picker: VoicePickerState): String {
    if (picker.state == Voice.State.MISSING) return stringResource(R.string.voice_missing)
    val chosen = picker.config.voiceId?.let { id -> picker.voices.firstOrNull { it.id == id } }
    val locale = LocalLocale.current.platformLocale
    return if (chosen != null) {
        val region = chosen.locale.getDisplayCountry(locale).ifBlank { chosen.locale.getDisplayLanguage(locale) }
        stringResource(R.string.voice_option_label, chosen.index, region)
    } else {
        stringResource(R.string.voice_auto_short)
    }
}

/**
 * Offline guide voice picker, cadence & timbre tuning, and live preview.
 * Uses two compact chip-switched tabs (no scrolling) so it always fits inside QuietSheet on 360×780.
 */
@Composable
fun VoiceLines(picker: VoicePickerState) {
    val context = LocalContext.current
    val locale = LocalLocale.current.platformLocale
    val scheme = MaterialTheme.colorScheme
    var tab by remember { mutableIntStateOf(0) }
    var voicePage by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) { onDispose { picker.onHush() } }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SelectChip(stringResource(R.string.voice_page_voice), tab == 0, { tab = 0 }, Modifier.weight(1f))
        SelectChip(stringResource(R.string.voice_page_tone), tab == 1, { tab = 1 }, Modifier.weight(1f))
    }

    if (tab == 0) {
        // Automatic best-local option + installed offline voices, paged 3 per page (zero scroll).
        val items: List<VoiceOption?> = listOf(null) + picker.voices
        val pages = items.chunked(3).ifEmpty { listOf(listOf(null)) }
        val page = voicePage.coerceIn(0, pages.lastIndex)

        Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            pages[page].forEach { option ->
                val selected = picker.config.voiceId == option?.id
                val title = if (option == null) {
                    stringResource(R.string.voice_auto)
                } else {
                    val region = option.locale.getDisplayCountry(locale).ifBlank { option.locale.getDisplayLanguage(locale) }
                    stringResource(if (option.highQuality) R.string.voice_option_hq else R.string.voice_option_label, option.index, region)
                }
                VoiceChoiceRow(title = title, selected = selected) {
                    val next = picker.config.copy(voiceId = option?.id)
                    picker.onConfig(next)
                    picker.onPreview(next)
                }
            }
        }
        if (pages.size > 1) {
            PageStepper(page, pages.size, { voicePage = it }, Modifier.padding(top = 4.dp))
        }
        if (picker.state == Voice.State.MISSING) {
            Text(stringResource(R.string.voice_missing), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp))
        }
        HorizontalDivider(Modifier.padding(top = 8.dp), color = scheme.outlineVariant)
        NavRow(
            title = stringResource(R.string.voice_install_more),
            summary = stringResource(R.string.voice_install_more_summary),
        ) { Voice.openSystemVoiceSettings(context) }
    } else {
        Column(Modifier.fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.voice_rate_title), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val rates = listOf(
                        Voice.RATE_SLOW to R.string.voice_rate_slow,
                        Voice.DEFAULT_RATE to R.string.voice_rate_calm,
                        Voice.RATE_NORMAL to R.string.voice_rate_natural,
                    )
                    rates.forEach { (r, label) ->
                        val picked = abs(picker.config.rate - r) < 0.04f
                        SelectChip(stringResource(label), picked, {
                            val next = picker.config.copy(rate = r)
                            picker.onConfig(next)
                            picker.onPreview(next)
                        }, Modifier.weight(1f))
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.voice_pitch_title), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val pitches = listOf(
                        Voice.PITCH_WARM to R.string.voice_pitch_warm,
                        Voice.DEFAULT_PITCH to R.string.voice_pitch_natural,
                        Voice.PITCH_BRIGHT to R.string.voice_pitch_bright,
                    )
                    pitches.forEach { (p, label) ->
                        val picked = abs(picker.config.pitch - p) < 0.04f
                        SelectChip(stringResource(label), picked, {
                            val next = picker.config.copy(pitch = p)
                            picker.onConfig(next)
                            picker.onPreview(next)
                        }, Modifier.weight(1f))
                    }
                }
            }
            OutlinedButton(
                onClick = { picker.onPreview(picker.config) },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = 48.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(painterResource(R.drawable.ic_play), null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.voice_preview), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun VoiceChoiceRow(title: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Surface(
        shape = shape,
        color = if (selected) scheme.surfaceContainerLowest else scheme.surfaceContainerLow,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) scheme.primary else scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().clip(shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected },
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            Text(
                if (selected) "✓" else "",
                style = MaterialTheme.typography.titleSmall,
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
