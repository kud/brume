package app.beansontoast.brume.playback

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import androidx.core.content.ContextCompat
import app.beansontoast.brume.core.export.ExportFormat
import app.beansontoast.brume.core.journal.EndedBy
import app.beansontoast.brume.core.journal.ListeningSession
import app.beansontoast.brume.core.sound.Ambience
import app.beansontoast.brume.core.sound.Loop
import app.beansontoast.brume.core.sound.Mix
import app.beansontoast.brume.core.sound.MixLayer
import app.beansontoast.brume.core.sound.Sound
import app.beansontoast.brume.core.sound.Tone
import app.beansontoast.brume.core.sound.Balance
import app.beansontoast.brume.core.sound.LevelRules
import app.beansontoast.brume.core.sound.NoiseColour
import app.beansontoast.brume.core.sound.SoundEngine
import app.beansontoast.brume.core.sound.SoundEngine.Command
import app.beansontoast.brume.core.sound.SoundEngine.Mode
import app.beansontoast.brume.core.sound.TonePattern
import app.beansontoast.brume.core.sound.ToneSettings
import app.beansontoast.brume.data.Journal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.ceil

/** Why playback last stopped on its own, shown once under the controls. Never a colour. */
enum class Status { TOO_LOUD, ROUTE, FOCUS, TIMER }

data class PlayerUi(
    /** The mix: any number of layers, each sound at most once, in the order they were added. */
    val mix: List<MixLayer> = listOf(MixLayer(Sound.Noise(NoiseColour.PINK))),
    /** Each sound's percentage, 0..1, heard only while several play together. On this phone only: never synced. */
    val levels: Map<Sound, Float> = emptyMap(),
    val playing: Boolean = false,
    val timerMinutes: Int? = null,
    val timerRemainingMinutes: Int? = null,
    val status: Status? = null,
    val mode: Mode = Mode.SOUNDS,
    val tones: ToneSettings = ToneSettings(),
    /** -1 left only .. 0 centre .. +1 right only; see [Balance]. Per output device, never synced. */
    val balance: Float = Balance.CENTRE,
    /** Where the sound plays now; null until the first read. */
    val output: Output? = null,
    /** True while the soundscape is gently exhaling after Pause, before reaching silence. */
    val pausing: Boolean = false,
) {
    /** The two-layer form the renders and older screens were written against. */
    constructor(
        noise: NoiseColour?, ambience: Ambience?,
        noiseLevel: Float = LevelRules.FULL, ambienceLevel: Float = LevelRules.FULL,
        playing: Boolean = false, timerMinutes: Int? = null, timerRemainingMinutes: Int? = null, status: Status? = null,
        mode: Mode = Mode.SOUNDS, tones: ToneSettings = ToneSettings(),
        balance: Float = Balance.CENTRE, output: Output? = null,
    ) : this(
        listOfNotNull(noise?.let { MixLayer(Sound.Noise(it)) }, ambience?.let { MixLayer(Sound.Recorded(it)) }),
        listOfNotNull(noise?.let { Sound.Noise(it) to noiseLevel }, ambience?.let { Sound.Recorded(it) to ambienceLevel }).toMap(),
        playing, timerMinutes, timerRemainingMinutes, status, mode, tones, balance, output,
    )

    val sounds: List<Sound> get() = mix.map { it.sound }
    /** Percentages balance sounds against each other: with one sound there is nothing to set. */
    val balanced: Boolean get() = mix.size > 1
    /** The level a sound plays at: its percentage in a mix, full when it is alone. */
    fun level(sound: Sound): Float = if (balanced) levels[sound] ?: LevelRules.FULL else LevelRules.FULL
    fun tone(sound: Sound): Float = mix.firstOrNull { it.sound == sound }?.tone ?: Tone.DEFAULT
    /** The first noise and the first recording, for the art and the texture that draw one of each. */
    val noise: NoiseColour? get() = sounds.firstNotNullOfOrNull { (it as? Sound.Noise)?.colour }
    val ambience: Ambience? get() = sounds.firstNotNullOfOrNull { (it as? Sound.Recorded)?.ambience }
    val hasSound get() = mode == Mode.TONES || mix.isNotEmpty()
}

/**
 * The app side of the sound: holds the user's choices, drives [SoundEngine] and starts the
 * foreground service that pumps it. It never touches the system volume, which alone sets the loudness.
 */
class Player(
    private val context: Context,
    private val journal: Journal,
    private val scope: CoroutineScope,
    /**
     * A television has no sliders, so every sound plays at 100 % there; percentages set on the phone
     * screens are neither used nor written. The tones have no television screen, so Play always means
     * the mix shown there.
     */
    private val television: Boolean = false,
) {
    private val prefs = context.getSharedPreferences("player", Context.MODE_PRIVATE)
    /** Left/right balance per output device (ADR 0002). On this phone only. */
    private val outputs = context.getSharedPreferences("outputs", Context.MODE_PRIVATE)
    /** A device that arrived while sound played: its settings wait for the stop. */
    private var pendingOutput: Output? = null

    val engine = SoundEngine(
        rate = context.getSystemService(AudioManager::class.java)
            ?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 48_000,
        seed = System.nanoTime(),
    )

    private val _ui = MutableStateFlow(load())
    val ui: StateFlow<PlayerUi> = _ui

    private var sessionStartedAt = 0L
    private var sessionStartFrames = 0L
    @Volatile private var pendingEnd: EndedBy? = null
    private var ticker: Job? = null

    /**
     * Levels from before percentages mean this phone played softer until now: the first start at full
     * rises slowly, once it has been heard through, never again.
     */
    private var firstAtFull = !prefs.getBoolean(HEARD_AT_FULL, false) &&
        prefs.all.keys.any { it.startsWith(LEVEL) || it == NOISE_LEVEL || it == AMBIENCE_LEVEL }

    init {
        val ui = _ui.value
        ui.mix.forEach { post(it, ui.level(it.sound)) }
        engine.post(Command.Tones(ui.tones)); engine.post(Command.Play(ui.mode))
        engine.post(Command.Balance(ui.balance))
        // A note still here means Brume was closed while it played: that night goes in the journal now.
        prefs.getString(OPEN_SESSION, null)?.let { note ->
            prefs.edit().remove(OPEN_SESSION).apply()
            ExportFormat.decodeSession(note)?.let { scope.launch { journal.log(it) } }
        }
    }

    fun setBalance(balance: Float) {
        change { it.copy(balance = Balance.snap(balance)) }
        engine.post(Command.Balance(_ui.value.balance))
    }

    /**
     * The output changed. Its own balance comes back, or, for a device never seen, the current one
     * stays. Never while sound plays: it waits for the stop (the service pauses on any device change).
     */
    fun onOutput(output: Output) {
        val was = _ui.value.output
        if (was?.key == output.key) return
        if (was != null && _ui.value.playing) { pendingOutput = output; return }
        useOutput(output)
    }

    private fun useOutput(output: Output) {
        val key = "${output.key}|balance"
        change { it.copy(output = output, balance = if (outputs.contains(key)) Balance.snap(outputs.getFloat(key, it.balance)) else it.balance) }
        engine.post(Command.Balance(_ui.value.balance))
    }

    private fun save(output: Output?) {
        val key = output?.key ?: return
        outputs.edit().putFloat("$key|balance", _ui.value.balance).apply()
    }

    /** The percentages kept for [sounds]; those never set come from the levels stored before them. */
    private fun percentages(sounds: List<Sound>): Map<Sound, Float> {
        if (television) return sounds.associateWith { LevelRules.FULL }
        fun stored(key: String) = if (prefs.contains(key)) LevelRules.clampLevel(prefs.getFloat(key, LevelRules.FULL)) else null
        val set = sounds.mapNotNull { s -> stored(PERCENT + s.key)?.let { s to it } }.toMap()
        val old = sounds.associateWith { s -> stored(LEVEL + s.key) ?: stored(if (s is Sound.Noise) NOISE_LEVEL else AMBIENCE_LEVEL) }
        if (old.values.all { it == null }) return sounds.associateWith { set[it] ?: LevelRules.FULL }
        return LevelRules.percentages(old.mapValues { it.value ?: LevelRules.OLD_DEFAULT }, set)
    }

    /** From several sounds to one, or back: whoever's level changed glides there, never a jump. */
    private fun rebalance(before: PlayerUi) {
        val now = _ui.value
        now.sounds.filter { it in before.sounds && now.level(it) != before.level(it) }
            .forEach { engine.post(Command.Level(it, now.level(it), LevelRules.FADE_IN_SECONDS)) }
    }

    fun selectMode(mode: Mode) { change { it.copy(mode = mode) }; engine.post(Command.Play(mode)) }
    fun setPitch(hz: Int) = tones { it.copy(pitch = TonePattern.clampPitch(hz)) }
    fun setTrim(tone: Int, trim: Float) = tones { t -> t.copy(trims = t.trims.mapIndexed { i, v -> if (i == tone) trim.coerceIn(0f, 1f) else v }) }
    fun setMatch(match: Boolean) = tones { it.copy(match = match) }

    private fun tones(transform: (ToneSettings) -> ToneSettings) {
        val before = _ui.value.tones
        change { it.copy(tones = transform(it.tones)) }
        val after = _ui.value.tones
        if (after.pitch != before.pitch || after.trims != before.trims) prefs.edit().putLong(TONES_AT, System.currentTimeMillis()).apply()
        engine.post(Command.Tones(_ui.value.tones))
    }

    /** When pitch or trims last changed here, epoch ms; 0 if never. The later change wins in sync. */
    val tonesAt: Long get() = prefs.getLong(TONES_AT, 0L)

    /**
     * Takes pitch and trims chosen on another phone. Never while playing: a trim is a level, and a
     * level never changes without a user action here. Returns false when skipped; the next sync after
     * the sound stops brings them in.
     */
    fun applySyncedTones(pitch: Int, trims: List<Float>, at: Long): Boolean {
        if (_ui.value.playing || trims.size != TonePattern.TONES) return false
        change { it.copy(tones = it.tones.copy(pitch = TonePattern.clampPitch(pitch), trims = trims.map { t -> t.coerceIn(0f, 1f) })) }
        prefs.edit().putLong(TONES_AT, at).apply()
        engine.post(Command.Tones(_ui.value.tones))
        return true
    }

    /** Recordings decoded for the mix, shared by the engine's layers. Dropped when their layer goes. */
    private val loops = java.util.concurrent.ConcurrentHashMap<Ambience, Loop>()

    /** Hands a layer to the engine; a recording is decoded first, off the main thread, then fades in. */
    private fun post(layer: MixLayer, level: Float) {
        when (val sound = layer.sound) {
            is Sound.Noise -> engine.post(Command.Add(sound, level, layer.tone))
            is Sound.Band -> engine.post(Command.Add(sound, level))
            is Sound.Recorded -> if (sound.ambience.synthesized) {
                engine.post(Command.Add(sound, level))
            } else {
                scope.launch(Dispatchers.Default) {
                    val loop = loops[sound.ambience] ?: runCatching { Loops.decode(context, sound.ambience) }.getOrNull()
                    // Still wanted once decoded, at the level it has now: a slider moved meanwhile wins; never cache if removed.
                    if (loop != null && _ui.value.sounds.contains(sound)) {
                        loops[sound.ambience] = loop
                        engine.post(Command.Add(sound, _ui.value.level(sound), loop = loop))
                    }
                }
            }
        }
    }

    /** A new sound, at 100 %: it fades in, and never touches another's percentage. */
    fun add(sound: Sound) {
        val before = _ui.value
        if (sound in before.sounds) return
        change { it.copy(mix = it.mix + MixLayer(sound), levels = it.levels + (sound to LevelRules.FULL)) }
        if (!television) prefs.edit().putFloat(PERCENT + sound.key, LevelRules.FULL).apply()
        post(MixLayer(sound), _ui.value.level(sound))
        rebalance(before)
    }

    fun remove(sound: Sound) {
        val before = _ui.value
        change { it.copy(mix = it.mix.filterNot { l -> l.sound == sound }, levels = it.levels - sound) }
        drop(sound)
        rebalance(before)
        pauseIfSilent()
    }

    private fun drop(sound: Sound) {
        engine.post(Command.Remove(sound))
        (sound as? Sound.Recorded)?.let { loops.remove(it.ambience) }
    }

    /** A sound's percentage. It moves that sound alone, and only while there is another to balance. */
    fun setLevel(sound: Sound, level: Float) {
        if (television || !_ui.value.balanced || sound !in _ui.value.sounds) return
        val l = LevelRules.clampLevel(level)
        change { it.copy(levels = it.levels + (sound to l)) }
        engine.post(Command.Level(sound, l))
    }

    fun setTone(sound: Sound, tone: Float) {
        val t = Tone.snap(tone)
        change { it.copy(mix = it.mix.map { l -> if (l.sound == sound) l.copy(tone = t) else l }) }
        engine.post(Command.ToneOf(sound, t))
    }

    /** A scene's mix comes back: what is new fades in, what is not in it fades out, the rest plays on. */
    fun setMix(layers: List<MixLayer>) {
        val before = _ui.value
        val sounds = layers.map { it.sound }
        change { it.copy(mix = layers, levels = percentages(sounds)) }
        before.sounds.filterNot { it in sounds }.forEach(::drop)
        layers.forEach { layer ->
            if (layer.sound !in before.sounds) post(layer, _ui.value.level(layer.sound))
            else if (layer.tone != before.tone(layer.sound)) setTone(layer.sound, layer.tone)
        }
        rebalance(before)
        pauseIfSilent()
    }

    /** Unchoosing the last layer while playing ends the session, so the app never "plays" silence. */
    private fun pauseIfSilent() { if (_ui.value.playing && !_ui.value.hasSound) pause(EndedBy.USER) }

    fun setTimer(minutes: Int?) {
        change { it.copy(timerMinutes = minutes, timerRemainingMinutes = if (it.playing) minutes else null) }
        if (_ui.value.playing) engine.post(Command.Timer(minutes))
    }

    fun toggle() = if (_ui.value.playing && !_ui.value.pausing) pause(EndedBy.USER) else play()

    fun play() {
        val ui = _ui.value
        if (!ui.hasSound) return
        pendingEnd = null
        engine.post(Command.Timer(ui.timerMinutes))
        engine.post(if (firstAtFull) Command.StartSlowly(LevelRules.FIRST_FULL_FADE_SECONDS) else Command.Start)
        if (!ui.playing) { sessionStartedAt = System.currentTimeMillis(); sessionStartFrames = engine.playedFrames }
        _ui.update { it.copy(playing = true, pausing = false, status = null, timerRemainingMinutes = it.timerMinutes) }
        ContextCompat.startForegroundService(context, Intent(context, PlaybackService::class.java))
        startTicker()
    }

    fun pause(reason: EndedBy) {
        val ui = _ui.value
        if (!ui.playing) return
        if (ui.pausing && reason == EndedBy.USER) return
        pendingEnd = reason
        _ui.update { it.copy(pausing = true) }
        engine.post(if (reason == EndedBy.USER) Command.Pause else Command.QuickPause)
    }

    /** Cuts to silence at once. The next start fades in, as every start does. */
    fun tooLoud() {
        pendingEnd = EndedBy.TOO_LOUD
        _ui.update { it.copy(pausing = true) }
        engine.post(Command.TooLoud)
    }

    /** What has been listened to since the start, as the log keeps it. */
    private fun sessionSoFar(ended: EndedBy): ListeningSession {
        val ui = _ui.value
        val seconds = (engine.playedFrames - sessionStartFrames) / engine.rate
        // The log has no tone column yet: a tone session goes in the sound slot as TONE_PATTERN, with
        // its level and never its pitch, so the schema (and every stored row) stays as it is.
        val tones = ui.mode == Mode.TONES
        // A comfort band from « Mon acouphène » joins the noise column as BAND, never with its pitch.
        val noises = ui.sounds.filterIsInstance<Sound.Noise>()
        val bands = ui.sounds.filterIsInstance<Sound.Band>()
        val recorded = ui.sounds.filterIsInstance<Sound.Recorded>()
        return ListeningSession(
            startedAt = sessionStartedAt, seconds = seconds,
            // The log keeps its two columns: every noise in the first, every recording in the second,
            // joined by "+", each with the loudest level of its group.
            noise = if (tones) TONE_PATTERN else (noises.map { it.colour.name } + bands.map { "BAND" }).joinToString("+").ifEmpty { null },
            noiseLevel = if (tones) TonePattern.LEVEL else (noises + bands).maxOfOrNull { ui.level(it) },
            ambience = if (tones) null else recorded.joinToString("+") { it.ambience.name }.ifEmpty { null },
            ambienceLevel = if (tones) null else recorded.maxOfOrNull { ui.level(it) },
            endedBy = ended,
        )
    }

    /** Called on the main thread by the service once the engine has gone silent. */
    fun onEngineStopped() {
        if (engine.state != SoundEngine.State.STOPPED || !_ui.value.playing) return
        val ended = when (engine.stopReason) {
            SoundEngine.StopReason.TIMER -> EndedBy.TIMER
            SoundEngine.StopReason.TOO_LOUD -> EndedBy.TOO_LOUD
            else -> pendingEnd ?: EndedBy.USER
        }
        val session = sessionSoFar(ended)
        prefs.edit().remove(OPEN_SESSION).apply()
        scope.launch { journal.log(session) }
        val status = when (ended) {
            EndedBy.TOO_LOUD -> Status.TOO_LOUD
            EndedBy.ROUTE_CHANGE -> Status.ROUTE
            EndedBy.FOCUS_LOSS -> Status.FOCUS
            EndedBy.TIMER -> Status.TIMER
            EndedBy.USER, EndedBy.INTERRUPTED -> null
        }
        _ui.update { it.copy(playing = false, pausing = false, timerRemainingMinutes = null, status = status) }
        ticker?.cancel()
        pendingOutput?.let { pendingOutput = null; useOutput(it) }
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            var seconds = 0
            while (isActive) {
                delay(1_000)
                if (firstAtFull && engine.playedFrames - sessionStartFrames >= LevelRules.FIRST_FULL_FADE_SECONDS * engine.rate) {
                    firstAtFull = false
                    prefs.edit().putBoolean(HEARD_AT_FULL, true).apply()
                }
                // Kept up to date each minute, so a night the system cuts short is still logged.
                if (seconds++ % 60 == 0) prefs.edit().putString(OPEN_SESSION, ExportFormat.encodeSession(sessionSoFar(EndedBy.INTERRUPTED))).apply()
                val frames = engine.timerRemainingFrames
                _ui.update { it.copy(timerRemainingMinutes = frames?.let { f -> ceil(f / engine.rate / 60.0).toInt() }) }
            }
        }
    }

    private fun change(transform: (PlayerUi) -> PlayerUi) {
        _ui.update(transform)
        val ui = _ui.value
        val edit = prefs.edit()
        // A percentage is worth keeping once it was heard against another sound.
        if (!television && ui.balanced) ui.levels.forEach { (s, l) -> edit.putFloat(PERCENT + s.key, l) }
        edit.putString(MIX, Mix(ui.mix).encode())
        edit.putInt(TIMER, ui.timerMinutes ?: 0)
            .putString(MODE, ui.mode.name).putInt(PITCH, ui.tones.pitch)
            .putString(TRIMS, ui.tones.trims.joinToString(","))
            .putFloat(BALANCE, ui.balance)
            .apply()
        // While a new device waits for the stop, what is shown still belongs to the old one.
        if (pendingOutput == null) save(ui.output)
    }

    private fun load(): PlayerUi {
        val defaults = PlayerUi()
        // Before the mixer: one noise and one nature sound, each with one level. They become the first
        // two layers (surf as the recorded sea), keeping their levels; then the old keys are left alone.
        val mix = (Mix.decode(prefs.getString(MIX, null))?.layers ?: run {
            val noise = prefs.getString(NOISE, null).let { n -> if (n == NONE) null else NoiseColour.entries.firstOrNull { it.name == n } ?: NoiseColour.PINK }
            val ambience = Ambience.stored(prefs.getString(AMBIENCE, NONE))
            listOfNotNull(noise?.let { MixLayer(Sound.Noise(it)) }, ambience?.let { MixLayer(Sound.Recorded(it)) })
        }).filter { layer ->
            val rec = layer.sound as? Sound.Recorded
            rec == null || FlavorSounds.isAvailable(rec.ambience)
        }
        return PlayerUi(
            mix = mix,
            levels = percentages(mix.map { it.sound }),
            timerMinutes = prefs.getInt(TIMER, 0).takeIf { it > 0 },
            mode = if (television) Mode.SOUNDS else Mode.entries.firstOrNull { it.name == prefs.getString(MODE, null) } ?: defaults.mode,
            balance = Balance.snap(prefs.getFloat(BALANCE, defaults.balance)),
            // The match tone is never restored: a start always plays the pattern the screen shows.
            tones = ToneSettings(
                pitch = TonePattern.clampPitch(prefs.getInt(PITCH, TonePattern.DEFAULT_PITCH)),
                trims = prefs.getString(TRIMS, null)?.split(",")?.mapNotNull { it.toFloatOrNull()?.coerceIn(0f, 1f) }
                    ?.takeIf { it.size == TonePattern.TONES } ?: defaults.tones.trims,
            ),
        )
    }

    private companion object {
        const val NONE = "none"
        const val NOISE = "noise"; const val AMBIENCE = "ambience"
        const val MIX = "mix"; const val PERCENT = "percent|"
        const val HEARD_AT_FULL = "heard_at_full"
        /** Absolute levels, from before percentages: read to place the percentages, never written. */
        const val LEVEL = "level|"
        const val NOISE_LEVEL = "noise_level"; const val AMBIENCE_LEVEL = "ambience_level"
        const val TIMER = "timer"
        const val MODE = "mode"; const val PITCH = "tone_pitch"; const val TRIMS = "tone_trims"; const val TONES_AT = "tones_at"
        const val BALANCE = "balance"
        const val TONE_PATTERN = "TONE_PATTERN"
        const val OPEN_SESSION = "open_session"
    }
}
