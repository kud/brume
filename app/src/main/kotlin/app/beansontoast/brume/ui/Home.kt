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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.beansontoast.brume.Modules
import app.beansontoast.brume.R

/*
 * « Vélin, Souffle & Alcôves Zen » Home:
 *  - Editorial header with the serif wordmark, subtle subtitle, living compact sleeping cat alcove
 *    and circular hairline Settings button.
 *  - 3 a.m. Hero Duo at top: Dormir & Se poser side by side as generous tactile paper cards.
 *  - Two clean hairline-bordered editorial groups below: « Pratiques » and « Suivi & Savoir »,
 *    each row carrying its own engraved monoline medallion.
 *  - Fits 360×780 dp strictly without scrolling, including with the MiniPlayer visible.
 */

/** Every function Brume offers, in the order home shows them. Settings is the top-right icon. */
enum class Fn(@StringRes val title: Int, @StringRes val line: Int) {
    SLEEP(R.string.scene_sleep, R.string.fn_sleep_line),
    SETTLE(R.string.scene_settle, R.string.fn_settle_line),
    BREATHE(R.string.tab_breath, R.string.fn_breathe_line),
    MEDITATE(R.string.fn_meditate, R.string.fn_meditate_line),
    TONES(R.string.scene_tones, R.string.fn_tones_line),
    EAR(R.string.finder_title, R.string.fn_ear_line),
    JOURNAL(R.string.tab_journal, R.string.fn_journal_line),
    LEARN(R.string.tab_learn, R.string.fn_learn_line),
    SETTINGS(R.string.settings_title, R.string.settings_title),
}

/** The rows home shows: every function the modules (Settings › Activities) leave on. */
fun Modules.fns(): List<Fn> = Fn.entries.filter {
    when (it) { Fn.BREATHE -> breath; Fn.MEDITATE -> meditation; Fn.TONES -> tones; Fn.SETTINGS -> false; else -> true }
}

/** Whether [fn] can be open at all with these modules: Settings always can. */
fun Modules.allows(fn: Fn) = fn == Fn.SETTINGS || fn in fns()

@Composable
fun HomeScreen(fns: List<Fn>, onOpen: (Fn) -> Unit, mini: (@Composable () -> Unit)? = null) {
    val scheme = MaterialTheme.colorScheme
    val heroes = fns.filter { it == Fn.SLEEP || it == Fn.SETTLE }
    val practices = fns.filter { it == Fn.BREATHE || it == Fn.MEDITATE || it == Fn.TONES }
    val track = fns.filter { it == Fn.EAR || it == Fn.JOURNAL || it == Fn.LEARN }
    val compact = mini != null

    Box(Modifier.fillMaxSize().background(scheme.background)) {
        Landscape(Land.HOME)
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            // Editorial header: serif wordmark + compact sleeping cat + hairline settings button.
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp, bottom = if (compact) 10.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        stringResource(R.string.app_name).lowercase(),
                        style = MaterialTheme.typography.headlineLarge,
                        color = scheme.onBackground,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        stringResource(R.string.home_moment),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SleepingCatAlcove(Modifier.size(width = 86.dp, height = 34.dp), compact = true)
                    val settings = stringResource(R.string.settings_title)
                    Box(
                        Modifier.size(48.dp).clip(CircleShape)
                            .clickable(role = Role.Button, onClickLabel = settings) { onOpen(Fn.SETTINGS) }
                            .semantics { contentDescription = settings },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape)
                                .background(scheme.surfaceContainerLowest)
                                .border(1.dp, scheme.outline, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(painterResource(R.drawable.ic_tune), null, tint = scheme.onSurface, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Hero duo: Dormir & Se poser side by side as crisp elevated paper cards.
            if (heroes.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    heroes.forEach { fn ->
                        HeroCard(fn, compact = compact, modifier = Modifier.weight(1f)) { onOpen(fn) }
                    }
                }
            }

            // Editorial group 1: Pratiques (Breathe, Meditate, Tones)
            if (practices.isNotEmpty()) {
                GroupEyebrow(stringResource(R.string.home_group_practices), Modifier.padding(top = if (compact) 10.dp else 16.dp, bottom = 6.dp))
                EditorialGroup(practices, compact = compact, onOpen = onOpen)
            }

            // Editorial group 2: Suivi & Savoir (Finder, Journal, Learn)
            if (track.isNotEmpty()) {
                GroupEyebrow(stringResource(R.string.home_group_track), Modifier.padding(top = if (compact) 10.dp else 16.dp, bottom = 6.dp))
                EditorialGroup(track, compact = compact, onOpen = onOpen)
            }

            Spacer(Modifier.weight(1f))
            if (mini != null) Box(Modifier.padding(top = 8.dp)) { mini() }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun GroupEyebrow(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp, fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        modifier = modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun HeroCard(fn: Fn, compact: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.clip(shape)
            .background(scheme.surfaceContainerLowest)
            .border(1.dp, scheme.outline, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = if (compact) 11.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            FnSymbol(fn, Modifier.size(if (compact) 36.dp else 40.dp))
            Text("›", style = MaterialTheme.typography.titleMedium, color = scheme.onSurfaceVariant)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(fn.title),
                style = MaterialTheme.typography.titleLarge,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(fn.line),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun EditorialGroup(items: List<Fn>, compact: Boolean, onOpen: (Fn) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(scheme.surfaceContainerLowest)
            .border(1.dp, scheme.outline, shape),
    ) {
        items.forEachIndexed { index, fn ->
            if (index > 0) HorizontalDivider(Modifier.padding(start = 62.dp, end = 14.dp), color = scheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth()
                    .heightIn(min = if (compact) 52.dp else 56.dp)
                    .clickable(role = Role.Button) { onOpen(fn) }
                    .padding(horizontal = 14.dp, vertical = if (compact) 7.dp else 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FnSymbol(fn, Modifier.size(36.dp))
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        stringResource(fn.title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        stringResource(fn.line),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text("›", style = MaterialTheme.typography.titleMedium, color = scheme.onSurfaceVariant)
            }
        }
    }
}

/** Each function's engraved monoline acoustic medallion, 100% colourblind-safe. */
@Composable
fun FnSymbol(fn: Fn, modifier: Modifier = Modifier) {
    EngravedMedallion(fn = fn, modifier = modifier)
}
