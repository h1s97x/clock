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
 * While [active] is false the clock refreshes once and then stops ticking so idle screens
 * (for example a timer page with nothing running) cost no recompositions.
 */
@Composable
fun rememberWallClockMillis(intervalMs: Long = 1_000L, active: Boolean = true): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(intervalMs, active) {
        now = System.currentTimeMillis()
        if (!active) return@LaunchedEffect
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
 * Ticking monotonic clock exposed as [State] so callers can read it late (inside a LazyColumn
 * item or a draw lambda) and keep the 60 fps updates scoped to the smallest possible recompose.
 * Requests at least one update per display frame when [intervalMs] <= 16; stops while [active]
 * is false (elapsed time is frozen anyway when paused/idle).
 */
@Composable
fun rememberElapsedRealtimeState(intervalMs: Long = 16L, active: Boolean = true): State<Long> {
    val state = remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(intervalMs, active) {
        state.longValue = SystemClock.elapsedRealtime()
        if (!active) return@LaunchedEffect
        if (intervalMs <= 16L) {
            while (true) {
                withFrameMillis { state.longValue = SystemClock.elapsedRealtime() }
            }
        } else {
            while (true) {
                delay(intervalMs)
                state.longValue = SystemClock.elapsedRealtime()
            }
        }
    }
    return state
}

/**
 * Ticking monotonic clock for the stopwatch. Stops updating while [active] is false
 * (elapsed time is frozen anyway when paused/idle).
 */
@Composable
fun rememberElapsedRealtime(intervalMs: Long = 32L, active: Boolean = true): Long =
    rememberElapsedRealtimeState(intervalMs, active).value
