package com.zenkit.clock.alarm

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.zenkit.clock.ClockApplication
import com.zenkit.clock.domain.time.ClockSettings
import com.zenkit.clock.domain.time.RingAlert
import com.zenkit.clock.domain.time.RingVolume
import com.zenkit.clock.domain.time.VibrateMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Process-local snapshot of the alarm currently ringing, observed by [RingActivity]. */
object AlarmRingSession {
    private val _activeAlert = MutableStateFlow<RingAlert?>(null)
    val activeAlert: StateFlow<RingAlert?> = _activeAlert.asStateFlow()

    fun set(alert: RingAlert) {
        _activeAlert.value = alert
    }

    fun clear() {
        _activeAlert.value = null
    }
}

/**
 * Foreground service that owns alarm playback: ringtone (with fade-in), vibration, wake lock,
 * high-priority ring notification with full-screen intent when permitted, auto-stop after the
 * configured ring duration, and dismiss / snooze actions from either notification or [RingActivity].
 */
class AlarmRingService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var settings: ClockSettings = ClockSettings()
    private var targetVolume: Float = 1f
    private var fadeStartedAt: Long = 0L
    private var ringingAlert: RingAlert? = null

    private val fadeRunnable = object : Runnable {
        override fun run() {
            val currentPlayer = player ?: return
            val elapsed = SystemClock.elapsedRealtime() - fadeStartedAt
            val duration = fadeDurationMillis()
            val volume = RingVolume.at(elapsed, duration, true, targetVolume)
            runCatching { currentPlayer.setVolume(volume, volume) }
            if (duration > 0L && elapsed < duration) {
                handler.postDelayed(this, VOLUME_TICK_MILLIS)
            }
        }
    }

    private fun fadeDurationMillis(): Long =
        if (settings.fadeInEnabled) settings.fadeInSeconds.coerceAtLeast(0) * 1000L else 0L

    private val autoStopRunnable = Runnable { stopRingingAndSelf() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        AlarmNotifier.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val alert = RingAlertExtras.read(intent)
                if (alert == null) {
                    stopRingingAndSelf()
                } else {
                    startRinging(alert)
                }
            }

            ACTION_SNOOZE -> snoozeAndStop()
            ACTION_DISMISS -> stopRingingAndSelf()
            else -> if (ringingAlert == null) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startRinging(alert: RingAlert) {
        if (ringingAlert == alert && player != null) {
            // Already ringing this alarm (e.g. RingActivity re-foregrounds the service): keep going.
            postForegroundNotification(alert)
            return
        }
        stopPlaybackOnly()
        val container = (application as? ClockApplication)?.container
        settings = container?.repository?.loadSettings() ?: ClockSettings()
        ringingAlert = alert
        AlarmRingSession.set(alert)
        postForegroundNotification(alert)
        acquireWakeLock()
        targetVolume = alarmStreamFraction()
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val created = AlarmRingtonePlayer.create(this, alert.ringtone, alert.customRingtoneId, attributes)
        player = created
        if (created != null) {
            runCatching {
                created.isLooping = true
                val initial = if (fadeDurationMillis() > 0L) 0f else targetVolume
                created.setVolume(initial, initial)
                created.start()
            }
            fadeStartedAt = SystemClock.elapsedRealtime()
            handler.removeCallbacks(fadeRunnable)
            handler.post(fadeRunnable)
        }
        startVibration(alert.vibrate)
        handler.removeCallbacks(autoStopRunnable)
        handler.postDelayed(autoStopRunnable, settings.ringDurationMinutes.coerceAtLeast(1) * 60_000L)
        // With permission the notification carries a full-screen intent; also try opening the page
        // directly (works on older / unlocked devices, silently ignored when blocked by the OS).
        if (AlarmNotifier.canUseFullScreenIntent(this)) {
            launchRingActivity(alert)
        }
    }

    private fun postForegroundNotification(alert: RingAlert) {
        val notification = AlarmNotifier.buildRingNotification(this, alert)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    AlarmNotifier.RING_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                )
            } else {
                startForeground(AlarmNotifier.RING_NOTIFICATION_ID, notification)
            }
        }.onFailure {
            // Degrade to a plain heads-up notification if the system refuses foreground promotion.
            AlarmNotifier.notifyRing(this, alert)
        }
    }

    private fun launchRingActivity(alert: RingAlert) {
        runCatching {
            startActivity(
                RingActivity.intent(this, alert).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_NO_USER_ACTION,
                ),
            )
        }
    }

    private fun snoozeAndStop() {
        val alert = ringingAlert
        val app = application as? ClockApplication
        if (alert != null && alert.canSnooze()) {
            app?.container?.alarmScheduler?.scheduleSnooze(
                alert.afterSnooze(),
                alert.snoozeTriggerAtMillis(System.currentTimeMillis()),
            )
        }
        stopRingingAndSelf()
    }

    private fun stopRingingAndSelf() {
        stopPlaybackOnly()
        AlarmRingSession.clear()
        AlarmNotifier.cancelRing(this)
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    private fun stopPlaybackOnly() {
        handler.removeCallbacks(fadeRunnable)
        handler.removeCallbacks(autoStopRunnable)
        player?.let { current ->
            runCatching { if (current.isPlaying) current.stop() }
            runCatching { current.release() }
        }
        player = null
        runCatching { vibrator?.cancel() }
        vibrator = null
        releaseWakeLock()
    }

    private fun acquireWakeLock() {
        val manager = getSystemService(PowerManager::class.java) ?: return
        runCatching {
            val lock = manager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "zenkit:alarm-ring")
            lock.acquire(settings.ringDurationMinutes.coerceAtLeast(1) * 60_000L + 15_000L)
            wakeLock = lock
        }
    }

    private fun releaseWakeLock() {
        runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
        wakeLock = null
    }

    private fun alarmStreamFraction(): Float {
        val audio = getSystemService(AudioManager::class.java) ?: return 1f
        val current = audio.getStreamVolume(AudioManager.STREAM_ALARM).toFloat()
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM).coerceAtLeast(1).toFloat()
        // Never start below 50% so the alarm is audible even if the alarm stream was left low.
        return (current / max).coerceIn(0.5f, 1f)
    }

    private fun startVibration(mode: VibrateMode) {
        val pattern = when (mode) {
            VibrateMode.OFF -> return
            VibrateMode.DEFAULT -> longArrayOf(0L, 600L, 400L)
            VibrateMode.STRONG -> longArrayOf(0L, 1000L, 300L)
            VibrateMode.RAPID -> longArrayOf(0L, 200L, 120L)
        }
        val target = systemVibrator() ?: return
        vibrator = target
        runCatching {
            target.vibrate(VibrationEffect.createWaveform(pattern, 0))
        }
    }

    private fun systemVibrator(): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    override fun onDestroy() {
        stopPlaybackOnly()
        AlarmRingSession.clear()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.zenkit.clock.action.RING_START"
        const val ACTION_DISMISS = "com.zenkit.clock.action.RING_DISMISS"
        const val ACTION_SNOOZE = "com.zenkit.clock.action.RING_SNOOZE"
        private const val VOLUME_TICK_MILLIS = 200L

        /**
         * Starts (or re-foregrounds) the ringing service.
         * Returns false when the system blocks the foreground-service start from the background.
         */
        fun start(context: Context, alert: RingAlert): Boolean {
            val intent = RingAlertExtras.write(
                Intent(context, AlarmRingService::class.java).setAction(ACTION_START),
                alert,
            )
            return runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                true
            }.getOrDefault(false)
        }

        fun dismiss(context: Context) {
            sendAction(context, ACTION_DISMISS)
        }

        fun snooze(context: Context) {
            sendAction(context, ACTION_SNOOZE)
        }

        private fun sendAction(context: Context, action: String) {
            runCatching {
                context.startService(Intent(context, AlarmRingService::class.java).setAction(action))
            }
        }
    }
}
