package com.zenkit.clock.alarm

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.zenkit.clock.ClockApplication
import com.zenkit.clock.R
import com.zenkit.clock.domain.time.ClockSettings
import com.zenkit.clock.domain.time.DismissMode
import com.zenkit.clock.domain.time.FlipDetector
import com.zenkit.clock.domain.time.FontScale
import com.zenkit.clock.domain.time.MissionChallenge
import com.zenkit.clock.domain.time.RingAlert
import com.zenkit.clock.domain.time.RingSwipe
import com.zenkit.clock.domain.time.RingSwipeAction
import com.zenkit.clock.domain.time.ShakeDetector
import com.zenkit.clock.domain.time.TimeFormat
import com.zenkit.clock.domain.time.WakeMission
import com.zenkit.clock.domain.time.WakeMissionType
import com.zenkit.clock.ui.ClockMotion
import com.zenkit.clock.ui.PrimaryActionButton
import com.zenkit.clock.ui.SecondaryActionButton
import com.zenkit.clock.ui.ZenCard
import com.zenkit.clock.ui.clockDigitsStyle
import com.zenkit.clock.ui.mutedContentColor
import com.zenkit.clock.ui.theme.ClockDesign
import com.zenkit.clock.ui.theme.ClockTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Starts the alarm ring experience: hands playback, vibration and the high-priority full-screen
 * notification to [AlarmRingService]. If the foreground start is blocked by the OS, degrades to a
 * notification plus a direct activity launch attempt.
 */
object RingLauncher {
    fun start(context: Context, alert: RingAlert) {
        if (AlarmRingService.start(context, alert)) return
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
 * Full-screen alarm ring page (UI, volume-key / shake / flip dismissal). Sound, vibration,
 * fade-in, auto-stop, notification and snooze scheduling are owned by [AlarmRingService]; this
 * activity only reflects the alive session and forwards dismiss / snooze actions to the service.
 */
class RingActivity : ComponentActivity() {
    private val handler = Handler(Looper.getMainLooper())
    private var accelerometerListener: SensorEventListener? = null
    private var settings: ClockSettings = ClockSettings()

    private var currentAlert by mutableStateOf<RingAlert?>(null)
    private var missionChallenge by mutableStateOf<MissionChallenge?>(null)
    private var missionInput by mutableStateOf("")
    private var missionError by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // While ringing, back must not dismiss the alarm: only the buttons (or volume key) end it.
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() = Unit
            },
        )
        applyShowOnLockScreen()
        val alert = RingAlertExtras.read(intent)
        if (alert == null) {
            finish()
            return
        }
        val container = (application as? ClockApplication)?.container
        settings = container?.repository?.loadSettings() ?: ClockSettings()
        currentAlert = alert
        setContent {
            val baseDensity = LocalDensity.current
            val fontScale = FontScale.resolve(settings.fontScale, baseDensity.fontScale)
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale),
            ) {
                ClockTheme {
                    val shown = currentAlert
                    if (shown != null) {
                        RingScreen(
                            alert = shown,
                            dismissMode = settings.dismissMode,
                            missionChallenge = missionChallenge,
                            missionInput = missionInput,
                            missionError = missionError,
                            onMissionInputChange = { value ->
                                missionInput = value.take(40)
                                if (missionError) missionError = false
                            },
                            onMissionSubmit = ::submitMission,
                            onMissionCancel = ::cancelMission,
                            onSnooze = ::snooze,
                            onDismiss = ::requestDismiss,
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }
        // Ensures the foreground service is ringing (e.g. when opened from the notification tap).
        AlarmRingService.start(this, alert)
        startGestureDetection()
        observeRingSession()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val alert = RingAlertExtras.read(intent) ?: return
        resetMission()
        currentAlert = alert
        AlarmRingService.start(this, alert)
        startGestureDetection()
    }

    override fun onDestroy() {
        stopGestureDetection()
        super.onDestroy()
    }

    /** Finishes the page once the service stops ringing (dismissed elsewhere or auto-stopped by timeout). */
    private fun observeRingSession() {
        lifecycleScope.launch {
            var sawActive = AlarmRingSession.activeAlert.value != null
            AlarmRingSession.activeAlert.collect { active ->
                when {
                    active != null -> {
                        sawActive = true
                        if (currentAlert?.alarmId != active.alarmId) resetMission()
                        currentAlert = active
                    }

                    sawActive -> {
                        resetMission()
                        currentAlert = null
                        if (!isFinishing) finish()
                    }
                }
            }
        }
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
            requestDismiss()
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
                        if (currentAlert != null) requestDismiss()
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

    private fun snooze() {
        resetMission()
        AlarmRingService.snooze(this)
        finishRing()
    }

    /** Gate for every dismiss path (button, swipe, volume key, shake, flip): missions must be solved first. */
    private fun requestDismiss() {
        val alert = currentAlert ?: return
        if (alert.wakeMission == WakeMissionType.NONE) {
            dismiss()
            return
        }
        if (missionChallenge == null) {
            val challenge = WakeMission.generate(alert.wakeMission)
            if (challenge == null) {
                dismiss()
            } else {
                missionInput = ""
                missionError = false
                missionChallenge = challenge
            }
        }
    }

    private fun submitMission() {
        val challenge = missionChallenge ?: return
        if (WakeMission.check(challenge, missionInput)) {
            resetMission()
            dismiss()
        } else {
            missionError = true
        }
    }

    private fun cancelMission() = resetMission()

    private fun resetMission() {
        missionChallenge = null
        missionInput = ""
        missionError = false
    }

    private fun dismiss() {
        resetMission()
        AlarmRingService.dismiss(this)
        finishRing()
    }

    private fun finishRing() {
        currentAlert = null
        if (!isFinishing) finish()
    }

    companion object {
        fun intent(context: Context, alert: RingAlert): Intent =
            RingAlertExtras.write(Intent(context, RingActivity::class.java), alert)
    }
}

@Composable
fun RingScreen(
    alert: RingAlert,
    dismissMode: DismissMode,
    missionChallenge: MissionChallenge?,
    missionInput: String,
    missionError: Boolean,
    onMissionInputChange: (String) -> Unit,
    onMissionSubmit: () -> Unit,
    onMissionCancel: () -> Unit,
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
    val canSnoozeNow = alert.canSnooze()

    // Horizontal swipe: left = snooze (only when allowed), right = dismiss. Buttons stay for TalkBack.
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var containerWidth by remember { mutableIntStateOf(0) }
    val animatedDragX by animateFloatAsState(
        targetValue = if (dragging) RingSwipe.translate(dragX, canSnoozeNow) else 0f,
        animationSpec = tween(if (dragging) 0 else 180),
        label = "ring-swipe-offset",
    )
    val dragAction = if (dragging) {
        RingSwipe.action(dragX, 0f, containerWidth.toFloat(), canSnoozeNow)
    } else {
        RingSwipeAction.NONE
    }
    val gestureHint = when {
        dragAction == RingSwipeAction.SNOOZE -> stringResource(R.string.alarm_ring_swipe_release_snooze)
        dragAction == RingSwipeAction.DISMISS -> stringResource(R.string.alarm_ring_swipe_release_dismiss)
        canSnoozeNow -> stringResource(R.string.alarm_ring_swipe_hint_both)
        else -> stringResource(R.string.alarm_ring_swipe_hint_dismiss)
    }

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
            .onSizeChanged { containerWidth = it.width }
            .pointerInput(alert, canSnoozeNow) {
                val velocityTracker = VelocityTracker()
                detectHorizontalDragGestures(
                    onDragStart = {
                        velocityTracker.resetTracking()
                        dragging = true
                        dragX = 0f
                    },
                    onDragEnd = {
                        val velocityX = runCatching { velocityTracker.calculateVelocity().x }.getOrDefault(0f)
                        val action = RingSwipe.action(dragX, velocityX, containerWidth.toFloat(), canSnoozeNow)
                        dragging = false
                        dragX = 0f
                        when (action) {
                            RingSwipeAction.SNOOZE -> onSnooze()
                            RingSwipeAction.DISMISS -> onDismiss()
                            RingSwipeAction.NONE -> Unit
                        }
                    },
                    onDragCancel = {
                        dragging = false
                        dragX = 0f
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        val width = containerWidth.toFloat()
                        dragX = if (width > 0f) (dragX + dragAmount).coerceIn(-width, width) else dragX + dragAmount
                    },
                )
            }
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
                .graphicsLayer { translationX = animatedDragX }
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
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = gestureHint,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = if (dragAction != RingSwipeAction.NONE) colors.primary else mutedContentColor(),
                        textAlign = TextAlign.Center,
                    )
                    if (dismissHint != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = dismissHint,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = mutedContentColor(),
                        )
                    }
                    if (alert.wakeMission != WakeMissionType.NONE) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.alarm_ring_mission_required),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = colors.primary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            Spacer(Modifier.height(36.dp))
        }
    }

    if (missionChallenge != null) {
        val typedMission = missionChallenge.type == WakeMissionType.TYPING
        val memoryMission = missionChallenge.type == WakeMissionType.MEMORY
        var revealSeconds by remember(missionChallenge) {
            mutableIntStateOf(if (memoryMission) MEMORY_REVEAL_SECONDS else 0)
        }
        LaunchedEffect(missionChallenge) {
            while (revealSeconds > 0) {
                delay(1_000L)
                revealSeconds -= 1
            }
        }
        val revealing = memoryMission && revealSeconds > 0
        AlertDialog(
            onDismissRequest = onMissionCancel,
            title = {
                Text(
                    text = stringResource(
                        if (revealing) {
                            R.string.alarm_ring_mission_memory_reveal_title
                        } else {
                            R.string.alarm_ring_mission_title
                        },
                    ),
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (revealing) {
                        Text(
                            text = stringResource(R.string.alarm_ring_mission_memory_reveal_hint, revealSeconds),
                            style = MaterialTheme.typography.bodyMedium,
                            color = mutedContentColor(),
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = missionChallenge.prompt,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.primary,
                            textAlign = TextAlign.Center,
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.alarm_ring_mission_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = mutedContentColor(),
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = if (memoryMission) {
                                stringResource(R.string.alarm_ring_mission_memory_prompt)
                            } else {
                                missionChallenge.prompt
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.primary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(14.dp))
                        OutlinedTextField(
                            value = missionInput,
                            onValueChange = onMissionInputChange,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            isError = missionError,
                            placeholder = {
                                Text(
                                    stringResource(
                                        when {
                                            typedMission -> R.string.alarm_ring_mission_typing_placeholder
                                            memoryMission -> R.string.alarm_ring_mission_memory_placeholder
                                            else -> R.string.alarm_ring_mission_math_placeholder
                                        },
                                    ),
                                )
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = if (typedMission) KeyboardType.Text else KeyboardType.Number,
                            ),
                        )
                        if (missionError) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.alarm_ring_mission_wrong),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.error,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (!revealing) {
                    TextButton(onClick = onMissionSubmit) {
                        Text(text = stringResource(R.string.alarm_ring_mission_submit))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = onMissionCancel) {
                    Text(text = stringResource(R.string.alarm_ring_mission_cancel))
                }
            },
        )
    }
}

/** Seconds the digits stay visible before a memory mission starts accepting input. */
private const val MEMORY_REVEAL_SECONDS = 6
