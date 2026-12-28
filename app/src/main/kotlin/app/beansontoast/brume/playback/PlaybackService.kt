package app.beansontoast.brume.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Process
import app.beansontoast.brume.BrumeApp
import app.beansontoast.brume.R
import app.beansontoast.brume.core.journal.EndedBy
import app.beansontoast.brume.core.sound.SoundEngine
import app.beansontoast.brume.ui.isTelevision
import app.beansontoast.brume.ui.openBrumeIntent
import app.beansontoast.brume.ui.soundLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.concurrent.thread

/**
 * Pumps the engine into an AudioTrack from a foreground mediaPlayback service, so it keeps playing
 * with the screen off. Platform MediaSession for the lock screen, quick settings media control and
 * Bluetooth buttons (not Media3: see CLAUDE.md), controllable from Settings › Media controls.
 * Pauses on any change of output route and on focus loss.
 */
class PlaybackService : Service() {
    private val graph by lazy { (application as BrumeApp).graph }
    private val player by lazy { graph.player }
    private val settings by lazy { graph.settings }
    private val main = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var audio: AudioManager
    private lateinit var session: MediaSession
    private var focus: AudioFocusRequest? = null
    private val artwork: Bitmap by lazy { renderArtwork() }
    @Volatile private var running = false
    @Volatile private var destroyed = false
    @Volatile private var stoppedByDismiss = false
    private val pumpGen = java.util.concurrent.atomic.AtomicInteger(0)

    private val attributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .apply {
            // Head-tracked spatial audio would move the sound around; Brume's sound stays put.
            if (Build.VERSION.SDK_INT >= 32) setSpatializationBehavior(AudioAttributes.SPATIALIZATION_BEHAVIOR_NEVER)
        }
        .build()

    private val noisy = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = player.pause(EndedBy.ROUTE_CHANGE)
    }

    /** Headphones in or out, a speaker connected: the level was set for another route, so pause. */
    private val devices = object : AudioDeviceCallback() {
        private var primed = false
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) {
            if (primed && added.any { it.isSink }) player.pause(EndedBy.ROUTE_CHANGE)
            primed = true
        }
        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) {
            if (removed.any { it.isSink }) player.pause(EndedBy.ROUTE_CHANGE)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        audio = getSystemService(AudioManager::class.java)
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.notification_channel), NotificationManager.IMPORTANCE_LOW),
        )
        session = MediaSession(this, "Brume").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() = player.play()
                override fun onPause() = player.pause(EndedBy.USER)
                override fun onStop() = dismissPlayback()
            })
            isActive = settings.mediaControls.value
            // A television shows what is playing on its home screen, not in a notification shade.
            if (isTelevision(this@PlaybackService)) setSessionActivity(openBrume())
        }
        registerReceiver(noisy, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        audio.registerAudioDeviceCallback(devices, main)
        // Keep system Media Control metadata & visibility live whenever sounds, timer or setting change.
        serviceScope.launch {
            combine(player.ui, settings.mediaControls) { ui, controls ->
                Triple(ui.playing, soundLabel(this@PlaybackService, ui), controls)
            }.drop(1).collect { (playing, _, _) ->
                if (!destroyed && !stoppedByDismiss) applyMediaPresentation(playing)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> {
                stoppedByDismiss = false
                player.play()
            }
            ACTION_PAUSE -> player.pause(EndedBy.USER)
            ACTION_STOP -> {
                dismissPlayback()
                return START_NOT_STICKY
            }
            ACTION_REFRESH -> {
                applyMediaPresentation(player.ui.value.playing)
                return START_NOT_STICKY
            }
        }
        if (player.ui.value.playing) {
            stoppedByDismiss = false
            startForeground(NOTIFICATION_ID, notification(playing = true), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            publish(playing = true)
            // Refused (a call is on): the pause goes in before the pump starts, so the engine takes both
            // in one block, stays silent and stops the usual way. Without the pump it would never stop,
            // and Brume would say "playing" over silence.
            if (!requestFocus()) player.pause(EndedBy.FOCUS_LOSS)
            startPump()
        } else if (intent?.action != ACTION_PAUSE) {
            // Play on the paused notification after the last sound left the mix, or rapid cancel
            // before onStartCommand ran: satisfy startForegroundService() contract cleanly.
            startForeground(NOTIFICATION_ID, notification(playing = false), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            publish(playing = false)
            if (settings.mediaControls.value) {
                stopForeground(STOP_FOREGROUND_DETACH)
            } else {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun dismissPlayback() {
        stoppedByDismiss = true
        player.pause(EndedBy.USER)
        session.isActive = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
        if (!running) stopSelf()
    }

    private fun applyMediaPresentation(playing: Boolean) {
        val controls = settings.mediaControls.value
        session.isActive = controls && (playing || !stoppedByDismiss)
        if (controls) {
            publish(playing)
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(playing))
        } else if (playing) {
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(playing = true))
        } else {
            stopForeground(STOP_FOREGROUND_REMOVE)
            getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
            stopSelf()
        }
    }

    private fun requestFocus(): Boolean {
        val request = focus ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener({ change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                    player.pause(EndedBy.FOCUS_LOSS)
                }
            }, main)
            .build().also { focus = it }
        return audio.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun startPump() {
        if (running || destroyed) return
        running = true
        val gen = pumpGen.incrementAndGet()
        thread(name = "brume-audio") { pump(gen) }
    }

    private fun pump(gen: Int) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        val engine = player.engine
        val frames = engine.rate / 50 // 20 ms blocks
        val buffer = FloatArray(frames * 2)
        var track: AudioTrack? = null
        try {
            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                .setSampleRate(engine.rate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                .build()
            val min = AudioTrack.getMinBufferSize(engine.rate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_FLOAT)
            val bytes = maxOf(if (min > 0) min else 0, engine.rate * 2 * 4 / 5)
            // About 200 ms of buffer: rides out a GC pause, still stops promptly.
            track = AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(format)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bytes)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_POWER_SAVING)
                .build().takeIf { it.state == AudioTrack.STATE_INITIALIZED } ?: return
            track.play()
            while (running) {
                engine.render(buffer, frames)
                track.write(buffer, 0, buffer.size, AudioTrack.WRITE_BLOCKING)
                if (engine.state == SoundEngine.State.STOPPED) break
            }
        } catch (_: Throwable) {
            // Audio device unavailable or failed to initialize; unwind cleanly below.
        } finally {
            runCatching { track?.stop() }
            runCatching { track?.release() }
            running = false
            main.post { onPumpEnded(gen) }
        }
    }

    private fun onPumpEnded(gen: Int) {
        if (destroyed || gen != pumpGen.get()) return
        // A Play pressed while the last block drained: keep going rather than drop it.
        if (player.engine.state != SoundEngine.State.STOPPED) { startPump(); return }
        player.onEngineStopped()
        focus?.let { audio.abandonAudioFocusRequest(it) }
        if (stoppedByDismiss || !settings.mediaControls.value) {
            session.isActive = false
            stopForeground(STOP_FOREGROUND_REMOVE)
            getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
            stopSelf()
            return
        }
        publish(playing = false)
        stopForeground(STOP_FOREGROUND_DETACH)
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(playing = false))
    }

    private fun publish(playing: Boolean) {
        if (destroyed) return
        val controls = settings.mediaControls.value
        session.isActive = controls
        if (!controls) return
        val ui = player.ui.value
        val subtitle = ui.timerMinutes?.let { "${getString(R.string.app_name)} · $it min" } ?: getString(R.string.app_name)
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_STOP)
                .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, if (playing) 1f else 0f)
                .build(),
        )
        session.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, soundLabel(this, ui))
                .putString(MediaMetadata.METADATA_KEY_ARTIST, subtitle)
                .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artwork)
                .putBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON, artwork)
                .build(),
        )
    }

    private fun openBrume(): PendingIntent =
        PendingIntent.getActivity(this, 0, openBrumeIntent(this), PendingIntent.FLAG_IMMUTABLE)

    private fun notification(playing: Boolean): Notification {
        val open = openBrume()
        val controls = settings.mediaControls.value
        val builder = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_brume_mark)
            .setContentTitle(soundLabel(this, player.ui.value))
            .setContentText(getString(if (playing) R.string.notification_playing else R.string.notification_paused))
            .setContentIntent(open)
            .setOngoing(playing)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
        if (!controls) return builder.build()
        val toggle = if (playing) {
            PendingIntent.getService(this, 1, Intent(this, PlaybackService::class.java).setAction(ACTION_PAUSE), PendingIntent.FLAG_IMMUTABLE)
        } else {
            PendingIntent.getForegroundService(this, 2, Intent(this, PlaybackService::class.java).setAction(ACTION_PLAY), PendingIntent.FLAG_IMMUTABLE)
        }
        val stop = PendingIntent.getService(this, 3, Intent(this, PlaybackService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        val toggleAction = Notification.Action.Builder(
            Icon.createWithResource(this, if (playing) R.drawable.ic_pause else R.drawable.ic_play),
            getString(if (playing) R.string.action_pause else R.string.action_play),
            toggle,
        ).build()
        val stopAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_close),
            getString(R.string.action_stop),
            stop,
        ).build()
        return builder
            .setLargeIcon(artwork)
            .addAction(toggleAction)
            .addAction(stopAction)
            .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0, 1))
            .build()
    }

    /** Flat 256×256 Brume emblem bitmap (sumi-ink ground, warm brass moon, layered mist waves) for Media Controls. */
    private fun renderArtwork(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val w = size.toFloat()
        val h = size.toFloat()
        c.drawColor(0xFF191714.toInt())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = 0xFFD4B083.toInt()
        c.drawCircle(w * 0.66f, h * 0.34f, w * 0.125f, paint)
        paint.color = 0xFF6E665C.toInt()
        val back = Path().apply {
            moveTo(0f, h * 0.62f)
            cubicTo(w * 0.28f, h * 0.54f, w * 0.62f, h * 0.66f, w, h * 0.57f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        c.drawPath(back, paint)
        paint.color = 0xFFEDE7DC.toInt()
        val front = Path().apply {
            moveTo(0f, h * 0.77f)
            cubicTo(w * 0.30f, h * 0.72f, w * 0.65f, h * 0.81f, w, h * 0.74f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        c.drawPath(front, paint)
        return bmp
    }

    override fun onDestroy() {
        destroyed = true
        running = false
        pumpGen.incrementAndGet()
        serviceScope.cancel()
        runCatching { unregisterReceiver(noisy) }
        runCatching { audio.unregisterAudioDeviceCallback(devices) }
        focus?.let { runCatching { audio.abandonAudioFocusRequest(it) } }
        runCatching { session.release() }
        super.onDestroy()
    }

    internal companion object {
        const val CHANNEL = "playback"
        const val NOTIFICATION_ID = 1
        const val ACTION_PLAY = "app.beansontoast.brume.PLAY"
        const val ACTION_PAUSE = "app.beansontoast.brume.PAUSE"
        const val ACTION_STOP = "app.beansontoast.brume.STOP"
        const val ACTION_REFRESH = "app.beansontoast.brume.REFRESH"
    }
}
