package app.beansontoast.brume.renders

import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.Modules
import app.beansontoast.brume.core.breath.Technique
import app.beansontoast.brume.core.finder.Character
import app.beansontoast.brume.core.finder.OctaveCheck
import app.beansontoast.brume.core.finder.PitchMatch
import app.beansontoast.brume.core.finder.Rhythm
import app.beansontoast.brume.core.finder.Side
import app.beansontoast.brume.core.finder.TinnitusProfile
import app.beansontoast.brume.core.journal.CheckIn
import app.beansontoast.brume.core.learn.Learn
import app.beansontoast.brume.core.region.Country
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.core.sound.Mix
import app.beansontoast.brume.core.sound.MixLayer
import app.beansontoast.brume.core.sound.NoiseColour
import app.beansontoast.brume.core.sound.SavedMix
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.core.sound.SoundEngine
import app.beansontoast.brume.core.sound.SoundEngine.Mode
import app.beansontoast.brume.core.sound.ToneSettings
import app.beansontoast.brume.playback.House
import app.beansontoast.brume.playback.Output
import app.beansontoast.brume.playback.OutputKind
import app.beansontoast.brume.playback.PlayerUi
import app.beansontoast.brume.playback.Status
import app.beansontoast.brume.sync.SyncProblem
import app.beansontoast.brume.sync.SyncState
import app.beansontoast.brume.ui.AboutPage
import app.beansontoast.brume.ui.ActivitiesPage
import app.beansontoast.brume.ui.AdvicePage
import app.beansontoast.brume.ui.AllSounds
import app.beansontoast.brume.ui.BreathHome
import app.beansontoast.brume.ui.BreathSession
import app.beansontoast.brume.ui.BreathSettings
import app.beansontoast.brume.ui.BreathSetup
import app.beansontoast.brume.ui.CardPage
import app.beansontoast.brume.ui.CountryChoice
import app.beansontoast.brume.ui.CreditsPage
import app.beansontoast.brume.ui.DayPage
import app.beansontoast.brume.ui.DecibelsPage
import app.beansontoast.brume.ui.DoctorPage
import app.beansontoast.brume.ui.FinderActions
import app.beansontoast.brume.ui.FinderDraft
import app.beansontoast.brume.ui.FinderSearch
import app.beansontoast.brume.ui.FinderStep
import app.beansontoast.brume.ui.HelpPage
import app.beansontoast.brume.ui.INTRO_PAGES
import app.beansontoast.brume.ui.JournalActions
import app.beansontoast.brume.ui.LanguageChoice
import app.beansontoast.brume.ui.LanguagePage
import app.beansontoast.brume.ui.LearnNav
import app.beansontoast.brume.ui.LearnPage
import app.beansontoast.brume.ui.ListenActions
import app.beansontoast.brume.ui.Meditation
import app.beansontoast.brume.ui.MeditationSession
import app.beansontoast.brume.ui.MeditationSettings
import app.beansontoast.brume.ui.MeditationSetup
import app.beansontoast.brume.ui.MixActions
import app.beansontoast.brume.ui.MixesPage
import app.beansontoast.brume.ui.MonthPage
import app.beansontoast.brume.ui.Onboarding
import app.beansontoast.brume.ui.OutputPage
import app.beansontoast.brume.ui.Playing
import app.beansontoast.brume.ui.PlayingNav
import app.beansontoast.brume.ui.PrivacyPage
import app.beansontoast.brume.ui.ProfilePage
import app.beansontoast.brume.ui.ProfilesPage
import app.beansontoast.brume.ui.ReminderPage
import app.beansontoast.brume.ui.SettingsPage
import app.beansontoast.brume.ui.SettingsState
import app.beansontoast.brume.ui.SoundsHome
import app.beansontoast.brume.ui.SoundsNav
import app.beansontoast.brume.ui.SourcesPage
import app.beansontoast.brume.ui.SyncActions
import app.beansontoast.brume.ui.SyncPage
import app.beansontoast.brume.ui.TimerPage
import app.beansontoast.brume.ui.TinnitusNav
import app.beansontoast.brume.ui.TinnitusPage
import app.beansontoast.brume.ui.ToneTrimsPage
import app.beansontoast.brume.ui.TonesHowPage
import app.beansontoast.brume.ui.TonesNav
import app.beansontoast.brume.ui.TonesPage
import app.beansontoast.brume.ui.TopicPage
import app.beansontoast.brume.ui.kit.Buttons
import app.beansontoast.brume.ui.kit.Choice
import app.beansontoast.brume.ui.kit.ChoiceRow
import app.beansontoast.brume.ui.kit.EntryRow
import app.beansontoast.brume.ui.kit.Glyph
import app.beansontoast.brume.ui.kit.LocalTokens
import app.beansontoast.brume.ui.kit.Motif
import app.beansontoast.brume.ui.kit.MotifTile
import app.beansontoast.brume.ui.kit.MotifsTheme
import app.beansontoast.brume.ui.kit.PrimaryButton
import app.beansontoast.brume.ui.kit.SecondaryButton
import app.beansontoast.brume.ui.kit.Shell
import app.beansontoast.brume.ui.kit.SwitchRow
import app.beansontoast.brume.ui.kit.TITLE_CAP
import app.beansontoast.brume.ui.kit.Tab
import app.beansontoast.brume.ui.kit.TabBar
import app.beansontoast.brume.ui.kit.TileState
import app.beansontoast.brume.ui.kit.TooLoud
import app.beansontoast.brume.ui.kit.Type
import app.beansontoast.brume.ui.kit.capped
import app.beansontoast.brume.ui.numbers
import app.beansontoast.brume.ui.shortLabel
import app.beansontoast.brume.ui.title
import app.beansontoast.brume.voice.Voice
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** One state of one screen. [sounding]: something plays, so « Too loud » must be in reach. */
class Shot(val name: String, val sounding: Boolean, val content: @Composable () -> Unit)

/** Every screen of the app in the states worth looking at, on invented data: drawn by MotifsRenders, walked by ReachTest. */
class Shots(private val fr: Boolean, private val night: Boolean, private val scale: Float) {
    val all: List<Shot> = listOf(
        Shot("home", false) { Framed(Tab.SOUNDS, tiles = true) { Home(silent) } },
        Shot("home-playing", true) { Framed(Tab.SOUNDS, playing = true, tiles = true) { Home(mix) } },
        Shot("home-paused", false) { Framed(Tab.SOUNDS, tiles = true) { Home(mix.copy(playing = false, held = true, status = Status.TOO_LOUD, timerRemainingMinutes = null)) } },
        Shot("home-timer-over", false) { Framed(Tab.SOUNDS, tiles = true) { Home(silent.copy(status = Status.TIMER)) } },
        Shot("home-update", false) { Shell(Tab.SOUNDS, {}, false, {}, {}, keepsBar = true, marked = Tab.SETTINGS) { Home(silent) } },
        Shot("sounds-silent", false) { Framed(Tab.SOUNDS, tiles = true) { AllSounds(silent, {}, {}) } },
        Shot("sounds", true) { Framed(Tab.SOUNDS, playing = true, tiles = true) { AllSounds(mix, {}, {}) } },
        Shot("sounds-every", true) { Framed(Tab.SOUNDS, playing = true) { AllSounds(every, {}, {}) } },
        Shot("sounds-three", true) { Framed(Tab.SOUNDS, playing = true) { Home(three) } },
        Shot("play", true) { Framed(Tab.SOUNDS, playing = true) { Playing(mix, ListenActions(), PlayingNav()) } },
        Shot("play-one", true) { Framed(Tab.SOUNDS, playing = true) { Playing(mix.copy(mix = listOf(MixLayer(rain)), timerMinutes = 75, timerRemainingMinutes = 61), ListenActions(), PlayingNav(), keptAs = w("Rain", "Pluie")) } },
        Shot("play-four", true) { Framed(Tab.SOUNDS, playing = true) { Playing(four, ListenActions(), PlayingNav()) } },
        Shot("play-paused", false) { Framed(Tab.SOUNDS) { Playing(mix.copy(playing = false, held = true, status = Status.ROUTE, timerRemainingMinutes = null), ListenActions(), PlayingNav()) } },
        Shot("play-sound", true) { Framed(Tab.SOUNDS, playing = true) { Playing(mix, ListenActions(), PlayingNav(), open = brown) } },
        Shot("timer", true) { Framed(Tab.SOUNDS, playing = true) { TimerPage(mix.copy(timerMinutes = 75, timerRemainingMinutes = 75), {}, { _, _ -> }, now = late) } },
        Shot("timer-morning", false) { Framed(Tab.SOUNDS) { TimerPage(silent.copy(timerMinutes = null, timerUntil = 420), {}, { _, _ -> }, now = late) } },
        Shot("timer-hour", false) { Framed(Tab.SOUNDS) { TimerPage(silent.copy(timerMinutes = null, timerUntil = 420), {}, { _, _ -> }, now = late, choosing = true) } },
        Shot("timer-fade", false) { Framed(Tab.SOUNDS) { TimerPage(silent.copy(timerMinutes = null, timerUntil = 420), {}, { _, _ -> }, now = late, fading = true) } },
        Shot("output", true) { Framed(Tab.SOUNDS, playing = true) { OutputPage(mix.copy(balance = -0.2f), ListenActions(), {}) } },
        Shot("mixes", false) { Framed(Tab.SOUNDS) { MixesPage(houses, kept, null, MixActions(), {}) } },
        Shot("mixes-playing", true) { Framed(Tab.SOUNDS, playing = true) { MixesPage(houses, kept.drop(1), "m2", MixActions(on = true), {}, removed = kept[0]) } },
        Shot("mixes-none", false) { Framed(Tab.SOUNDS) { MixesPage(houses, emptyList(), null, MixActions(), {}) } },
        Shot("mix", true) { Framed(Tab.SOUNDS, playing = true) { MixesPage(houses, kept, null, MixActions(on = true), {}, open = "m1") } },
        Shot("mix-house", false) { Framed(Tab.SOUNDS) { MixesPage(houses, kept, null, MixActions(), {}, open = "SLEEP") } },
        Shot("tones", true) { Framed(Tab.SOUNDS, playing = true) { TonesPage(tones, ListenActions(), TonesNav(), {}) } },
        Shot("tones-silent", false) { Framed(Tab.SOUNDS) { TonesPage(tones.copy(playing = false), ListenActions(), TonesNav(), {}) } },
        Shot("tones-trims", true) { Framed(Tab.SOUNDS, playing = true) { ToneTrimsPage(tones, ListenActions(), {}) } },
        Shot("tones-how", false) { Framed(Tab.SOUNDS) { TonesHowPage {} } },
        Shot("breath", false) { Framed(Tab.BREATH) { BreathHome(BreathSetup(), true, true, {}, {}, {}) } },
        Shot("breath-off", false) { Framed(Tab.BREATH) { BreathHome(BreathSetup(), false, false, {}, {}, {}) } },
        Shot("breath-set", false) { Framed(Tab.BREATH) { BreathSettings(BreathSetup(sound = true, voice = false), names, Voice.State.IDLE, {}, {}, {}) } },
        Shot("breath-set-hold", true) { Framed(Tab.BREATH, playing = true) { BreathSettings(BreathSetup(Technique.FOUR_SEVEN_EIGHT), names, Voice.State.MISSING, {}, {}, {}) } },
        Shot("breath-set-hum", false) { Framed(Tab.BREATH) { BreathSettings(BreathSetup(Technique.HUM), names, Voice.State.IDLE, {}, {}, {}) } },
        Shot("breathing-in", true) { Framed(Tab.BREATH, playing = true) { BreathSession(BreathSetup(), 0, {}, elapsed = 42.6) } },
        Shot("breathing-hold", false) { Framed(Tab.BREATH) { BreathSession(BreathSetup(Technique.BOX), 0, {}, elapsed = 28.9) } },
        Shot("breathing-out", true) { Framed(Tab.BREATH, playing = true) { BreathSession(BreathSetup(Technique.HUM), 0, {}, elapsed = 31.0) } },
        Shot("breathing-still", false) { Framed(Tab.BREATH) { BreathSession(BreathSetup(), 0, {}, elapsed = 42.6, still = true) } },
        Shot("breathing-over", true) { Framed(Tab.BREATH, playing = true) { BreathSession(BreathSetup(), 0, {}, elapsed = 900.0, after = w("The sound goes on, 38\u00a0min left.", "Le son continue, encore 38\u00a0min.")) } },
        Shot("med-set", false) { Framed(Tab.BREATH) { MeditationSettings(MeditationSetup(Meditation.BODY), names, Voice.State.IDLE, {}, {}, {}) } },
        Shot("med-set-timer", false) { Framed(Tab.BREATH) { MeditationSettings(MeditationSetup(Meditation.TIMER, 10), names, Voice.State.IDLE, {}, {}, {}) } },
        Shot("meditating", true) { Framed(Tab.BREATH, playing = true) { MeditationSession(MeditationSetup(Meditation.BODY), 0, {}, elapsed = 2.0) } },
        Shot("meditating-dim", true) { Framed(Tab.BREATH, playing = true) { MeditationSession(MeditationSetup(Meditation.BODY), 0, {}, elapsed = 156.0) } },
        Shot("meditating-over", false) { Framed(Tab.BREATH) { MeditationSession(MeditationSetup(Meditation.BODY), 0, {}, elapsed = 400.0) } },
        Shot("journal", true) { Framed(Tab.JOURNAL, playing = true) { DayPage(today, today, days, JournalActions()) } },
        Shot("journal-new", false) { Framed(Tab.JOURNAL) { DayPage(today, today, days.filter { it.day != today.toString() }, JournalActions()) } },
        Shot("journal-past", false) { Framed(Tab.JOURNAL) { DayPage(today.minusDays(3), today, days, JournalActions(), onBack = {}) } },
        Shot("journal-note", false) { Framed(Tab.JOURNAL) { DayPage(today, today, days, JournalActions(), writing = true) } },
        Shot("month", false) { Framed(Tab.JOURNAL) { MonthPage(today, days, 15_600, null, JournalActions(), {}) } },
        Shot("month-export", true) { Framed(Tab.JOURNAL, playing = true) { MonthPage(today, days, 15_600, null, JournalActions(), {}, exporting = true) } },
        Shot("reminder", false) { Framed(Tab.SETTINGS) { ReminderPage(true, 21 * 60 + 30, false, {}, {}, {}, {}) } },
        Shot("reminder-blocked", false) { Framed(Tab.SETTINGS) { ReminderPage(true, 21 * 60 + 30, true, {}, {}, {}, {}) } },
        Shot("kit-tiles", false) { Tiles() },
        Shot("kit-controls", false) { Controls() },
        Shot("ear-none", false) { Framed(Tab.JOURNAL) { TinnitusPage(emptyList(), FinderActions(), TinnitusNav()) } },
        Shot("ear", true) { Framed(Tab.JOURNAL, playing = true) { TinnitusPage(sounds.take(1), FinderActions(), TinnitusNav()) } },
        Shot("ear-profile", false) { Framed(Tab.JOURNAL) { ProfilePage(sounds[0], FinderActions(), TinnitusNav(), {}) } },
        Shot("ear-delete", true) { Framed(Tab.JOURNAL, playing = true) { ProfilePage(sounds[0], FinderActions(), TinnitusNav(), {}, confirming = true) } },
        Shot("ear-others", false) { Framed(Tab.JOURNAL) { ProfilesPage(sounds, TinnitusNav(), {}) } },
    ) + FinderStep.entries.map { step ->
        Shot("search-${step.name.lowercase()}", step.sound) { Framed(null, playing = step.sound) { FinderSearch(null, 0, FinderActions(), {}, {}, start = step, from = found) } }
    } + listOf(
        Shot("search-unset", false) { Framed(null) { FinderSearch(null, 0, FinderActions(), {}, {}, start = FinderStep.RATE) } },
        Shot("learn", false) { Framed(Tab.JOURNAL) { LearnPage(LearnNav()) } },
        Shot("learn-playing", true) { Framed(Tab.JOURNAL, playing = true) { LearnPage(LearnNav()) } },
        Shot("learn-topic", false) { Framed(Tab.JOURNAL) { TopicPage(3, LearnNav(), {}) } },
        Shot("learn-card", true) { Framed(Tab.JOURNAL, playing = true) { CardPage(Learn.card("c3_1")!!, LearnNav(), {}) } },
        Shot("learn-sources", false) { Framed(Tab.JOURNAL) { CardPage(Learn.card("c3_1")!!, LearnNav(), {}, sources = true) } },
        Shot("learn-advice", false) { Framed(Tab.JOURNAL) { AdvicePage(LearnNav(), {}, start = 2) } },
        Shot("doctor", false) { Framed(Tab.JOURNAL) { DoctorPage(LearnNav(), {}) } },
        Shot("doctor-numbers", true) { Framed(Tab.JOURNAL, playing = true) { DoctorPage(LearnNav(), {}, numbers = true) } },
        Shot("decibels", false) { Framed(Tab.JOURNAL) { DecibelsPage(LearnNav(), {}) } },
        Shot("decibels-loud", true) { Framed(Tab.JOURNAL, playing = true) { DecibelsPage(LearnNav(), {}, initial = 105) } },
        Shot("decibels-unweighted", false) { Framed(Tab.JOURNAL) { DecibelsPage(LearnNav(), {}, initial = 135) } },
        Shot("settings", false) { Framed(Tab.SETTINGS) { SettingsPage(set(), {}, {}) } },
        Shot("settings-problem", true) { Framed(Tab.SETTINGS, playing = true) { SettingsPage(set(synced.copy(problem = SyncProblem.UNREACHABLE), Modules(tones = false)), {}, {}) } },
        Shot("activities", false) { Framed(Tab.SETTINGS) { ActivitiesPage(Modules(tones = false), {}, {}) } },
        Shot("language", false) { Framed(Tab.SETTINGS) { LanguagePage(LanguageChoice(if (fr) "fr" else "en") {}, country, {}) } },
        Shot("sync", false) { Framed(Tab.SETTINGS) { SyncPage(synced, null, SyncActions(), JournalActions(), {}) } },
        Shot("sync-off", false) { Framed(Tab.SETTINGS) { SyncPage(SyncState(), null, SyncActions(), JournalActions(), {}) } },
        Shot("sync-problem", true) { Framed(Tab.SETTINGS, playing = true) { SyncPage(synced.copy(problem = SyncProblem.NEWER), w("Nothing new in this file.", "Rien de nouveau dans ce fichier."), SyncActions(), JournalActions(), {}) } },
        Shot("about", false) { Framed(Tab.SETTINGS) { AboutPage("0.9.2", {}, {}, {}) } },
        Shot("about-help", false) { Framed(Tab.SETTINGS) { HelpPage({}, {}) } },
        Shot("about-privacy", false) { Framed(Tab.SETTINGS) { PrivacyPage {} } },
        Shot("about-sources", false) { Framed(Tab.SETTINGS) { SourcesPage {} } },
        Shot("about-credits", false) { Framed(Tab.SETTINGS) { CreditsPage({}) } },
        Shot("about-licence", true) { Framed(Tab.SETTINGS, playing = true) { CreditsPage({}, reading = true) } },
    ) + (0 until INTRO_PAGES).map { p -> Shot("intro-${p + 1}", false) { Framed(null) { Onboarding({}, startPage = p) } } } + updateShots { playing, page -> Framed(Tab.SETTINGS, playing = playing) { page() } }

    private val found get() = FinderDraft(level = 0.3f, coarse = 4000, hz = 4120, searched = true, octave = OctaveCheck.Choice.SAME, side = Side.LEFT, rhythm = Rhythm.STEADY, loudness = 4, bother = 6, name = w("My sound 1", "Mon son 1"))
    private val sounds get() = listOf(
        TinnitusProfile("p1", w("The high one", "L’aigu"), Character.TONE, Side.LEFT, Rhythm.STEADY, 4, 6, listOf(
            PitchMatch("a", "2026-01-04", 4000, Character.TONE, true), PitchMatch("b", "2026-01-11", 4300, Character.TONE, true), PitchMatch("c", "2026-01-20", 4120, Character.TONE, false))),
        TinnitusProfile("p2", "", null, null, null, null, null, emptyList()),
        TinnitusProfile("p3", w("The breath", "Le souffle"), Character.HISS, Side.HEAD, Rhythm.PULSING, 2, 1, listOf(PitchMatch("d", "2026-01-12", 1800, Character.HISS, true))),
    )
    private val synced = SyncState(folderName = "Brume", hasFolder = true, auto = true, lastSyncedAt = 1_768_900_000_000)
    private val country = CountryChoice(null, Country.FR) {}
    private fun set(sync: SyncState = synced, modules: Modules = Modules()) = SettingsState(true, modules, w("Bluetooth headphones, centre", "Casque Bluetooth, centre"), null, sync, LanguageChoice(if (fr) "fr" else "en") {}, country)

    private val rain = Sound.Recorded(Ambience.RAIN); private val brown = Sound.Noise(NoiseColour.BROWN); private val band = Sound.Band(6200, 5)
    private fun w(en: String, french: String) = if (fr) french else en
    private val headphones = Output(OutputKind.BLUETOOTH, null)
    private val late = LocalTime.of(23, 12)
    private val silent = PlayerUi(mix = emptyList(), timerMinutes = 45)
    private val mix = PlayerUi(mix = listOf(MixLayer(brown), MixLayer(rain)), levels = mapOf(brown to 0.4f, rain to 0.25f), playing = true, timerMinutes = 45, timerRemainingMinutes = 38, output = headphones)
    private val three = mix.copy(mix = listOf(MixLayer(Sound.Recorded(Ambience.FIRE)), MixLayer(Sound.Recorded(Ambience.STORM)), MixLayer(band)), timerMinutes = null, timerRemainingMinutes = null)
    private val every = mix.copy(mix = (Sound.all + band).map { MixLayer(it) })
    private val four = mix.copy(mix = listOf(brown, rain, Sound.Recorded(Ambience.FIRE), Sound.Recorded(Ambience.STREAM)).map { MixLayer(it) }, timerMinutes = null, timerUntil = 420, timerRemainingMinutes = 468)
    private val tones = PlayerUi(mode = SoundEngine.Mode.TONES, tones = ToneSettings(pitch = 4000), toneLevel = 0.15f, playing = true, timerMinutes = 45, timerRemainingMinutes = 38)
    private val houses = House.entries.map { it to it.first }
    private fun saved(id: String, name: String, timer: Int?, vararg a: Ambience) = SavedMix(id, name, Mix(a.map { MixLayer(Sound.Recorded(it)) }, timer))
    private val kept = listOf(saved("m1", w("Cabin", "Chalet"), null, Ambience.FIRE, Ambience.STORM, Ambience.CAFE), saved("m2", w("Journey", "Voyage"), 75, Ambience.TRAIN, Ambience.WIND),
        saved("m3", w("Quiet morning", "Matin calme"), 20, Ambience.STREAM, Ambience.BIRDS))
    private val today = LocalDate.of(2026, 1, 20)
    /** Thirty invented days, a few left empty. */
    private val days = listOf(5, 3, 4, 6, 0, 3, 4, 5, 5, 6, 4, 3, 0, 4, 6, 7, 5, 4, 4, 3, 0, 5, 4, 4, 3, 5, 0, 3, 5, 4).mapIndexedNotNull { i, v ->
        if (v == 0) null else CheckIn(today.minusDays(29L - i).toString(), (v + i % 3 - 1).coerceIn(0, 10), v, if (i == 29) w("Quiet evening, soft rain.", "Soirée calme, pluie basse.") + "\n#poor-sleep" else "")
    }
    private val names = w("Brown + Rain", "Brun + Pluie")
    private val house = if (night) House.SLEEP else House.SETTLE

    /** A page as the app frames it, with the bar and the tabs. */
    @Composable private fun Framed(tab: Tab?, playing: Boolean = false, tiles: Boolean = false, content: @Composable () -> Unit) = Shell(tab, {}, playing, {}, {}, tiles, content = content)

    @Composable private fun Home(ui: PlayerUi) = SoundsHome(ui, house, house.first, SoundsNav(mixes = {}, tones = {}))

    @Composable private fun Sheet(content: @Composable BoxScope.() -> Unit) = Box(Modifier.fillMaxSize().background(LocalTokens.current.ground)) { content() }

    @Composable private fun Tiles() = Sheet {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val playing = setOf(0, 2); val sounds = Sound.all
            sounds.chunked(if (scale >= 1.3f) 2 else 3).forEachIndexed { r, line ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    line.forEachIndexed { i, s ->
                        val n = r * line.size + i
                        MotifTile(Motif.of(s), stringResource(s.shortLabel()), if (n in playing) TileState.PLAYING else if (n == 4) TileState.PAUSED else TileState.IDLE, {},
                            Modifier.weight(1f), height = 107.dp)
                    }
                }
            }
        }
    }

    @Composable private fun Controls() = Sheet {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(w("Sounds", "Sons"), style = capped(Type.title, TITLE_CAP))
            Text(w("Too loud? Pause; it stops.", "Trop fort\u202f? Pause\u202f; il s’arrête\u00a0: 4\u00a0000 Hz."), style = Type.body)
            ChoiceRow { listOf(w("Off", "Sans"), "20", "45 min", "90", w("Other", "Autre")).forEach { Choice(it, it == "45 min", {}) } }
            EntryRow(w("Output", "Sortie"), w("Headphones, centre", "Casque, centre"), {})
            SwitchRow(w("Voice", "Voix"), w("A few words, then silence", "Quelques mots, puis le silence"), true, {})
            SwitchRow(w("Buzz at each change", "Vibrer à chaque changement"), null, false, {})
            SecondaryButton(w("Save", "Enregistrer"), {}, Modifier.fillMaxWidth(), enabled = false)
        }
        Column(Modifier.align(Alignment.BottomCenter)) {
            Buttons(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
                first = { PrimaryButton("Pause", {}, it, app.beansontoast.brume.ui.kit.Glyph.PAUSE) }, second = { TooLoud({}, it) })
            TabBar(Tab.SOUNDS, {})
        }
    }
}

/** [content] as a phone set to this language, look and text size shows it. */
@Composable
fun AsSeen(language: String, night: Boolean, scale: Float, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val current = LocalConfiguration.current
    val config = remember { Configuration(current).apply { setLocale(Locale.forLanguageTag(language)) } }
    val localised = remember { context.createConfigurationContext(config) }
    // Texts found by name go through the context: it speaks the same language.
    val speaking = remember { object : ContextWrapper(context) { override fun getResources() = localised.resources } }
    CompositionLocalProvider(LocalContext provides speaking, LocalConfiguration provides config, LocalResources provides localised.resources,
        LocalDensity provides Density(LocalDensity.current.density, scale)) { MotifsTheme(night, content) }
}
