package app.beansontoast.brume.renders

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import app.beansontoast.brume.Modules
import app.beansontoast.brume.R
import app.beansontoast.brume.core.breath.*
import app.beansontoast.brume.core.finder.*
import app.beansontoast.brume.core.finder.Character
import app.beansontoast.brume.core.journal.CheckIn
import app.beansontoast.brume.core.learn.Learn
import app.beansontoast.brume.core.region.Country
import app.beansontoast.brume.core.sound.*
import app.beansontoast.brume.playback.PlayerUi
import app.beansontoast.brume.sync.SyncState
import app.beansontoast.brume.ui.*
import app.beansontoast.brume.ui.launch.TitleCard
import app.beansontoast.brume.update.*
import app.beansontoast.brume.voice.Voice
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/**
 * Every screen in one matrix, on invented data: English and French, day and night, normal and large text.
 * Lives on the throwaway renders branch only. One case walks every screen, so eight cases make the set.
 * `BRUME_RENDERS=<dir> ./gradlew :app:testGithubDebugUnitTest --tests '*MatrixRenders*'`.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h780dp-xhdpi")
class MatrixRenders(private val case: String) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Before fun only() = assumeTrue(System.getenv("BRUME_RENDERS") != null)

    private val fr = case.startsWith("fr")
    private val night = "-night" in case
    private val scale = if (case.endsWith("x2")) 2f else if (case.endsWith("large")) 1.3f else 1f
    private fun t(en: String, french: String) = if (fr) french else en

    private val today = LocalDate.of(2026, 1, 20)
    private val pair = PlayerUi(NoiseColour.BROWN, Ambience.RAIN, 0.3f, 0.45f)
    private val mix = PlayerUi(
        mix = listOf(MixLayer(Sound.Noise(NoiseColour.PINK), -0.2f), MixLayer(Sound.Recorded(Ambience.RAIN)), MixLayer(Sound.Recorded(Ambience.CAFE))),
        levels = mapOf(Sound.Noise(NoiseColour.PINK) to 0.3f, Sound.Recorded(Ambience.RAIN) to 0.5f, Sound.Recorded(Ambience.CAFE) to 0.2f),
        playing = true, timerMinutes = 45, timerRemainingMinutes = 38,
    )
    private val tones = PlayerUi(mode = SoundEngine.Mode.TONES, tones = ToneSettings(pitch = 6200, trims = listOf(1f, 0.85f, 0.7f, 0.6f)),
        toneLevel = 0.2f, playing = true, timerMinutes = 20, timerRemainingMinutes = 12)
    private val week = listOf(
        CheckIn("2026-01-20", 5, 3, t("Calm evening, rain at low level.", "Soirée calme, pluie basse.") + "\n#poor-sleep"),
        CheckIn("2026-01-19", 6, 5, t("Loud restaurant at lunch.", "Repas bruyant à midi.") + "\n#caffeine #stress"),
        CheckIn("2026-01-18", 4, 2),
    )
    private val profile = TinnitusProfile(id = "p1", name = t("Evening whistle", "Sifflement du soir"), character = Character.TONE,
        side = Side.BOTH, rhythm = Rhythm.STEADY, loudness = 4, bother = 3,
        matches = listOf(PitchMatch("m1", "2026-01-03", 4200, Character.TONE, true), PitchMatch("m2", "2026-01-06", 4760, Character.TONE, true),
            PitchMatch("m3", "2026-01-09", 4490, Character.HISS, false)))
    private val profiles = listOf(profile, profile.copy(id = "p2", name = t("Soft hiss", "Souffle léger"), matches = profile.matches.take(1)))
    private val searching = FinderDraft(ear = Ear.LEFT, level = 0.3f, coarse = 4000, hz = 4490, searched = true)
    private val band = profile.comfort!!.let { Sound.Band(it.centre, it.widthTenths) }
    private val update = Update(AppVersion(0, 4, 0, 31), "v0.4.0-dev.31", ReleaseAsset("brume-0.4.0-dev.31-debug.apk", "https://example.invalid/a.apk", null, 1L), ByteArray(32))
    private val mixName = t("Pink + Rain", "Rose + Pluie")

    @Composable private fun root(title: Int, land: Land = Land.SKY, c: @Composable () -> Unit) = FnFrame(onClose = {}, title = stringResource(title), land = land, content = c)
    @Composable private fun page(title: String, land: Land = Land.SKY, c: @Composable () -> Unit) = FnFrame(onClose = null, onBack = {}, title = title, land = land, content = c)
    @Composable private fun page(title: Int, land: Land = Land.SKY, c: @Composable () -> Unit) = page(stringResource(title), land, c)
    @Composable private fun scene(s: Scene, ui: PlayerUi) = root(s.title, if (s == Scene.TONES) Land.SKY else Land.QUIET) { SoloScene(s, ui, ListenActions()) }
    @Composable private fun breathe(b: BreathSetup, options: Boolean = false, at: Int = 0) = root(Fn.BREATHE.title, Land.QUIET) {
        BreatheScreen(b, {}, {}, soundName = mixName, voice = Voice.State.READY, previewAt = 1.5, options = options, optionsPage = at) }
    @Composable private fun sit(m: MeditationSetup, options: Boolean = false) = root(Fn.MEDITATE.title) {
        MeditateScreen(m, mixName, Voice.State.READY, {}, {}, previewAt = 4.0, options = options) }
    @Composable private fun session(b: BreathSetup, at: Double) = BreathSession(b.plan(), 0L, night, haptics = false, onEnd = {}, elapsed = at, still = false)
    @Composable private fun med(m: MeditationSetup, at: Double) = MeditationSession(m.copy(haptics = false), 0L, night, onEnd = {}, elapsed = at, still = false)
    @Composable private fun settings(sheet: SettingsSheet?) = root(Fn.SETTINGS.title) {
        SettingsScreen(true, {}, {}, sync = SyncState(folderName = "Brume", hasFolder = true, auto = true, lastSyncedAt = 1_768_900_000_000),
            language = LanguageChoice(if (fr) "fr" else "en") {}, country = CountryChoice(null, if (fr) Country.FR else Country.UK) {}, sheet = sheet) }
    @Composable private fun finder(place: FinderPlace, list: List<TinnitusProfile> = profiles) = root(Fn.EAR.title) { FinderScreen(list, FinderActions(), onBack = {}, start = place) }
    @Composable private fun learn(p: Int, doctor: Boolean = false, db: Int? = null) = root(Fn.LEARN.title) {
        if (db != null) LearnScreen(startPage = p, still = true, loudnessAt = db) else LearnScreen(startPage = p, still = true, doctorOpen = doctor) }

    @Composable private fun topic(n: Int) = topicName(androidx.compose.ui.platform.LocalContext.current, n)
    private val box = BreathSetup(Technique.BOX)
    private val screens: List<Pair<String, @Composable () -> Unit>> = buildList {
        fun s(name: String, c: @Composable () -> Unit) = add("%02d-%s".format(size + 1, name) to c)
        s("title-card") { TitleCard() }
        for (p in 0 until INTRO_PAGES) s("intro-${p + 1}") { Onboarding(onFinish = {}, startPage = p) }
        s("home") { HomeScreen(Modules().fns(), onOpen = {}) }
        s("home-playing") { HomeScreen(Modules().fns(), onOpen = {}, mini = { MiniPlayer(mixName, onPause = {}) }) }
        s("sleep-first-visit") { scene(Scene.SLEEP, PlayerUi(mix = emptyList())) }
        s("sleep-ready") { scene(Scene.SLEEP, pair.copy(timerMinutes = 45)) }
        s("settle-playing-three-layers") { scene(Scene.SETTLE, mix) }
        s("mixer") { page(R.string.scene_sounds) { SoundsScreen(mix, ListenActions(), onBack = {}) } }
        s("mixer-add-sheet") { page(R.string.scene_sounds) { SoundsScreen(mix, ListenActions(), onBack = {}, sheet = SoundsSheet.ADD) } }
        s("mixer-ears-sheet") { page(R.string.scene_sounds) { SoundsScreen(mix, ListenActions(), onBack = {}, sheet = SoundsSheet.EARS) } }
        s("mixer-comfort-layer") { page(R.string.scene_sounds) {
            SoundsScreen(PlayerUi(mix = listOf(MixLayer(Sound.Noise(NoiseColour.PINK)), MixLayer(band)), levels = mapOf(Sound.Noise(NoiseColour.PINK) to 0.3f, band to 0.25f)), ListenActions(), onBack = {}) } }
        s("breathe") { breathe(box) }
        s("breathe-options-rhythm") { breathe(box, options = true) }
        s("breathe-options-session") { breathe(box, options = true, at = 1) }
        s("breathe-before-you-start") { BreathPrelude(BreathSetup(Technique.FOUR_SEVEN_EIGHT), safety = true, onStart = {}, onBack = {}) }
        s("breathe-safety") { BreathPrelude(BreathSetup(Technique.FOUR_SEVEN_EIGHT), safety = true, onStart = {}, onBack = {}, startStep = 1) }
        s("breathe-session-in") { session(box, 2.0) }
        s("breathe-session-hold") { session(box, 5.0) }
        s("breathe-session-out") { session(box, 7.0) }
        s("breathe-session-done") { session(BreathSetup(Technique.LONG_OUT, minutes = 3), 100000.0) }
        s("meditate") { sit(MeditationSetup()) }
        s("meditate-options") { sit(MeditationSetup(), options = true) }
        s("meditate-session") { med(MeditationSetup(Meditation.SOUNDS, 5), 143.0) }
        s("meditate-done") { med(MeditationSetup(Meditation.SOUNDS, 5), 100000.0) }
        s("tones-playing") { scene(Scene.TONES, tones) }
        s("tones-setup-session") { page(R.string.tab_tones) { TonesScreen(tones, ListenActions()) } }
        s("tones-setup-pitch") { page(R.string.tab_tones) { TonesScreen(tones, ListenActions(), startPage = 1) } }
        s("tones-setup-balance") { page(R.string.tab_tones) { TonesScreen(tones, ListenActions(), startPage = 2) } }
        s("tones-how") { page(R.string.tones_how) { TonesHowScreen {} } }
        s("finder-home-empty") { finder(FinderPlace.Home, emptyList()) }
        s("finder-home") { finder(FinderPlace.Home) }
        FinderStep.entries.forEach { step -> s("finder-step-${step.name.lowercase()}") {
            finder(FinderPlace.Journey(step, searching.copy(side = Side.LEFT, rhythm = Rhythm.STEADY, loudness = 4, octave = OctaveCheck.Choice.SAME))) } }
        s("finder-profile") { finder(FinderPlace.Profile("p1")) }
        s("journal-empty") { root(Fn.JOURNAL.title) { JournalScreen(emptyList(), 0, today, null, { _, _, _ -> }, {}) } }
        s("journal-saved") { root(Fn.JOURNAL.title) { JournalScreen(week, 4 * 3600 + 25 * 60, today, stringResource(R.string.journal_saved), { _, _, _ -> }, {}) } }
        s("journal-note-sheet") { root(Fn.JOURNAL.title) { JournalScreen(week, 4 * 3600 + 25 * 60, today, null, { _, _, _ -> }, {}, noteOpen = true) } }
        s("learn-tips") { learn(0) }
        s("learn-library") { learn(1) }
        s("learn-decibels-conversation") { learn(2) }
        s("learn-decibels-concert") { learn(2, db = 100) }
        s("learn-doctor-sheet") { learn(0, doctor = true) }
        s("learn-topic") { page(topic(3)) { LearnTopicScreen(3, {}, {}) } }
        s("learn-card") { page(topic(3)) { LearnCardScreen(Learn.card("c3_1")!!, "", {}, onNext = {}) } }
        s("learn-card-help") { page(topic(6)) { LearnCardScreen(Learn.card("c6_3")!!, "", {}, onNext = {}) } }
        for (p in 0..2) s("about-${p + 1}") { page(R.string.about_brume) { AboutScreen("0.1.0", startPage = p) } }
        s("settings") { settings(null) }
        SettingsSheet.entries.forEach { sheet -> s("settings-${sheet.name.lowercase()}-sheet") { settings(sheet) } }
        s("update-sheet") { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            QuietSheet(true, {}, stringResource(R.string.update_title)) { UpdateSheetContent("0.4.0-dev.30", UpdateState.Available(update), {}, {}, {}, {}) } } }
    }

    @Test fun render() {
        // As Android does for a phone, or an app, in this language: dates follow it too.
        java.util.Locale.setDefault(if (fr) java.util.Locale.FRANCE else java.util.Locale.UK)
        RuntimeEnvironment.setQualifiers((if (fr) "fr" else "en") + "-w360dp-h780dp-xhdpi")
        // At twice the size only the doors in: the app is designed to 1.3 (FitTest), Android goes to 2.
        val shown = if (scale == 2f) screens.filter { (n, _) -> listOf("home", "sleep-ready", "mixer", "journal-saved", "breathe", "settings", "intro-4").any { n.substringAfter('-') == it } } else screens
        var index by mutableIntStateOf(0)
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, scale), LocalCountry provides (if (fr) Country.FR else Country.UK)) {
                BrumeTheme(dark = night, night = night) { key(index) { shown[index].second() } }
            }
        }
        for (i in shown.indices) {
            index = i
            compose.waitForIdle()
            val bitmap = compose.runOnUiThread {
                val v = compose.activity.window.decorView
                Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { v.draw(Canvas(it)) }
            }
            writePng(bitmap, File(System.getenv("BRUME_RENDERS")!!, "matrix/${shown[i].first}/$case.png"))
        }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun cases() = listOf("en", "fr").flatMap { l -> listOf("day", "night").flatMap { n -> listOf("normal", "large").map { "$l-$n-$it" } } }
            .plus(listOf("fr-day-x2", "fr-night-x2")).map { arrayOf<Any>(it) }
    }
}
