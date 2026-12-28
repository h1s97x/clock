package com.zenkit.clock.alarm

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.clock.ClockApplication
import com.zenkit.clock.R
import com.zenkit.clock.domain.time.AlarmRingtone
import com.zenkit.clock.domain.time.ClockSettings
import com.zenkit.clock.domain.time.DismissMode
import com.zenkit.clock.domain.time.RingAlert
import com.zenkit.clock.domain.time.RingVolume
import com.zenkit.clock.domain.time.TimeFormat
import com.zenkit.clock.domain.time.VibrateMode
import com.zenkit.clock.ui.PrimaryActionButton
import com.zenkit.clock.ui.SecondaryActionButton
import com.zenkit.clock.ui.ZenCard
import com.zenkit.clock.ui.clockDigitsStyle
import com.zenkit.clock.ui.mutedContentColor
import com.zenkit.clock.ui.theme.ClockTheme
import java.time.LocalDate

/** Starts the full-screen ring experience: posts the full-screen-intent notification and opens [RingActivity]. */
object RingLauncher {
    fun start(context: Context, alert: RingAlert) {
        AlarmNotifier.notifyRing(context, alert)
        runCatching {
            val intent = RingActivity.intent(context, alert).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_NO_USER_ACTION,
            )
            context.startActivity(intent)
        }
    }
}

/**
 * Full-screen alarm ring page. Plays the ringtone (with optional fade-in), vibrates according to
 * [VibrateMode], stops automatically after the configured ring duration, and offers 稍后提醒 / 关闭.
 */
class RingActivity : ComponentActivity() {
    private val handler = Handler(Looper.getMainLooper())
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var settings: ClockSettings = ClockSettings()
    private var targetVolume: Float = 1f
    private var fadeStartedAt: Long = 0L

    private var currentAlert by mutableStateOf<RingAlert?>(null)

    private val fadeRunnable = object : Runnable {
        override fun run() {
            val player = mediaPlayer ?: return
            val elapsed = SystemClock.elapsedRealtime() - fadeStartedAt
            val volume = RingVolume.at(elapsed, settings.fadeInEnabled, targetVolume)
            runCatching { player.setVolume(volume, volume) }
            if (settings.fadeInEnabled && elapsed < RingVolume.FADE_DURATION_MILLIS) {
                handler.postDelayed(this, VOLUME_TICK_MILLIS)
            }
        }
    }

    private val autoStopRunnable = Runnable { finishRing() }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // While ringing, back must not dismiss the alarm: only the buttons (or volume key) end it.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })
        applyShowOnLockScreen()
        val alert = RingAlertExtras.read(intent)
        if (alert == null) {
            finish()
            return
        }
        settings = (application as? ClockApplication)?.container?.repository?.loadSettings() ?: ClockSettings()
        currentAlert = alert
        setContent {
            ClockTheme {
                val shown = currentAlert
                if (shown != null) {
                    RingScreen(
                        alert = shown,
                        volumeKeyDismiss = settings.dismissMode == DismissMode.VOLUME_KEY,
                        onSnooze = ::snooze,
                        onDismiss = ::dismiss,
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize())
                }
            }
        }
        startRinging(alert)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val alert = RingAlertExtras.read(intent) ?: return
        stopRinging()
        currentAlert = alert
        startRinging(alert)
    }

    override fun onDestroy() {
        stopRinging()
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (settings.dismissMode == DismissMode.VOLUME_KEY &&
            event.action == KeyEvent.ACTION_DOWN &&
            (
                event.keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
                    event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
                    event.keyCode == KeyEvent.KEYCODE_VOLUME_MUTE
                )
        ) {
            finishRing()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun applyShowOnLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun startRinging(alert: RingAlert) {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val resId = when (alert.ringtone) {
            AlarmRingtone.MORNING -> R.raw.ring_morning
            AlarmRingtone.BREEZE -> R.raw.ring_breeze
            AlarmRingtone.BELL -> R.raw.ring_bell
            AlarmRingtone.DEFAULT -> R.raw.ring_morning
        }
        targetVolume = alarmStreamFraction()
        val player = runCatching { MediaPlayer.create(this, resId, attributes, 0) }.getOrNull()
        mediaPlayer = player
        if (player != null) {
            runCatching {
                player.isLooping = true
                val initial = if (settings.fadeInEnabled) 0f else targetVolume
                player.setVolume(initial, initial)
                player.start()
            }
            fadeStartedAt = SystemClock.elapsedRealtime()
            handler.removeCallbacks(fadeRunnable)
            handler.post(fadeRunnable)
        }
        startVibration(alert.vibrate)
        handler.removeCallbacks(autoStopRunnable)
        handler.postDelayed(autoStopRunnable, settings.ringDurationMinutes.coerceAtLeast(1) * 60_000L)
    }

    private fun stopRinging() {
        handler.removeCallbacks(fadeRunnable)
        handler.removeCallbacks(autoStopRunnable)
        mediaPlayer?.let { player ->
            runCatching { if (player.isPlaying) player.stop() }
            runCatching { player.release() }
        }
        mediaPlayer = null
        runCatching { vibrator?.cancel() }
        vibrator = null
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

    private fun snooze() {
        val alert = currentAlert
        if (alert == null || !alert.canSnooze()) {
            finishRing()
            return
        }
        val now = System.currentTimeMillis()
        val app = application as? ClockApplication
        app?.container?.alarmScheduler?.scheduleSnooze(alert.afterSnooze(), alert.snoozeTriggerAtMillis(now))
        finishRing()
    }

    private fun dismiss() {
        finishRing()
    }

    private fun finishRing() {
        stopRinging()
        AlarmNotifier.cancelRing(this)
        currentAlert = null
        finish()
    }

    companion object {
        private const val VOLUME_TICK_MILLIS = 200L

        fun intent(context: Context, alert: RingAlert): Intent =
            RingAlertExtras.write(Intent(context, RingActivity::class.java), alert)
    }
}

@Composable
fun RingScreen(
    alert: RingAlert,
    volumeKeyDismiss: Boolean,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val today = LocalDate.now()
    val label = alert.label.ifBlank { stringResource(R.string.alarm_ring_label_default) }
    val dateText = "${TimeFormat.formatShortDate(today)} ${TimeFormat.weekdayShort(today.dayOfWeek)}"
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        colors.primary.copy(alpha = 0.22f),
                        colors.background,
                        colors.background,
                    ),
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(44.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = dateText,
                style = MaterialTheme.typography.bodyMedium,
                color = mutedContentColor(),
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = TimeFormat.formatTime(alert.hour, alert.minute),
                style = clockDigitsStyle(88, FontWeight.W200),
                color = colors.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            if (alert.snoozeEnabled && alert.snoozeRemaining > 0) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.alarm_ring_snooze_remaining, alert.snoozeRemaining),
                    style = MaterialTheme.typography.bodyMedium,
                    color = mutedContentColor(),
                )
            }
            Spacer(Modifier.weight(1.15f))
            ZenCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (alert.canSnooze()) {
                        PrimaryActionButton(
                            text = stringResource(R.string.alarm_ring_snooze_button, alert.snoozeIntervalMinutes),
                            onClick = onSnooze,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(60.dp),
                        )
                        Spacer(Modifier.height(14.dp))
                    }
                    SecondaryActionButton(
                        text = stringResource(R.string.alarm_ring_dismiss),
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp),
                    )
                    if (volumeKeyDismiss) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.alarm_ring_volume_hint),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = mutedContentColor(),
                        )
                    }
                }
            }
            Spacer(Modifier.height(36.dp))
        }
    }
}
