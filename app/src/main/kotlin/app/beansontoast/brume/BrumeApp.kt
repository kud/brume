package app.beansontoast.brume

import android.app.Application
import android.content.Context
import android.media.AudioManager
import app.beansontoast.brume.data.BrumeDatabase
import app.beansontoast.brume.data.Journal
import app.beansontoast.brume.diagnostic.BrumeLog
import app.beansontoast.brume.playback.Bells
import app.beansontoast.brume.playback.Player
import app.beansontoast.brume.playback.UiFeedback
import app.beansontoast.brume.playback.ZenMusicPlayer
import app.beansontoast.brume.playback.watchOutputs
import app.beansontoast.brume.sync.Sync
import app.beansontoast.brume.ui.isTelevision
import app.beansontoast.brume.voice.Voice
import app.beansontoast.brume.voice.VoiceConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class BrumeApp : Application() {
    val graph by lazy { AppGraph(this) }
}

/** The whole object graph, by hand (pastille's way): small enough that DI would cost more than it saves. */
class AppGraph(app: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val sampleRate = nativeSampleRate(app)
    val database = BrumeDatabase.open(app)
    val journal = Journal(database.journal())
    val settings = Settings(app)
    val player = Player(app, journal, scope, television = isTelevision(app)).also { p -> watchOutputs(app, p::onOutput) }
    val sync = Sync(app, database, journal, settings, player, scope).also { it.start() }
    val bells = Bells(sampleRate)
    val feedback = UiFeedback(app, sampleRate) { settings.uiFeedback.value }
    val zenMusic = ZenMusicPlayer(sampleRate)
    val voice = Voice(app)

    init {
        settings.syncSystemNightMode()
        BrumeLog.record("app", "started ${BuildConfig.VERSION_NAME} (${BuildConfig.FLAVOR}) rate=$sampleRate")
    }
}

private fun nativeSampleRate(context: Context): Int {
    val raw = context.getSystemService(AudioManager::class.java)
        ?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull()
    return raw?.takeIf { it in 44_100..96_000 } ?: 48_000
}

class Settings(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private var lastSyncedNightMode: Int? = null
    private val _nightHours = MutableStateFlow(prefs.getBoolean(NIGHT_HOURS, true))
    val nightHours: StateFlow<Boolean> = _nightHours

    fun setNightHours(on: Boolean) = applyNightHours(on, System.currentTimeMillis())

    /** When night hours last changed, epoch ms; 0 if never. The later change wins in sync. */
    val nightHoursAt: Long get() = prefs.getLong(NIGHT_HOURS_AT, 0L)

    /** True when Night Hours (22:00–06:00) is enabled and currently active for [hour]. */
    fun isNightNow(hour: Int = java.time.LocalTime.now().hour): Boolean =
        _nightHours.value && app.beansontoast.brume.core.NightHours.contains(hour)

    /** Sets night hours with the time it was chosen, here or on another phone. */
    fun applyNightHours(on: Boolean, at: Long) {
        prefs.edit().putBoolean(NIGHT_HOURS, on).putLong(NIGHT_HOURS_AT, at).apply()
        _nightHours.value = on
        syncSystemNightMode(nightActive = isNightNow())
    }

    /** Whether the introduction has been seen, finished or skipped. Read once at launch; About can replay it. */
    val introSeen: Boolean get() = prefs.getBoolean(INTRO_SEEN, false)

    fun setIntroSeen() = prefs.edit().putBoolean(INTRO_SEEN, true).apply()
    /** « Un fond et une ambiance, à mélanger. » shows on the first visit to the sounds only. */
    val pickerHintSeen: Boolean get() = prefs.getBoolean("picker_hint_seen", false)
    fun setPickerHintSeen() = prefs.edit().putBoolean("picker_hint_seen", true).apply()

    private val _modules = MutableStateFlow(Modules(
        tones = prefs.getBoolean(MODULE_TONES, true),
        breath = prefs.getBoolean(MODULE_BREATH, true),
        // New with Calm: on for everyone, including those who had turned Breathe off (they keep that).
        meditation = prefs.getBoolean(MODULE_MEDITATION, true),
        tinnitus = prefs.getBoolean(MODULE_TINNITUS, true),
        music = prefs.getBoolean(MODULE_MUSIC, true),
    ))
    /** Which modules are on. Listen is always on; it is not a module. */
    val modules: StateFlow<Modules> = _modules

    /** When a module switch last changed, epoch ms; 0 if never. The later change wins in sync. */
    val modulesAt: Long get() = prefs.getLong(MODULES_AT, 0L)

    fun setModules(modules: Modules) = applyModules(modules, System.currentTimeMillis())

    /** Sets the switches with the time they were chosen, here or on another phone. */
    fun applyModules(modules: Modules, at: Long) {
        prefs.edit()
            .putBoolean(MODULE_TONES, modules.tones)
            .putBoolean(MODULE_BREATH, modules.breath)
            .putBoolean(MODULE_MEDITATION, modules.meditation)
            .putBoolean(MODULE_TINNITUS, modules.tinnitus)
            .putBoolean(MODULE_MUSIC, modules.music)
            .putLong(MODULES_AT, at).apply()
        _modules.value = modules
    }

    /** True once opening Tones has offered the tinnitus pitch finder onboarding. */
    var tonesFinderPrompted: Boolean
        get() = prefs.getBoolean(TONES_FINDER_PROMPTED, false)
        set(v) = prefs.edit().putBoolean(TONES_FINDER_PROMPTED, v).apply()

    private val _country = MutableStateFlow(prefs.getString(COUNTRY, null))
    /**
     * The country chosen in Settings, as [app.beansontoast.brume.core.region.Country.name]; null
     * while it follows the guess (SIM, then region). This phone only: where you live is not synced,
     * like the language.
     */
    val country: StateFlow<String?> = _country

    fun setCountry(name: String?) {
        prefs.edit().apply { if (name == null) remove(COUNTRY) else putString(COUNTRY, name) }.apply()
        _country.value = name
    }

    /**
     * The last breathing choices, this phone only: how to breathe is not worth a sync conflict.
     * [breathPattern] holds the technique's id (the old pattern names, kept: see Technique.fromStored).
     */
    var breathPattern: String?
        get() = prefs.getString(BREATH_PATTERN, null)
        set(v) = prefs.edit().putString(BREATH_PATTERN, v).apply()
    var breathMinutes: Int
        get() = prefs.getInt(BREATH_MINUTES, 5)
        set(v) = prefs.edit().putInt(BREATH_MINUTES, v).apply()
    var breathHaptics: Boolean
        get() = prefs.getBoolean(BREATH_HAPTICS, true)
        set(v) = prefs.edit().putBoolean(BREATH_HAPTICS, v).apply()
    var breathSound: Boolean
        get() = prefs.getBoolean(BREATH_SOUND, false)
        set(v) = prefs.edit().putBoolean(BREATH_SOUND, v).apply()

    /** The pace per technique (`Variants.encode`); null until one is changed, so each starts at its default. */
    var breathVariants: String?
        get() = prefs.getString(BREATH_VARIANTS, null)
        set(v) = prefs.edit().putString(BREATH_VARIANTS, v).apply()
    var breathRounds: Int
        get() = prefs.getInt(BREATH_ROUNDS, 7)
        set(v) = prefs.edit().putInt(BREATH_ROUNDS, v).apply()
    var breathVoice: Boolean
        get() = prefs.getBoolean(BREATH_VOICE, false)
        set(v) = prefs.edit().putBoolean(BREATH_VOICE, v).apply()
    var meditationVoice: Boolean
        get() = prefs.getBoolean(MEDITATION_VOICE, false)
        set(v) = prefs.edit().putBoolean(MEDITATION_VOICE, v).apply()
    /** True once the note on holding the breath has been read, before the first technique with a hold. */
    var holdNoteSeen: Boolean
        get() = prefs.getBoolean(HOLD_NOTE_SEEN, false)
        set(v) = prefs.edit().putBoolean(HOLD_NOTE_SEEN, v).apply()

    /** The last meditation choices: this phone only, like Breathe's. */
    var meditationChoice: String?
        get() = prefs.getString(MEDITATION_CHOICE, null)
        set(v) = prefs.edit().putString(MEDITATION_CHOICE, v).apply()
    var meditationMinutes: Int
        get() = prefs.getInt(MEDITATION_MINUTES, 5)
        set(v) = prefs.edit().putInt(MEDITATION_MINUTES, v).apply()
    var meditationHaptics: Boolean
        get() = prefs.getBoolean(MEDITATION_HAPTICS, true)
        set(v) = prefs.edit().putBoolean(MEDITATION_HAPTICS, v).apply()
    var meditationSound: Boolean
        get() = prefs.getBoolean(MEDITATION_SOUND, false)
        set(v) = prefs.edit().putBoolean(MEDITATION_SOUND, v).apply()
    /** Optional interval bell in minutes for unguided sits (null = start and end only). */
    var meditationInterval: Int?
        get() = prefs.getInt(MEDITATION_INTERVAL, 0).takeIf { it > 0 }
        set(v) = prefs.edit().putInt(MEDITATION_INTERVAL, v ?: 0).apply()

    private val _voiceConfig = MutableStateFlow(
        VoiceConfig(
            voiceId = prefs.getString(VOICE_ID, null),
            rate = prefs.getFloat(VOICE_RATE, Voice.DEFAULT_RATE).coerceIn(Voice.RATE_MIN, Voice.RATE_MAX),
            pitch = prefs.getFloat(VOICE_PITCH, Voice.DEFAULT_PITCH).coerceIn(Voice.PITCH_MIN, Voice.PITCH_MAX),
        ),
    )
    /** Device-local offline guide voice choice, cadence and timbre. */
    val voiceConfig: StateFlow<VoiceConfig> = _voiceConfig

    fun setVoiceConfig(config: VoiceConfig) {
        val clean = VoiceConfig(
            voiceId = config.voiceId,
            rate = config.rate.coerceIn(Voice.RATE_MIN, Voice.RATE_MAX),
            pitch = config.pitch.coerceIn(Voice.PITCH_MIN, Voice.PITCH_MAX),
        )
        prefs.edit().apply {
            if (clean.voiceId == null) remove(VOICE_ID) else putString(VOICE_ID, clean.voiceId)
            putFloat(VOICE_RATE, clean.rate)
            putFloat(VOICE_PITCH, clean.pitch)
        }.apply()
        _voiceConfig.value = clean
    }

    /** The scene last used, this phone only: Brume reopens where it was left, never on a guess. */
    var scene: String?
        get() = prefs.getString(SCENE, null)
        set(v) = prefs.edit().putString(SCENE, v).apply()

    private val _uiFeedback = MutableStateFlow(prefs.getBoolean(UI_FEEDBACK, true))
    /** Quiet micro-chimes and gentle haptics on interactive controls across the app. */
    val uiFeedback: StateFlow<Boolean> = _uiFeedback
    fun setUiFeedback(on: Boolean) {
        prefs.edit().putBoolean(UI_FEEDBACK, on).apply()
        _uiFeedback.value = on
        BrumeLog.record("settings", "ui_feedback=$on")
    }

    private val _developerMode = MutableStateFlow(prefs.getBoolean(DEVELOPER_MODE, false))
    /** Shows live audio, build and event telemetry in Settings › Diagnostic & developer. */
    val developerMode: StateFlow<Boolean> = _developerMode
    fun setDeveloperMode(on: Boolean) {
        prefs.edit().putBoolean(DEVELOPER_MODE, on).apply()
        _developerMode.value = on
        BrumeLog.record("settings", "developer_mode=$on")
    }

    private val _themeMode = MutableStateFlow(prefs.getString(THEME_MODE, "SYSTEM") ?: "SYSTEM")
    /** Explicit colour mode: SYSTEM, LIGHT or DARK. Independent from night hours (22:00–06:00). */
    val themeMode: StateFlow<String> = _themeMode
    fun setThemeMode(name: String) {
        prefs.edit().putString(THEME_MODE, name).apply()
        _themeMode.value = name
        syncSystemNightMode(name)
        BrumeLog.record("settings", "theme_mode=$name")
    }

    /**
     * Tells Android 12+ which night mode this app uses so system chrome and the OS SplashScreen
     * match the user's chosen Light, Dark or System theme alongside Night Hours (22:00–06:00).
     */
    fun syncSystemNightMode(modeName: String = _themeMode.value, nightActive: Boolean = isNightNow()) {
        if (android.os.Build.VERSION.SDK_INT < 31) return
        val target = targetApplicationNightMode(modeName, nightActive)
        if (lastSyncedNightMode == target) return
        val uiMode = appContext.getSystemService(android.app.UiModeManager::class.java) ?: return
        if (runCatching { uiMode.setApplicationNightMode(target) }.isSuccess) {
            lastSyncedNightMode = target
        }
    }

    private val _appStyle = MutableStateFlow(prefs.getString(APP_STYLE, "CALQUE") ?: "CALQUE")
    /** Visual flat style: CALQUE, RISO, MIDORI or ESTAMPE. */
    val appStyle: StateFlow<String> = _appStyle
    fun setAppStyle(name: String) {
        prefs.edit().putString(APP_STYLE, name).apply()
        _appStyle.value = name
        BrumeLog.record("settings", "app_style=$name")
    }

    private val _mediaControls = MutableStateFlow(prefs.getBoolean(MEDIA_CONTROLS, true))
    /** Show Brume in Android lock-screen and quick-settings Media Controls while listening. */
    val mediaControls: StateFlow<Boolean> = _mediaControls
    fun setMediaControls(on: Boolean) {
        prefs.edit().putBoolean(MEDIA_CONTROLS, on).apply()
        _mediaControls.value = on
        BrumeLog.record("settings", "media_controls=$on")
    }

    var notificationsAsked: Boolean
        get() = prefs.getBoolean(NOTIFICATIONS_ASKED, false)
        set(v) = prefs.edit().putBoolean(NOTIFICATIONS_ASKED, v).apply()

    var breathMusic: Boolean
        get() = prefs.getBoolean(BREATH_MUSIC, false)
        set(v) = prefs.edit().putBoolean(BREATH_MUSIC, v).apply()
    var meditationMusic: Boolean
        get() = prefs.getBoolean(MEDITATION_MUSIC, false)
        set(v) = prefs.edit().putBoolean(MEDITATION_MUSIC, v).apply()

    /**
     * A sound scene's own mix, "noise|nature|timer" ("-" for none); null until the scene is first
     * left with a mix, so on the first run of scenes each one starts from the mix already chosen.
     */
    fun sceneMix(scene: String): String? = prefs.getString("$SCENE_MIX$scene", null)
    fun setSceneMix(scene: String, mix: String) = prefs.edit().putString("$SCENE_MIX$scene", mix).apply()

    internal companion object {
        const val COUNTRY = "country"
        const val SCENE = "scene"
        const val SCENE_MIX = "scene_mix_"
        const val MODULE_TONES = "module_tones"
        const val MODULE_BREATH = "module_breath"
        const val MODULE_MEDITATION = "module_meditation"
        const val MODULE_TINNITUS = "module_tinnitus"
        const val MODULE_MUSIC = "module_music"
        const val TONES_FINDER_PROMPTED = "tones_finder_prompted"
        const val MEDITATION_CHOICE = "meditation_choice"
        const val MEDITATION_MINUTES = "meditation_minutes"
        const val MEDITATION_HAPTICS = "meditation_haptics"
        const val MEDITATION_SOUND = "meditation_sound"
        const val MEDITATION_MUSIC = "meditation_music"
        const val MEDITATION_INTERVAL = "meditation_interval"
        const val VOICE_ID = "voice_id"
        const val VOICE_RATE = "voice_rate"
        const val VOICE_PITCH = "voice_pitch"
        const val MODULES_AT = "modules_at"
        const val BREATH_PATTERN = "breath_pattern"
        const val BREATH_MINUTES = "breath_minutes"
        const val BREATH_HAPTICS = "breath_haptics"
        const val BREATH_SOUND = "breath_sound"
        const val BREATH_MUSIC = "breath_music"
        const val BREATH_VARIANTS = "breath_variants"
        const val BREATH_ROUNDS = "breath_rounds"
        const val BREATH_VOICE = "breath_voice"
        const val MEDITATION_VOICE = "meditation_voice"
        const val UI_FEEDBACK = "ui_feedback"
        const val DEVELOPER_MODE = "developer_mode"
        const val THEME_MODE = "theme_mode"
        const val APP_STYLE = "app_style"
        const val MEDIA_CONTROLS = "media_controls"
        const val NOTIFICATIONS_ASKED = "notifications_asked"
        const val HOLD_NOTE_SEEN = "hold_note_seen"
        const val NIGHT_HOURS = "night_hours"
        const val NIGHT_HOURS_AT = "night_hours_at"
        const val INTRO_SEEN = "intro_seen"
    }
}

/**
 * The switchable modules (ADR 0003). Each is a pillar the person can turn off; the home and the
 * tabs show only what is on. Defaults are on: existing users already have Tones and Tinnitus tools.
 */
data class Modules(
    val tones: Boolean = true,
    val breath: Boolean = true,
    val meditation: Boolean = true,
    val tinnitus: Boolean = true,
    val music: Boolean = true,
) {
    /** Calm holds Breathe and Meditation: its tab shows while either is on. */
    val calm: Boolean get() = breath || meditation

    fun toWire(): Map<String, Boolean> = mapOf(
        TONES to tones,
        BREATH to breath,
        MEDITATION to meditation,
        TINNITUS to tinnitus,
        MUSIC to music,
    )

    companion object {
        const val TONES = "TONES"
        const val BREATH = "BREATH"
        const val MEDITATION = "MEDITATION"
        const val TINNITUS = "TINNITUS"
        const val MUSIC = "MUSIC"
        /** A name missing from the file (an older version wrote it) stays on: an older file never switches anything off. */
        fun fromWire(map: Map<String, Boolean>) = Modules(
            tones = map[TONES] ?: true,
            breath = map[BREATH] ?: true,
            meditation = map[MEDITATION] ?: true,
            tinnitus = map[TINNITUS] ?: true,
            music = map[MUSIC] ?: true,
        )
    }
}

/**
 * Maps Brume's [ThemeMode] and active Night Hours (22:00–06:00) to Android 12+'s
 * [android.app.UiModeManager.setApplicationNightMode] value.
 * [ThemeMode.SYSTEM] stays on [android.app.UiModeManager.MODE_NIGHT_AUTO] so Android's
 * Configuration.uiMode (and Compose's isSystemInDarkTheme) is never poisoned by a previous night.
 */
internal fun targetApplicationNightMode(modeName: String, nightActive: Boolean): Int = when (modeName) {
    "DARK" -> android.app.UiModeManager.MODE_NIGHT_YES
    "LIGHT" -> if (nightActive) android.app.UiModeManager.MODE_NIGHT_YES else android.app.UiModeManager.MODE_NIGHT_NO
    else -> android.app.UiModeManager.MODE_NIGHT_AUTO
}
