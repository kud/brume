package app.beansontoast.brume.renders

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import app.beansontoast.brume.core.journal.CheckIn
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.core.sound.MixLayer
import app.beansontoast.brume.core.sound.NoiseColour
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.ui.SoundsScreen
import app.beansontoast.brume.ui.SoundsSheet
import app.beansontoast.brume.core.sound.SoundEngine
import app.beansontoast.brume.core.sound.ToneSettings
import app.beansontoast.brume.playback.Output
import app.beansontoast.brume.playback.OutputKind
import app.beansontoast.brume.playback.PlayerUi
import app.beansontoast.brume.playback.Status
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.beansontoast.brume.sync.SyncProblem
import app.beansontoast.brume.sync.SyncState
import app.beansontoast.brume.ui.SyncActions
import app.beansontoast.brume.ui.SyncSettings
import app.beansontoast.brume.ui.LearnScreen
import app.beansontoast.brume.ui.LanguageChoice
import app.beansontoast.brume.ui.LanguageSettings
import app.beansontoast.brume.ui.FnFrame
import app.beansontoast.brume.ui.BrumeTheme
import app.beansontoast.brume.ui.JournalScreen
import app.beansontoast.brume.ui.ListenActions
import app.beansontoast.brume.ui.Scene
import app.beansontoast.brume.ui.SoloScene
import app.beansontoast.brume.ui.TonesScreen
import app.beansontoast.brume.ui.Meditation
import app.beansontoast.brume.ui.MeditationSession
import app.beansontoast.brume.ui.MeditationSetup
import app.beansontoast.brume.ui.BreathSession
import app.beansontoast.brume.ui.BreathSetup
import app.beansontoast.brume.ui.BreatheScreen
import app.beansontoast.brume.ui.MeditateScreen
import app.beansontoast.brume.voice.Voice
import app.beansontoast.brume.ui.ModuleSettings
import app.beansontoast.brume.Modules
import app.beansontoast.brume.core.breath.BreathPlan
import app.beansontoast.brume.core.breath.Pattern
import app.beansontoast.brume.core.breath.Technique
import app.beansontoast.brume.core.breath.Variant
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.time.LocalDate
import java.util.zip.CRC32
import java.util.zip.DeflaterOutputStream

/**
 * Local design renders, invented data only (pastille's RedesignRenders). Run only with
 * BRUME_RENDERS=<dir>: `BRUME_RENDERS=/tmp/shots ./gradlew :app:testDebugUnitTest --tests '*Renders*'`.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h780dp-xxhdpi")
class Renders(private val shot: String) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Before fun only() = assumeTrue(System.getenv("BRUME_RENDERS") != null)

    private val today = LocalDate.of(2026, 1, 20)
    private val invented = listOf(
        CheckIn("2026-01-20", 5, 3, "Calm evening, rain at low level."),
        CheckIn("2026-01-19", 6, 5),
        CheckIn("2026-01-18", 4, 2, "Quiet day."),
        CheckIn("2026-01-17", 7, 6, "Loud restaurant at lunch."),
    )

    private val idle = PlayerUi(NoiseColour.PINK, Ambience.RAIN, 0.3f, 0.45f)
    private val playing = PlayerUi(NoiseColour.BROWN, Ambience.RAIN, 0.35f, 0.25f, playing = true, timerMinutes = 45, timerRemainingMinutes = 38)

    private val tones = PlayerUi(mode = SoundEngine.Mode.TONES, tones = ToneSettings(pitch = 6200, trims = listOf(1f, 0.85f, 0.7f, 0.6f)))

    // Three layers, each at its own level; the pink noise turned two steps soft (invented).
    private val mixed = PlayerUi(
        mix = listOf(MixLayer(Sound.Noise(NoiseColour.PINK), -0.2f), MixLayer(Sound.Recorded(Ambience.RAIN)), MixLayer(Sound.Recorded(Ambience.CAFE))),
        levels = mapOf(Sound.Noise(NoiseColour.PINK) to 0.3f, Sound.Recorded(Ambience.RAIN) to 0.5f, Sound.Recorded(Ambience.CAFE) to 0.2f),
        playing = true, timerMinutes = 45, timerRemainingMinutes = 38,
    )

    // Six layers, so the mixer pages (invented).
    private val many = PlayerUi(
        mix = listOf(Sound.Noise(NoiseColour.BROWN), Sound.Recorded(Ambience.RAIN), Sound.Recorded(Ambience.SEA), Sound.Recorded(Ambience.WIND),
            Sound.Recorded(Ambience.BIRDS), Sound.Recorded(Ambience.FIRE)).map { MixLayer(it) },
        levels = emptyMap(),
    )

    @Test fun render() = when (shot) {
        "mixer-night" -> shoot(dark = true, night = true) { SoundsScreen(mixed, ListenActions(), onBack = {}) }
        "mixer-one-day" -> shoot(dark = false, night = false) { SoundsScreen(PlayerUi(NoiseColour.BROWN, null, playing = true), ListenActions(), onBack = {}) }
        "mixer-one-recording-night" -> shoot(dark = true, night = true) { SoundsScreen(PlayerUi(null, Ambience.RAIN, playing = true), ListenActions(), onBack = {}) }
        "mixer-day" -> shoot(dark = false, night = false) { SoundsScreen(mixed, ListenActions(), onBack = {}) }
        "mixer-first-visit-day" -> shoot(dark = false, night = false) { SoundsScreen(idle, ListenActions(), onBack = {}, hint = true) }
        "mixer-add-sheet-night" -> shoot(dark = true, night = true) { SoundsScreen(mixed, ListenActions(), onBack = {}, sheet = SoundsSheet.ADD) }
        "mixer-ears-sheet-day" -> shoot(dark = false, night = false) { SoundsScreen(mixed, ListenActions(), onBack = {}, sheet = SoundsSheet.EARS) }
        "mixer-many-day" -> shoot(dark = false, night = false) { SoundsScreen(many, ListenActions(), onBack = {}) }
        "journal-note-sheet-night" -> shoot(dark = true, night = true) { JournalScreen(invented, 4 * 3600 + 25 * 60, today, null, { _, _, _ -> }, {}, noteOpen = true) }
        "mixer-empty-dark" -> shoot(dark = true, night = false) { SoundsScreen(PlayerUi(mix = emptyList()), ListenActions(), onBack = {}) }
        "listen-mix-day" -> shoot(dark = false, night = false) { SoloScene(Scene.SETTLE, mixed, ListenActions()) }
        "listen-idle-night" -> shoot(dark = true, night = true) { SoloScene(Scene.SETTLE, idle, ListenActions()) }
        "listen-playing-night" -> shoot(dark = true, night = true) { SoloScene(Scene.SETTLE, playing, ListenActions()) }
        "listen-idle-day" -> shoot(dark = false, night = false) { SoloScene(Scene.SETTLE, idle, ListenActions()) }
        "listen-playing-day" -> shoot(dark = false, night = false) { SoloScene(Scene.SETTLE, playing, ListenActions()) }
        "listen-empty-dark" -> shoot(dark = true, night = false) { SoloScene(Scene.SETTLE, PlayerUi(mix = emptyList()), ListenActions()) }
        "listen-stopped-dark" -> shoot(dark = true, night = false) { SoloScene(Scene.SETTLE, idle.copy(status = Status.TOO_LOUD), ListenActions()) }
        "listen-tones-night" -> shoot(dark = true, night = true) { TonesScreen(tones.copy(playing = true), ListenActions()) }
        "listen-tones-day" -> shoot(dark = false, night = false) { TonesScreen(tones, ListenActions()) }
        "balance-listen-night" -> shoot(dark = true, night = true) { SoloScene(Scene.SETTLE, playing.copy(balance = -0.3f, output = Output(OutputKind.BLUETOOTH, "WH-1000XM4")), ListenActions()) }
        "balance-listen-day" -> shoot(dark = false, night = false) { SoloScene(Scene.SETTLE, idle.copy(balance = 1f, output = Output(OutputKind.WIRED, null)), ListenActions()) }
        "balance-tones-night" -> shoot(dark = true, night = true) { TonesScreen(tones.copy(playing = true, balance = 0.6f, output = Output(OutputKind.BLUETOOTH, "Sleep Buds")), ListenActions()) }
        "balance-tones-day" -> shoot(dark = false, night = false) { TonesScreen(tones.copy(output = Output(OutputKind.SPEAKER, null)), ListenActions()) }
        "journal-day" -> shoot(dark = false, night = false) { JournalScreen(invented, 4 * 3600 + 25 * 60, today, null, { _, _, _ -> }, {}) }
        "journal-night" -> shoot(dark = true, night = true) { JournalScreen(invented, 4 * 3600 + 25 * 60, today, null, { _, _, _ -> }, {}) }
        "journal-empty-dark" -> shoot(dark = true, night = false) { JournalScreen(emptyList(), 0, today, null, { _, _, _ -> }, {}) }
        "about-night" -> shoot(dark = true, night = true) { LearnScreen() }
        "listen-playing-open-day" -> shoot(dark = false, night = false) { SoloScene(Scene.SETTLE, playing, ListenActions()) }
        "about-day" -> shoot(dark = false, night = false) { LearnScreen() }
        "about-language-night" -> shoot(dark = true, night = true) { Column(Modifier.padding(horizontal = 20.dp)) { LanguageSettings(LanguageChoice("en") {}) } }
        "about-language-day" -> shoot(dark = false, night = false) { Column(Modifier.padding(horizontal = 20.dp)) { LanguageSettings(LanguageChoice("") {}) } }
        "balance-centre-night" -> shoot(dark = true, night = true) { SoloScene(Scene.SETTLE, playing.copy(balance = 0f, output = Output(OutputKind.WIRED, null)), ListenActions()) }
        "sync-night" -> shoot(dark = true, night = true) { syncShot() }
        "sync-day" -> shoot(dark = false, night = false) { syncShot() }
        "sync-off-day" -> shoot(dark = false, night = false) { Column(Modifier.padding(horizontal = 20.dp)) { SyncSettings(SyncState(), null, SyncActions()) } }
        "sync-problem-night" -> shoot(dark = true, night = true) {
            Column(Modifier.padding(horizontal = 20.dp)) { SyncSettings(SyncState("Brume", true, true, null, SyncProblem.UNREACHABLE), null, SyncActions()) }
        }
        "screens-listen" -> shoot(dark = true, night = true) { SoloScene(Scene.SETTLE, idle, ListenActions()) }
        "screens-breath" -> shoot(dark = true, night = true) { breathe(BreathSetup(), soundName = "Pink noise") }
        "screens-tones" -> shoot(dark = true, night = true) { TonesScreen(tones, ListenActions()) }
        "screens-journal" -> shoot(dark = true, night = true) { JournalScreen(invented, 4 * 3600 + 25 * 60, today, null, { _, _, _ -> }, {}) }
        "screens-about" -> shoot(dark = true, night = true) { LearnScreen() }
        "modules-night" -> shoot(dark = true, night = true) { Column(Modifier.padding(horizontal = 20.dp)) { ModuleSettings(Modules(), {}) } }
        "modules-day" -> shoot(dark = false, night = false, Modules(tones = false)) { Column(Modifier.padding(horizontal = 20.dp)) { ModuleSettings(Modules(tones = false), {}) } }
        "breath-setup-night" -> shoot(dark = true, night = true) { breathe(BreathSetup(), soundName = "Pink noise") }
        "breath-setup-day" -> shoot(dark = false, night = false) { breathe(BreathSetup(Technique.FOUR_SEVEN_EIGHT, minutes = 2, sound = true), soundName = "Rain") }
        "breath-setup-nosound-day" -> shoot(dark = false, night = false, Modules(tones = false, meditation = false)) { breathe(BreathSetup(Technique.BOX, minutes = 10), soundName = null) }
        "breath-in-night" -> bare(dark = true, night = true) { session(Technique.LONG_OUT.pattern(), 5, 2.6) }
        "breath-hold-night" -> bare(dark = true, night = true) { session(Technique.FOUR_SEVEN_EIGHT.pattern(Variant.STANDARD), 4, 7.0) }
        "breath-out-night" -> bare(dark = true, night = true) { session(Technique.LONG_OUT.pattern(), 5, 7.5) }
        "breath-in-day" -> bare(dark = false, night = false) { session(Technique.BOX.pattern(Variant.STANDARD), 3, 3.4, night = false) }
        "breath-out-day" -> bare(dark = false, night = false) { session(Technique.BOX.pattern(Variant.STANDARD), 3, 61.0 + 5.0 + 2.5, night = false) }
        "breath-still-night" -> bare(dark = true, night = true) { session(Technique.LONG_OUT.pattern(), 5, 2.6, still = true) }
        "breath-done-night" -> bare(dark = true, night = true) { session(Technique.LONG_OUT.pattern(), 3, 180.0) }
        "calm-meditate-night" -> shoot(dark = true, night = true) { meditate(MeditationSetup(), soundName = "Pink noise") }
        "calm-meditate-day" -> shoot(dark = false, night = false) { meditate(MeditationSetup(Meditation.TIMER, 15, sound = true), soundName = "Rain") }
        "calm-only-meditate-day" -> shoot(dark = false, night = false, Modules(breath = false)) { meditate(MeditationSetup(Meditation.BODY), soundName = null) }
        "med-sounds-night" -> bare(dark = true, night = true) { med(MeditationSetup(Meditation.SOUNDS), 80.0) }
        "med-sounds-day" -> bare(dark = false, night = false) { med(MeditationSetup(Meditation.SOUNDS), 80.0, night = false) }
        "med-body-first-night" -> bare(dark = true, night = true) { med(MeditationSetup(Meditation.BODY), 12.0) }
        "med-breath-still-night" -> bare(dark = true, night = true) { med(MeditationSetup(Meditation.BREATH), 140.0, still = true) }
        "med-timer-settle-night" -> bare(dark = true, night = true) { med(MeditationSetup(Meditation.TIMER, 10), 12.0) }
        "med-timer-middle-night" -> bare(dark = true, night = true) { med(MeditationSetup(Meditation.TIMER, 10), 260.0) }
        "med-timer-return-day" -> bare(dark = false, night = false) { med(MeditationSetup(Meditation.TIMER, 10), 590.0, night = false) }
        "med-done-night" -> bare(dark = true, night = true) { med(MeditationSetup(Meditation.SOUNDS), 300.0) }
        "modules-calm-night" -> shoot(dark = true, night = true) { Column(Modifier.padding(horizontal = 20.dp)) { ModuleSettings(Modules(), {}) } }
        "modules-calm-day" -> shoot(dark = false, night = false, Modules(breath = false)) { Column(Modifier.padding(horizontal = 20.dp)) { ModuleSettings(Modules(breath = false), {}) } }
        else -> if (shot.startsWith("breath-frame-")) bare(dark = true, night = true) {
            session(Technique.LONG_OUT.pattern(), 3, shot.removePrefix("breath-frame-").toInt() * 0.5)
        } else error(shot)
    }

    @Composable private fun syncShot() = Column(Modifier.padding(horizontal = 20.dp)) {
        SyncSettings(SyncState("Brume", hasFolder = true, auto = true, lastSyncedAt = 1_768_941_600_000), "Imported. Days added or updated: 4. Listening sessions added: 9.", SyncActions(), java.time.ZoneOffset.UTC)
    }

    /** Respirer with its pace, length and voice sheet open, the orb's clock fixed. */
    @Composable private fun breathe(breath: BreathSetup, soundName: String?) =
        BreatheScreen(breath, {}, {}, soundName = soundName, previewAt = 2.0, options = true)

    /** Méditer with its options sheet open, the orb's clock fixed. */
    @Composable private fun meditate(med: MeditationSetup, soundName: String?) =
        MeditateScreen(med, soundName, Voice.State.IDLE, {}, {}, previewAt = 2.0, options = true)

    @Composable private fun med(setup: MeditationSetup, at: Double, still: Boolean = false, night: Boolean = true) =
        MeditationSession(setup.copy(haptics = false), 0L, night, onEnd = {}, elapsed = at, still = still)

    @Composable private fun session(pattern: Pattern, length: Int, at: Double, still: Boolean = false, night: Boolean = true) =
        BreathSession(BreathPlan.of(pattern, length), 0L, night, haptics = false, onEnd = {}, elapsed = at, still = still)

    private fun bare(dark: Boolean, night: Boolean, content: @Composable () -> Unit) = capture { BrumeTheme(dark = dark, night = night) { content() } }

    private fun shoot(dark: Boolean, night: Boolean, modules: Modules = Modules(), content: @Composable () -> Unit) =
        capture { BrumeTheme(dark = dark, night = night) { FnFrame(onClose = {}) { content() } } }

    private fun capture(content: @Composable () -> Unit) {
        compose.setContent { content() }
        compose.waitForIdle()
        val bitmap = compose.runOnUiThread {
            val v = compose.activity.window.decorView
            Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { v.draw(Canvas(it)) }
        }
        writePng(bitmap, File(System.getenv("BRUME_RENDERS")!!, "brume-$shot.png"))
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun shots() = listOf(
            "mixer-night", "mixer-day", "mixer-one-day", "mixer-one-recording-night", "mixer-first-visit-day", "mixer-empty-dark", "mixer-add-sheet-night", "journal-note-sheet-night", "mixer-ears-sheet-day", "mixer-many-day", "listen-mix-day",
            "listen-idle-night", "listen-playing-night", "listen-idle-day", "listen-playing-day", "listen-empty-dark", "listen-stopped-dark", "listen-tones-night", "listen-tones-day",
            "journal-day", "journal-night", "journal-empty-dark", "about-night", "about-day", "listen-playing-open-day",
            "sync-night", "sync-day", "sync-off-day", "sync-problem-night",
            "balance-listen-night", "balance-listen-day", "balance-tones-night", "balance-tones-day",
            "about-language-night", "about-language-day", "balance-centre-night",
            "screens-listen", "screens-breath", "screens-tones", "screens-journal", "screens-about",
            "modules-night", "modules-day", "breath-setup-night", "breath-setup-day", "breath-setup-nosound-day",
            "breath-in-night", "breath-hold-night", "breath-out-night", "breath-in-day", "breath-out-day", "breath-still-night", "breath-done-night",
            "calm-meditate-night", "calm-meditate-day", "calm-only-meditate-day", "med-sounds-night", "med-sounds-day", "med-body-first-night",
            "med-breath-still-night", "med-timer-settle-night", "med-timer-middle-night", "med-timer-return-day", "med-done-night",
            "modules-calm-night", "modules-calm-day",
        ).plus((0 until 20).map { "breath-frame-%02d".format(it) }).map { arrayOf<Any>(it) }
    }
}

/** A plain PNG writer, not Bitmap.compress, to keep one native path out of a JVM that aborts easily. */
internal fun writePng(bitmap: Bitmap, file: File) {
    val w = bitmap.width; val h = bitmap.height
    val px = IntArray(w * h).also { bitmap.getPixels(it, 0, w, 0, 0, w, h) }
    val raw = ByteArrayOutputStream()
    DeflaterOutputStream(raw).use { d ->
        val row = ByteArray(1 + w * 4)
        for (y in 0 until h) {
            row[0] = 0
            for (x in 0 until w) {
                val a = px[y * w + x]; val i = 1 + x * 4
                row[i] = (a shr 16).toByte(); row[i + 1] = (a shr 8).toByte(); row[i + 2] = a.toByte(); row[i + 3] = (a ushr 24).toByte()
            }
            d.write(row)
        }
    }
    file.parentFile?.mkdirs()
    DataOutputStream(file.outputStream().buffered()).use { o ->
        o.write(byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 13, 10, 26, 10))
        val hd = ByteArrayOutputStream().also { DataOutputStream(it).apply { writeInt(w); writeInt(h); writeByte(8); writeByte(6); writeByte(0); writeByte(0); writeByte(0) } }
        fun chunk(t: String, data: ByteArray) {
            val tb = t.toByteArray(); o.writeInt(data.size); o.write(tb); o.write(data)
            o.writeInt(CRC32().apply { update(tb); update(data) }.value.toInt())
        }
        chunk("IHDR", hd.toByteArray()); chunk("IDAT", raw.toByteArray()); chunk("IEND", ByteArray(0))
    }
}
