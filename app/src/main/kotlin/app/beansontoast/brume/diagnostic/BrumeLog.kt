package app.beansontoast.brume.diagnostic

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import app.beansontoast.brume.BuildConfig
import app.beansontoast.brume.Modules
import app.beansontoast.brume.playback.PlayerUi
import app.beansontoast.brume.sync.SyncState
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Privacy-safe in-memory technical log ring buffer for Brume's developer/diagnostic report.
 * Records only operational events (lifecycle, playback transitions, sync outcomes, settings changes)
 * and never stores journal notes, tinnitus pitch, or any personal health information.
 */
object BrumeLog {
    private const val CAPACITY = 80
    private val fmt = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
    private val entries = ArrayDeque<String>(CAPACITY)

    @Synchronized
    fun record(tag: String, message: String) {
        val line = "${LocalTime.now().format(fmt)} $tag: $message"
        if (entries.size >= CAPACITY) entries.removeFirst()
        entries.addLast(line)
    }

    @Synchronized
    fun snapshot(limit: Int = CAPACITY): List<String> = entries.takeLast(limit)

    @Synchronized
    fun clear() = entries.clear()
}

/** Builds a crisp plain-text diagnostic snapshot safe to paste in a bug report. */
object BrumeDiagnostic {
    fun buildReport(
        player: PlayerUi,
        modules: Modules,
        nightHours: Boolean,
        uiFeedback: Boolean,
        developerMode: Boolean,
        sampleRate: Int,
        sync: SyncState,
    ): String = buildString {
        appendLine("brume diagnostic")
        appendLine("app: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("flavor: ${BuildConfig.FLAVOR} (${BuildConfig.BUILD_TYPE})")
        appendLine("android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("phone: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("audio sample rate: $sampleRate Hz")
        appendLine("playback: mode=${player.mode.name}, playing=${player.playing}, layers=${player.sounds.size}, timer=${player.timerMinutes ?: "off"}")
        appendLine("modules: breath=${modules.breath}, meditation=${modules.meditation}, tones=${modules.tones}")
        appendLine("preferences: night_hours=$nightHours, ui_feedback=$uiFeedback, developer_mode=$developerMode")
        appendLine("sync: folder=${sync.hasFolder}, auto=${sync.auto}, last=${if (sync.lastSyncedAt != null) "recorded" else "never"}")
        val log = BrumeLog.snapshot(40)
        appendLine("events (${log.size}):")
        if (log.isEmpty()) {
            appendLine("  (none recorded yet)")
        } else {
            log.forEach { appendLine("  $it") }
        }
    }

    fun copyToClipboard(context: Context, text: String): Boolean = runCatching {
        val cm = context.getSystemService(ClipboardManager::class.java) ?: return false
        cm.setPrimaryClip(ClipData.newPlainText("brume diagnostic", text))
        true
    }.getOrDefault(false)
}
