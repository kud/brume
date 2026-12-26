package app.beansontoast.brume.voice

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/** One installed offline voice on this phone for the active language. */
data class VoiceOption(
    val id: String,
    val locale: Locale,
    val quality: Int,
    val index: Int,
    val highQuality: Boolean,
)

/** Device-local voice preferences: chosen offline voice (null = best local automatically), rate and pitch. */
data class VoiceConfig(
    val voiceId: String? = null,
    val rate: Float = Voice.DEFAULT_RATE,
    val pitch: Float = Voice.DEFAULT_PITCH,
)

/**
 * The guide's voice (offline system text-to-speech): zero permissions, zero network calls.
 *
 * Lives in [app.beansontoast.brume.AppGraph] so screen rotation never tears it down or mutes a
 * running session. Enumerates installed offline local voices (`!isNetworkConnectionRequired`),
 * automatically ranking the highest-quality local neural voice first, and lets the person switch
 * voice, cadence and timbre with instant live preview.
 */
class Voice(context: Context) {
    enum class State { IDLE, CHECKING, READY, MISSING }

    private val app = context.applicationContext
    private val lock = Any()
    private val _state = MutableStateFlow(State.IDLE)
    val state: StateFlow<State> = _state.asStateFlow()

    private val _voices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val voices: StateFlow<List<VoiceOption>> = _voices.asStateFlow()

    private val _activeVoiceId = MutableStateFlow<String?>(null)
    val activeVoiceId: StateFlow<String?> = _activeVoiceId.asStateFlow()

    private var tts: TextToSpeech? = null
    private var language: String = "en"
    private var config: VoiceConfig = VoiceConfig()
    private var waiting: Waiting? = null
    private var next = 0
    private var shutdownFlag = false

    private class Waiting(val text: String, val volume: Float, val flush: Boolean, val at: Long)

    /** Wakes the engine for [lang] ("fr" or "en") and applies [initialConfig]; cheap to call again. */
    fun prepare(lang: String = language, initialConfig: VoiceConfig = config) {
        var needsApply = false
        synchronized(lock) {
            shutdownFlag = false
            val langChanged = lang != language
            language = lang
            config = initialConfig
            when (_state.value) {
                State.READY -> if (langChanged) needsApply = true
                State.CHECKING -> return
                State.IDLE, State.MISSING -> {
                    _state.value = State.CHECKING
                    val holder = arrayOfNulls<TextToSpeech>(1)
                    val engine = runCatching {
                        TextToSpeech(app) { status -> ready(holder[0], status) }
                    }.getOrNull()
                    if (engine == null) {
                        _state.value = State.MISSING
                        return
                    }
                    holder[0] = engine
                    tts = engine
                    return
                }
            }
        }
        if (needsApply) {
            synchronized(lock) {
                val engine = tts ?: return
                if (!applyLanguageAndVoiceLocked(engine)) missingLocked()
            }
        }
    }

    /** Updates chosen voice, cadence or timbre immediately on the live engine. */
    fun configure(nextConfig: VoiceConfig, lang: String? = null) {
        synchronized(lock) {
            config = nextConfig
            if (lang != null) language = lang
            val engine = tts
            if (_state.value == State.READY && engine != null) {
                applyLanguageAndVoiceLocked(engine)
            }
        }
    }

    private fun ready(callbackEngine: TextToSpeech?, status: Int) {
        val toSpeak: Waiting?
        synchronized(lock) {
            val engine = callbackEngine ?: tts
            if (shutdownFlag || engine == null || status != TextToSpeech.SUCCESS) {
                if (engine != null && engine !== tts) runCatching { engine.shutdown() }
                missingLocked()
                return
            }
            tts = engine
            if (!applyLanguageAndVoiceLocked(engine)) {
                missingLocked()
                return
            }
            _state.value = State.READY
            toSpeak = waiting?.takeIf { SystemClock.elapsedRealtime() - it.at < LATE_MS }
            waiting = null
        }
        if (toSpeak != null) speak(toSpeak.text, toSpeak.volume, toSpeak.flush)
    }

    private fun applyLanguageAndVoiceLocked(engine: TextToSpeech): Boolean {
        val targetLang = if (language == "fr") "fr" else "en"
        val fallbackLocale = if (targetLang == "fr") Locale.FRENCH else Locale.ENGLISH
        val preferredCountry = Locale.getDefault().country

        // Strictly offline, installed voices matching the active language.
        val offline = runCatching { engine.voices }.getOrNull().orEmpty()
            .filter { v ->
                v.locale != null &&
                    v.locale.language.equals(targetLang, ignoreCase = true) &&
                    !v.isNetworkConnectionRequired &&
                    TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in (v.features ?: emptySet())
            }
            .sortedWith(
                compareByDescending<android.speech.tts.Voice> { scoreVoice(it, preferredCountry) }
                    .thenBy { it.name },
            )

        val options = offline.mapIndexed { idx, v ->
            VoiceOption(
                id = v.name,
                locale = v.locale,
                quality = v.quality,
                index = idx + 1,
                highQuality = v.quality >= android.speech.tts.Voice.QUALITY_HIGH,
            )
        }
        _voices.value = options

        val chosen = config.voiceId?.let { id -> offline.firstOrNull { it.name == id } } ?: offline.firstOrNull()
        val ok = if (chosen != null) {
            runCatching { engine.setVoice(chosen) }.getOrDefault(TextToSpeech.ERROR) == TextToSpeech.SUCCESS
        } else {
            val res = runCatching { engine.setLanguage(fallbackLocale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
        }
        if (!ok) {
            val res = runCatching { engine.setLanguage(fallbackLocale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) return false
        }
        _activeVoiceId.value = chosen?.name
        runCatching {
            engine.setSpeechRate(config.rate.coerceIn(RATE_MIN, RATE_MAX))
            engine.setPitch(config.pitch.coerceIn(PITCH_MIN, PITCH_MAX))
            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
        }
        return true
    }

    private fun scoreVoice(v: android.speech.tts.Voice, preferredCountry: String): Int {
        var score = v.quality * 10
        if (v.locale.country.equals(preferredCountry, ignoreCase = true) && preferredCountry.isNotEmpty()) score += 350
        else if (v.locale.country.equals("FR", ignoreCase = true) || v.locale.country.equals("GB", ignoreCase = true)) score += 150
        val lower = v.name.lowercase(Locale.ROOT)
        // Prefer modern local neural Google/Samsung/RHVoice voices over legacy robotic defaults.
        if ("local" in lower) score += 200
        if ("neural" in lower || "wavenet" in lower || "hd" in lower) score += 250
        if (v.latency <= android.speech.tts.Voice.LATENCY_NORMAL) score += 50
        return score
    }

    private fun missingLocked() {
        _state.value = State.MISSING
        _voices.value = emptyList()
        _activeVoiceId.value = null
        waiting = null
        runCatching { tts?.shutdown() }
        tts = null
    }

    /**
     * Says [text] at [volume] (0 to 1, of the media volume). [flush] cuts whatever is still being
     * said, so a breathing cue lands on its beat; meditation lines queue instead.
     */
    fun say(text: String, volume: Float, flush: Boolean, lang: String = language) {
        if (volume <= 0f || text.isBlank()) return
        val shouldSpeakNow: Boolean
        synchronized(lock) {
            if (_state.value == State.IDLE) {
                waiting = Waiting(text, volume, flush, SystemClock.elapsedRealtime())
                shouldSpeakNow = false
            } else if (_state.value == State.CHECKING) {
                waiting = Waiting(text, volume, flush, SystemClock.elapsedRealtime())
                return
            } else if (_state.value == State.READY) {
                shouldSpeakNow = true
            } else {
                return
            }
        }
        if (shouldSpeakNow) {
            speak(text, volume, flush)
        } else {
            prepare(lang, config)
        }
    }

    /** Speaks a short calm sample so the person can judge voice, cadence and timbre right away. */
    fun preview(text: String, lang: String, volume: Float = 0.55f) {
        say(text, volume.coerceIn(0.2f, 0.8f), flush = true, lang = lang)
    }

    private fun speak(text: String, volume: Float, flush: Boolean) {
        if (volume <= 0f) return
        val engine: TextToSpeech
        val id: String
        synchronized(lock) {
            engine = tts ?: return
            if (_state.value != State.READY) return
            id = "brume-${next++}"
        }
        val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f)) }
        runCatching { engine.speak(text, if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, params, id) }
    }

    /** Stops speaking at once: the session ended or the voice sheet closed. */
    fun hush() {
        val engine = synchronized(lock) {
            waiting = null
            tts
        }
        runCatching { engine?.stop() }
    }

    fun shutdown() {
        val engine = synchronized(lock) {
            shutdownFlag = true
            waiting = null
            _state.value = State.IDLE
            tts.also { tts = null }
        }
        runCatching { engine?.shutdown() }
    }

    companion object {
        const val DEFAULT_RATE = 0.85f
        const val RATE_SLOW = 0.76f
        const val RATE_NORMAL = 0.95f
        const val RATE_MIN = 0.65f
        const val RATE_MAX = 1.15f

        const val DEFAULT_PITCH = 0.96f
        const val PITCH_WARM = 0.90f
        const val PITCH_BRIGHT = 1.04f
        const val PITCH_MIN = 0.80f
        const val PITCH_MAX = 1.15f

        private const val LATE_MS = 2000L

        /**
         * Gentle, clearly intelligible speech gain. Unlike [app.beansontoast.brume.core.sound.Bell.gain]
         * (which matches raw noise RMS down to -48 dB), TTS output is already speech-normalized and
         * becomes inaudible below ~0.15 on many Android engines. Never raises system volume.
         */
        fun speechGain(sessionLevel: Float, soundPlaying: Boolean): Float {
            if (!soundPlaying) return 0.48f
            val clamped = sessionLevel.coerceIn(0f, 1f)
            return (0.28f + 0.44f * clamped).coerceIn(0.28f, 0.72f)
        }

        /** Opens Android's own TTS voice manager so the person can install free offline HD voices. */
        fun openSystemVoiceSettings(context: Context) {
            val intents = listOf(
                Intent("com.android.settings.TTS_SETTINGS"),
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
                Intent(Settings.ACTION_SETTINGS),
            )
            for (intent in intents) {
                try {
                    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    return
                } catch (_: ActivityNotFoundException) {
                    // Try next fallback.
                }
            }
        }
    }
}
