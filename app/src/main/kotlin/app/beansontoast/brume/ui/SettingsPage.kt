package app.beansontoast.brume.ui

import androidx.compose.foundation.layout.requiredSize
import app.beansontoast.brume.sync.SyncState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.Modules
import app.beansontoast.brume.R
import app.beansontoast.brume.core.region.Country
import app.beansontoast.brume.core.region.Need
import app.beansontoast.brume.sync.SyncProblem
import app.beansontoast.brume.ui.kit.Choice
import app.beansontoast.brume.ui.kit.ChoiceRow
import app.beansontoast.brume.ui.kit.EntryRow
import app.beansontoast.brume.ui.kit.LocalTokens
import app.beansontoast.brume.ui.kit.Page
import app.beansontoast.brume.ui.kit.PrimaryAction
import app.beansontoast.brume.ui.kit.Sheet
import app.beansontoast.brume.ui.kit.SwitchRow
import app.beansontoast.brume.ui.kit.Type
import app.beansontoast.design.tabular
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** What the settings show of the app as it stands: each row says its own state, problems included. */
class SettingsState(
    val nightHours: Boolean = true, val modules: Modules = Modules(), val output: String? = null, val reminder: String? = null,
    val sync: SyncState = SyncState(), val language: LanguageChoice? = null, val country: CountryChoice = CountryChoice(null, Country.OTHER) {},
)

/** One list, a row for each thing that can be set. [open] takes the name of the page behind it. */
@Composable
fun SettingsPage(s: SettingsState, onNightHours: (Boolean) -> Unit, open: (String) -> Unit) = Page(stringResource(R.string.settings_title)) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        UpdateRow { open("update") }
        SwitchRow(stringResource(R.string.night_hours), stringResource(if (s.nightHours) R.string.night_hours_on else R.string.night_hours_off), s.nightHours, onNightHours)
        EntryRow(stringResource(R.string.modules_title), stringResource(R.string.modules_count, listOf(s.modules.tones, s.modules.breath, s.modules.meditation).count { it }, 3), { open("activities") })
        EntryRow(stringResource(R.string.settings_output), s.output, { open("output") })
        EntryRow(stringResource(R.string.reminder_title), s.reminder ?: stringResource(R.string.reminder_off), { open("reminder") })
        EntryRow(stringResource(R.string.sync_title), syncWords(s.sync), { open("sync") })
        EntryRow(stringResource(if (s.language != null) R.string.settings_language_country else R.string.country_title),
            listOfNotNull(s.language?.let { languageName(it.tag) }, countryName(s.country.chosen ?: s.country.guess)).joinToString(", "), { open("language") })
        EntryRow(stringResource(R.string.doctor_short), stringResource(R.string.doctor_line), { open("doctor") })
        EntryRow(stringResource(R.string.about_short), stringResource(R.string.about_line), { open("about") })
    }
}

/** The practices that can be put away. The tabs stay where they are, whatever is on. */
@Composable
fun ActivitiesPage(modules: Modules, onModules: (Modules) -> Unit, onBack: () -> Unit) = Page(stringResource(R.string.modules_title), onBack) {
    Text(stringResource(R.string.modules_note))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SwitchRow(stringResource(R.string.practice_breathe), stringResource(R.string.module_breath_summary), modules.breath, { onModules(modules.copy(breath = it)) })
        SwitchRow(stringResource(R.string.practice_meditation), stringResource(R.string.module_meditation_summary), modules.meditation, { onModules(modules.copy(meditation = it)) })
        SwitchRow(stringResource(R.string.tab_tones), stringResource(R.string.module_tones_summary), modules.tones, { onModules(modules.copy(tones = it)) })
    }
    Text(stringResource(R.string.modules_tabs), style = Type.label, color = LocalTokens.current.muted)
}

/** The language, chosen in the system from Android 13, and the country the numbers are for. */
@Composable
fun LanguagePage(language: LanguageChoice?, country: CountryChoice, onBack: () -> Unit) =
    Page(stringResource(if (language != null) R.string.settings_language_country else R.string.country_title), onBack) {
        if (language != null) {
            Text(stringResource(R.string.language_title), Modifier.semantics { heading() }, style = Type.heading)
            ChoiceRow(perLine = 1) { languages.forEach { (tag, label) -> Choice(stringResource(label), language.tag == tag, { if (language.tag != tag) language.onPick(tag) }) } }
            Text(stringResource(R.string.country_title), Modifier.padding(top = 6.dp).semantics { heading() }, style = Type.heading)
        }
        Text(stringResource(R.string.country_intro), style = Type.label, color = LocalTokens.current.muted)
        CountryChoices(country)
    }

class SyncActions(val chooseFolder: () -> Unit = {}, val auto: (Boolean) -> Unit = {}, val syncNow: () -> Unit = {}, val import: () -> Unit = {})

/** The backup's state in a few words, for its row: working, stopped and since when, or not set up. */
@Composable
internal fun syncWords(s: SyncState, zone: ZoneId = ZoneId.systemDefault()): String = when {
    !s.hasFolder -> stringResource(R.string.sync_row_off)
    s.problem != null -> if (s.lastSyncedAt != null) stringResource(R.string.sync_row_problem_since, synced(s.lastSyncedAt, zone)) else stringResource(R.string.sync_row_problem)
    !s.auto -> stringResource(R.string.sync_row_paused)
    s.lastSyncedAt != null -> stringResource(R.string.sync_row_on, synced(s.lastSyncedAt, zone))
    else -> stringResource(R.string.sync_never)
}

/** A copy in a folder of the person's own, the files that go out, and the one that comes in. [message] is what the last of these did. */
@Composable
fun SyncPage(s: SyncState, message: String?, actions: SyncActions, journal: JournalActions, onBack: () -> Unit, zone: ZoneId = ZoneId.systemDefault()) {
    val muted = LocalTokens.current.muted
    Page(stringResource(R.string.sync_title), onBack) {
        if (message != null) Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = Type.row)
        Text(if (!s.hasFolder) stringResource(R.string.sync_off_body) else stringResource(if (s.auto) R.string.sync_on else R.string.sync_paused, s.folderName ?: stringResource(R.string.sync_folder_unnamed)))
        if (s.hasFolder) Text(when (s.problem) {
            SyncProblem.UNREACHABLE -> stringResource(R.string.sync_problem_unreachable)
            SyncProblem.NEWER -> stringResource(R.string.sync_problem_newer)
            SyncProblem.NOT_BRUME -> stringResource(R.string.sync_problem_not_brume)
            null -> s.lastSyncedAt?.let { stringResource(R.string.sync_last, synced(it, zone)) } ?: stringResource(R.string.sync_never)
        }, style = Type.label, color = muted)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (s.hasFolder) SwitchRow(stringResource(R.string.sync_auto), stringResource(R.string.sync_auto_summary), s.auto, actions.auto)
            EntryRow(stringResource(if (s.hasFolder) R.string.sync_choose_other else R.string.sync_choose), s.folderName, actions.chooseFolder)
        }
        Text(stringResource(R.string.sync_files), Modifier.padding(top = 6.dp).semantics { heading() }, style = Type.heading)
        ExportRows(journal)
        EntryRow(stringResource(R.string.import_title), null, actions.import)
        Text(stringResource(R.string.import_body), style = Type.label, color = muted)
    }
    if (s.hasFolder) PrimaryAction(stringResource(R.string.sync_now), actions.syncNow) else PrimaryAction(stringResource(R.string.sync_choose), actions.chooseFolder)
}

@Composable
private fun synced(at: Long, zone: ZoneId): String {
    val time = Instant.ofEpochMilli(at).atZone(zone)
    val hour = clock(time.hour * 60 + time.minute)
    val day = time.toLocalDate()
    return if (day == LocalDate.now(zone)) hour else stringResource(R.string.day_and_hour, day.said("d MMMM"), hour)
}

// --- About --------------------------------------------------------------------------------------

@Composable
fun AboutPage(version: String, open: (String) -> Unit, onIntro: () -> Unit, onBack: () -> Unit) = Page(stringResource(R.string.about_short), onBack) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        LauncherIcon()
        Column { Text(stringResource(R.string.app_name), style = Type.said); Text(stringResource(R.string.about_version, version), style = Type.label.tabular(), color = LocalTokens.current.muted) }
    }
    Text(stringResource(R.string.about_what))
    Text(stringResource(R.string.about_disclaimer), style = Type.label, color = LocalTokens.current.muted)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EntryRow(stringResource(R.string.about_help_title), null, { open("help") })
        EntryRow(stringResource(R.string.about_privacy_title), stringResource(R.string.about_privacy_line), { open("privacy") })
        EntryRow(stringResource(R.string.about_intro), null, onIntro)
        EntryRow(stringResource(R.string.about_sources_title), stringResource(R.string.about_sources_line), { open("sources") })
        EntryRow(stringResource(R.string.about_credits), stringResource(R.string.about_credits_line), { open("credits") })
    }
}

/** The icon of the home screen, as Android cuts it out there. */
@Composable
private fun LauncherIcon() = Box(Modifier.size(76.dp).clip(RoundedCornerShape(22.dp))) {
    listOf(R.drawable.ic_launcher_background, R.drawable.ic_launcher_foreground).forEach { Image(painterResource(it), null, Modifier.requiredSize(114.dp).align(Alignment.Center)) }
}

/** The numbers for a hard moment, and which country they are for. */
@Composable
fun HelpPage(onCountry: () -> Unit, onBack: () -> Unit) = Page(stringResource(R.string.about_help_title), onBack) {
    RegionRows(listOf(Need.CRISIS, Need.EMERGENCY))
    RegionFor(onCountry)
}

@Composable
fun PrivacyPage(onBack: () -> Unit) = Page(stringResource(R.string.about_privacy_title), onBack) {
    Text(stringResource(R.string.about_privacy))
}

@Composable
fun SourcesPage(onBack: () -> Unit) = Page(stringResource(R.string.about_sources_title), onBack) { Text(stringResource(R.string.about_sources)) }

/** Who recorded the sounds and drew the letters. The typeface's licence asks to travel with it: it is here whole, in its own words. */
@Composable
fun CreditsPage(onBack: () -> Unit, reading: Boolean = false) {
    var licence by rememberSaveable { mutableStateOf(reading) }
    Page(stringResource(R.string.about_credits), onBack) {
        Text(stringResource(R.string.about_sounds_credits))
        Text(stringResource(R.string.about_font), Modifier.padding(top = 6.dp).semantics { heading() }, style = Type.heading)
        EntryRow("Bricolage Grotesque", stringResource(R.string.about_font_line), { licence = true })
    }
    if (licence) {
        val resources = LocalResources.current
        val text = remember { resources.openRawResource(R.raw.bricolage_grotesque_ofl).bufferedReader().readText().replace(Regex("(?<!\n)\n(?!\n)"), " ").replace("/", "/\u200B") }
        Sheet("SIL Open Font License 1.1", { licence = false }) { Text(text, style = Type.small) }
    }
}
