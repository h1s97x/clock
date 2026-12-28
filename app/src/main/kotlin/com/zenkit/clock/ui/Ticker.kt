package com.zenkit.clock.ui

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import kotlinx.coroutines.delay

/**
 * Ticking wall clock for the clock / world clock screens.
 * When [intervalMs] is at least one second the update is aligned to the second boundary.
 */
@Composable
fun rememberWallClockMillis(intervalMs: Long = 1_000L): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(intervalMs) {
        while (true) {
            val current = System.currentTimeMillis()
            now = current
            val wait = if (intervalMs >= 1_000L) {
                (1_000L - current % 1_000L).coerceAtLeast(1L)
            } else {
                intervalMs
            }
            delay(wait)
        }
    }
    return now
}

/**
 * Wall clock refreshed on every display frame, exposed as state so it can be read only inside a
 * draw lambda (`Canvas { nowState.longValue }`) — the 60 fps updates then invalidate drawing
 * instead of recomposing.
 */
@Composable
fun rememberFrameClockState(): State<Long> {
    val state = remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameMillis { state.longValue = System.currentTimeMillis() }
        }
    }
    return state
}

/** Wall clock refreshed on every display frame (recomposes the caller; prefer [rememberFrameClockState] in Canvas). */
@Composable
fun rememberFrameClockMillis(): Long = rememberFrameClockState().value

/**
 * Ticking monotonic clock for the stopwatch. Stops updating while [active] is false
 * (elapsed time is frozen anyway when paused/idle).
 */
@Composable
fun rememberElapsedRealtime(intervalMs: Long = 32L, active: Boolean = true): Long {
    var value by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(intervalMs, active) {
        value = SystemClock.elapsedRealtime()
        while (active) {
            delay(intervalMs)
            value = SystemClock.elapsedRealtime()
        }
    }
    return value
}
