package com.zenkit.clock.alarm

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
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
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.clock.ClockApplication
import com.zenkit.clock.R
import com.zenkit.clock.domain.time.AlarmRingtone
import com.zenkit.clock.domain.time.ClockSettings
import com.zenkit.clock.domain.time.DismissMode
import com.zenkit.clock.domain.time.FlipDetector
import com.zenkit.clock.domain.time.RingAlert
import com.zenkit.clock.domain.time.RingVolume
import com.zenkit.clock.domain.time.ShakeDetector
import com.zenkit.clock.domain.time.TimeFormat
import com.zenkit.clock.domain.time.VibrateMode
import com.zenkit.clock.ui.ClockMotion
import com.zenkit.clock.ui.PrimaryActionButton
import com.zenkit.clock.ui.SecondaryActionButton
import com.zenkit.clock.ui.ZenCard
import com.zenkit.clock.ui.clockDigitsStyle
import com.zenkit.clock.ui.mutedContentColor
import com.zenkit.clock.ui.theme.ClockDesign
import com.zenkit.clock.ui.theme.ClockTheme
import java.io.File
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
 * Depending on [ClockSettings.dismissMode] it also listens for the volume key, a shake or a flip.
 */
class RingActivity : ComponentActivity() {
    private val handler = Handler(Looper.getMainLooper())
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var accelerometerListener: SensorEventListener? = null
    private var settings: ClockSettings = ClockSettings()
    private var customRingtoneFile: File? = null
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
        val container = (application as? ClockApplication)?.container
        settings = container?.repository?.loadSettings() ?: ClockSettings()
        customRingtoneFile = container?.customRingtoneStore?.takeIf { it.exists() }?.file
        currentAlert = alert
        setContent {
            ClockTheme {
                val shown = currentAlert
                if (shown != null) {
                    RingScreen(
                        alert = shown,
                        dismissMode = settings.dismissMode,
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
        targetVolume = alarmStreamFraction()
        val player = createPlayer(alert.ringtone, attributes)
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
        startGestureDetection()
        handler.removeCallbacks(autoStopRunnable)
        handler.postDelayed(autoStopRunnable, settings.ringDurationMinutes.coerceAtLeast(1) * 60_000L)
    }

    /**
     * Builds the looping ringtone player. Custom ringtones play from app-private storage, falling back
     * to the built-in morning tone when the file is missing or cannot be decoded.
     */
    private fun createPlayer(ringtone: AlarmRingtone, attributes: AudioAttributes): MediaPlayer? {
        if (ringtone == AlarmRingtone.CUSTOM) {
            val file = customRingtoneFile
            if (file != null) {
                val fromFile = runCatching {
                    MediaPlayer().apply {
                        setAudioAttributes(attributes)
                        setDataSource(file.absolutePath)
                        prepare()
                    }
                }.getOrNull()
                if (fromFile != null) return fromFile
            }
            return runCatching { MediaPlayer.create(this, R.raw.ring_morning, attributes, 0) }.getOrNull()
        }
        val resId = when (ringtone) {
            AlarmRingtone.BREEZE -> R.raw.ring_breeze
            AlarmRingtone.BELL -> R.raw.ring_bell
            AlarmRingtone.MORNING, AlarmRingtone.DEFAULT, AlarmRingtone.CUSTOM -> R.raw.ring_morning
        }
        return runCatching { MediaPlayer.create(this, resId, attributes, 0) }.getOrNull()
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
        stopGestureDetection()
    }

    /** Registers the accelerometer only when the configured dismiss mode uses shake or flip. */
    private fun startGestureDetection() {
        stopGestureDetection()
        val mode = settings.dismissMode
        if (mode != DismissMode.SHAKE && mode != DismissMode.FLIP) return
        val manager = getSystemService(SensorManager::class.java) ?: return
        val sensor = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        val shakeDetector = if (mode == DismissMode.SHAKE) ShakeDetector() else null
        val flipDetector = if (mode == DismissMode.FLIP) FlipDetector() else null
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (currentAlert == null) return
                val timestampMillis = event.timestamp / 1_000_000L
                val triggered = shakeDetector?.onSample(event.values[0], event.values[1], event.values[2], timestampMillis) == true ||
                    flipDetector?.onSample(event.values[0], event.values[1], event.values[2], timestampMillis) == true
                if (triggered) {
                    handler.post {
                        if (currentAlert != null) finishRing()
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        val registered = runCatching {
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        }.getOrDefault(false)
        if (registered) accelerometerListener = listener
    }

    private fun stopGestureDetection() {
        val listener = accelerometerListener ?: return
        accelerometerListener = null
        runCatching { getSystemService(SensorManager::class.java)?.unregisterListener(listener) }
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
    dismissMode: DismissMode,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val palette = ClockDesign.palette
    val dismissHint = when (dismissMode) {
        DismissMode.VOLUME_KEY -> stringResource(R.string.alarm_ring_volume_hint)
        DismissMode.SHAKE -> stringResource(R.string.alarm_ring_shake_hint)
        DismissMode.FLIP -> stringResource(R.string.alarm_ring_flip_hint)
        DismissMode.BUTTON -> null
    }
    val today = LocalDate.now()
    val label = alert.label.ifBlank { stringResource(R.string.alarm_ring_label_default) }
    val dateText = "${TimeFormat.formatShortDate(today)} ${TimeFormat.weekdayShort(today.dayOfWeek)}"

    // One-shot entrance: header fades, the big time pops in, the action sheet rises from the bottom.
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val headerAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(ClockMotion.SLOW_MS),
        label = "ring-header-alpha",
    )
    val timeAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(360, delayMillis = 60),
        label = "ring-time-alpha",
    )
    val timeScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.84f,
        animationSpec = ClockMotion.spatialSpring(dampingRatio = 0.62f, stiffness = 250f),
        label = "ring-time-scale",
    )
    val sheetAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(ClockMotion.SLOW_MS, delayMillis = 160),
        label = "ring-sheet-alpha",
    )
    val sheetOffset by animateDpAsState(
        targetValue = if (entered) 0.dp else 64.dp,
        animationSpec = ClockMotion.spatialSpring(dampingRatio = 0.82f, stiffness = 300f),
        label = "ring-sheet-offset",
    )

    // Slow breathing rings behind the time so the screen feels "alive" while ringing.
    val infinite = rememberInfiniteTransition(label = "ring-pulse")
    val ringProgress = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "ring-pulse-value",
    )
    val glowAlpha = infinite.animateFloat(
        initialValue = 0.10f,
        targetValue = 0.22f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "ring-glow-value",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        colors.primary.copy(alpha = if (palette.isDark) 0.30f else 0.22f),
                        palette.backgroundTop,
                        palette.backgroundBottom,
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
            Column(
                modifier = Modifier.graphicsLayer { alpha = headerAlpha },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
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
            }
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier.size(320.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val c = center
                    val base = size.minDimension * 0.5f
                    val glow = glowAlpha.value
                    val p = ringProgress.value
                    drawCircle(color = colors.primary.copy(alpha = glow * 0.55f), radius = base * 0.86f, center = c)
                    // Two expanding rings, half a cycle apart.
                    for (phase in 0..1) {
                        val t = (p + phase * 0.5f) % 1f
                        drawCircle(
                            color = colors.primary.copy(alpha = (1f - t) * 0.26f),
                            radius = base * (0.62f + 0.36f * t),
                            center = c,
                            style = Stroke(width = 1.5.dp.toPx()),
                        )
                    }
                }
                Text(
                    text = TimeFormat.formatTime(alert.hour, alert.minute),
                    modifier = Modifier.graphicsLayer {
                        alpha = timeAlpha
                        scaleX = timeScale
                        scaleY = timeScale
                    },
                    style = clockDigitsStyle(88, FontWeight.W200),
                    color = colors.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
            if (alert.snoozeEnabled && alert.snoozeRemaining > 0) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.alarm_ring_snooze_remaining, alert.snoozeRemaining),
                    modifier = Modifier.graphicsLayer { alpha = timeAlpha },
                    style = MaterialTheme.typography.bodyMedium,
                    color = mutedContentColor(),
                )
            }
            Spacer(Modifier.weight(1.1f))
            ZenCard(
                modifier = Modifier
                    .offset { IntOffset(0, sheetOffset.roundToPx()) }
                    .graphicsLayer { alpha = sheetAlpha },
                containerColor = palette.card,
            ) {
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
                    if (dismissHint != null) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = dismissHint,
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
