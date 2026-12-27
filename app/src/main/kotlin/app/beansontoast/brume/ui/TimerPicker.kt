package app.beansontoast.brume.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.R
import app.beansontoast.design.tabular
import kotlin.math.roundToInt

/**
 * Tactile flat modal for picking an exact timer duration (`-` / `+` fine steppers + continuous
 * slider) alongside quick one-tap presets underneath. Fits cleanly inside [QuietSheet] with zero
 * scrolling at 360×780 dp.
 */
@Composable
internal fun TimerPickerSheet(
    open: Boolean,
    title: String,
    currentMinutes: Int?,
    allowOff: Boolean,
    minMinutes: Int = 1,
    maxMinutes: Int = 180,
    presets: List<Int?> = if (allowOff) listOf(null, 15, 30, 45, 60, 90) else listOf(5, 10, 15, 20, 30, 45),
    onSelect: (Int?) -> Unit,
    onClose: () -> Unit,
) {
    QuietSheet(open = open, onClose = onClose, title = title) {
        var draft by remember(open, currentMinutes) { mutableStateOf(currentMinutes) }
        val scheme = MaterialTheme.colorScheme
        val pigments = brumePigments()
        val feedback = app.beansontoast.brume.playback.LocalFeedback.current
        val muted = scheme.onSurfaceVariant

        val activeMins = draft ?: minMinutes
        val displayLabel = formatDurationLabel(draft)

        fun stepDown() {
            feedback?.tap()
            val cur = draft
            if (cur == null) {
                draft = minMinutes
            } else if (cur <= minMinutes && allowOff) {
                draft = null
            } else {
                val step = if (cur > 60) 5 else 1
                draft = (cur - step).coerceAtLeast(minMinutes)
            }
        }

        fun stepUp() {
            feedback?.tap()
            val cur = draft
            if (cur == null) {
                draft = 15.coerceIn(minMinutes, maxMinutes)
            } else {
                val step = if (cur >= 60) 5 else 1
                draft = (cur + step).coerceAtMost(maxMinutes)
            }
        }

        // Exact readout with tactile - / + circular steppers.
        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val decDesc = stringResource(R.string.timer_decrease)
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerLowest)
                    .border(pigments.borderWidth, pigments.cardBorder, CircleShape)
                    .clickable(role = Role.Button, onClickLabel = decDesc, onClick = ::stepDown)
                    .semantics { contentDescription = decDesc },
                contentAlignment = Alignment.Center,
            ) {
                Text("−", style = MaterialTheme.typography.headlineSmall, color = scheme.onSurface)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Text(
                    displayLabel,
                    style = MaterialTheme.typography.headlineMedium.tabular(),
                    color = scheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            val incDesc = stringResource(R.string.timer_increase)
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerLowest)
                    .border(pigments.borderWidth, pigments.cardBorder, CircleShape)
                    .clickable(role = Role.Button, onClickLabel = incDesc, onClick = ::stepUp)
                    .semantics { contentDescription = incDesc },
                contentAlignment = Alignment.Center,
            ) {
                Text("+", style = MaterialTheme.typography.headlineSmall, color = scheme.onSurface)
            }
        }

        // Fine continuous slider across [minMinutes..maxMinutes].
        val sliderDesc = stringResource(R.string.timer_custom_slider)
        LineSlider(
            value = activeMins.toFloat().coerceIn(minMinutes.toFloat(), maxMinutes.toFloat()),
            onValueChange = { v -> draft = v.roundToInt().coerceIn(minMinutes, maxMinutes) },
            valueRange = minMinutes.toFloat()..maxMinutes.toFloat(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .semantics {
                    contentDescription = sliderDesc
                    stateDescription = displayLabel
                },
        )

        // Quick one-tap presets underneath.
        Text(
            stringResource(R.string.timer_presets),
            style = MaterialTheme.typography.labelMedium,
            color = muted,
            modifier = Modifier.padding(top = 6.dp, bottom = 8.dp),
        )
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { preset ->
                        val selected = draft == preset
                        val shape = RoundedCornerShape(pigments.tileRadius)
                        val label = formatDurationLabel(preset)
                        Box(
                            Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(shape)
                                .background(if (selected) scheme.primaryContainer else scheme.surfaceContainerLowest)
                                .border(
                                    if (selected) 1.5.dp else pigments.borderWidth,
                                    if (selected) scheme.primary else pigments.cardBorder,
                                    shape,
                                )
                                .clickable(role = Role.RadioButton) {
                                    feedback?.confirm()
                                    onSelect(preset)
                                    onClose()
                                }
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelLarge.tabular().copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        Button(
            onClick = {
                feedback?.confirm()
                onSelect(draft)
                onClose()
            },
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp).heightIn(min = 48.dp),
            shape = RoundedCornerShape(pigments.ctaRadius),
        ) {
            Text(stringResource(R.string.timer_apply), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
internal fun formatDurationLabel(minutes: Int?): String = when {
    minutes == null -> stringResource(R.string.timer_off)
    minutes >= 60 && minutes % 60 == 0 -> stringResource(R.string.timer_hours_exact, minutes / 60)
    minutes >= 60 -> stringResource(R.string.duration_hours_minutes, minutes / 60, minutes % 60)
    else -> stringResource(R.string.timer_minutes, minutes)
}
