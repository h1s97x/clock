package com.zenkit.clock.timer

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
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.zenkit.clock.ClockApplication
import com.zenkit.clock.alarm.AlarmRingtonePlayer
import com.zenkit.clock.domain.time.ClockSettings
import com.zenkit.clock.domain.time.CountdownTimer

/**
 * Foreground service that makes timer completion audible and stoppable even when notification
 * permission is denied: plays the default ringtone looping + vibration with a wake lock, shows a
 * silent foreground notification with「停止 / 再来一次」actions, and stops automatically after the
 * configured ring duration.
 */
class TimerRingService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var settings: ClockSettings = ClockSettings()
    private var ringingTimerId: Long? = null
    private var ringingLabel: String = ""

    private val autoStopRunnable = Runnable { stopRingingAndSelf() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        TimerNotifier.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val timerId = intent.getLongExtra(EXTRA_TIMER_ID, -1L)
                if (timerId < 0L) {
                    stopRingingAndSelf()
                } else {
                    startRinging(
                        timerId = timerId,
                        label = intent.getStringExtra(EXTRA_LABEL).orEmpty(),
                        durationMillis = intent.getLongExtra(EXTRA_DURATION, 0L),
                    )
                }
            }

            ACTION_STOP -> stopRingingAndSelf()
            ACTION_RESTART -> restartTimerAndStop(intent.getLongExtra(EXTRA_TIMER_ID, -1L))
            else -> if (ringingTimerId == null) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startRinging(timerId: Long, label: String, durationMillis: Long) {
        if (ringingTimerId == timerId && player != null) {
            postForegroundNotification(timerId, label)
            return
        }
        stopPlaybackOnly()
        val container = (application as? ClockApplication)?.container
        settings = container?.repository?.loadSettings() ?: ClockSettings()
        ringingTimerId = timerId
        ringingLabel = label
        if (!postForegroundNotification(timerId, label)) return
        acquireWakeLock()
        targetVolume = alarmStreamFraction()
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val created = AlarmRingtonePlayer.create(this, settings.defaultRingtone, attributes = attributes)
        player = created
        if (created != null) {
            runCatching {
                created.isLooping = true
                created.setVolume(targetVolume, targetVolume)
                created.start()
            }
        }
        startVibration()
        handler.removeCallbacks(autoStopRunnable)
        handler.postDelayed(autoStopRunnable, settings.ringDurationMinutes.coerceAtLeast(1) * 60_000L)
    }

    private var targetVolume: Float = 1f

    private fun postForegroundNotification(timerId: Long, label: String): Boolean {
        val notification = TimerNotifier.buildRingNotification(this, timerId, label)
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    TimerNotifier.RING_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                )
            } else {
                startForeground(TimerNotifier.RING_NOTIFICATION_ID, notification)
            }
            true
        }.getOrElse {
            // The system refused foreground promotion; fall back to a heads-up notification.
            TimerNotifier.notifyFinished(this, timerId, label)
            stopPlaybackOnly()
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            stopSelf()
            false
        }
    }

    private fun restartTimerAndStop(timerId: Long) {
        val container = (application as? ClockApplication)?.container
        val timer = container?.repository?.loadTimers()?.firstOrNull { it.id == timerId }
        if (container != null && timer != null) {
            val now = System.currentTimeMillis()
            val restarted = TimerFiring.restart(timer, now)
            val updated = container.repository.loadTimers()
                .map { if (it.id == timerId) restarted else it }
            container.repository.saveTimers(updated)
            restarted.state.endAtMillis?.let { endAt ->
                container.timerScheduler.schedule(timer.id, endAt, timer.label)
            }
            sendBroadcast(Intent(ACTION_TIMER_CHANGED).setPackage(packageName))
        }
        stopRingingAndSelf()
    }

    private fun stopRingingAndSelf() {
        stopPlaybackOnly()
        val timerId = ringingTimerId
        if (timerId != null) TimerNotifier.cancelRing(this, timerId)
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    private fun stopPlaybackOnly() {
        handler.removeCallbacks(autoStopRunnable)
        player?.let { current ->
            runCatching { if (current.isPlaying) current.stop() }
            runCatching { current.release() }
        }
        player = null
        runCatching { vibrator?.cancel() }
        vibrator = null
        releaseWakeLock()
        ringingTimerId = null
        ringingLabel = ""
    }

    private fun acquireWakeLock() {
        val manager = getSystemService(PowerManager::class.java) ?: return
        runCatching {
            val lock = manager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "zenkit:timer-ring")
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
        // Never start below 50% so the timer is audible even if the alarm stream was left low.
        return (current / max).coerceIn(0.5f, 1f)
    }

    private fun startVibration() {
        val target = systemVibrator() ?: return
        vibrator = target
        runCatching {
            target.vibrate(VibrationEffect.createWaveform(VIBRATION_PATTERN, 0))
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
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.zenkit.clock.action.TIMER_RING_START"
        const val ACTION_STOP = "com.zenkit.clock.action.TIMER_RING_STOP"
        const val ACTION_RESTART = "com.zenkit.clock.action.TIMER_RING_RESTART"
        const val ACTION_TIMER_CHANGED = "com.zenkit.clock.action.TIMER_CHANGED"
        const val EXTRA_TIMER_ID = "extra_timer_id"
        const val EXTRA_LABEL = "extra_timer_label"
        const val EXTRA_DURATION = "extra_timer_duration"
        private val VIBRATION_PATTERN = longArrayOf(0L, 600L, 400L)

        /**
         * Starts (or re-foregrounds) the timer ringing service. Returns false when the system
         * blocks the foreground-service start from the background.
         */
        fun start(context: Context, timer: CountdownTimer): Boolean {
            val intent = Intent(context, TimerRingService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TIMER_ID, timer.id)
                putExtra(EXTRA_LABEL, timer.label)
                putExtra(EXTRA_DURATION, timer.state.durationMillis)
            }
            return runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                true
            }.getOrDefault(false)
        }

        fun stop(context: Context) {
            sendAction(context, ACTION_STOP)
        }

        private fun sendAction(context: Context, action: String) {
            runCatching {
                context.startService(Intent(context, TimerRingService::class.java).setAction(action))
            }
        }
    }
}
