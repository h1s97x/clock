package com.zenkit.clock.data

import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.CountdownState
import com.zenkit.clock.domain.time.CountdownTimer
import com.zenkit.clock.domain.time.StopwatchState
import java.time.DayOfWeek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StateCodecTest {
    @Test
    fun `zone ids round trip and deduplicate`() {
        val encoded = StateCodec.encodeZoneIds(listOf("Asia/Tokyo", "Europe/London", "Asia/Tokyo", " "))
        assertEquals(listOf("Asia/Tokyo", "Europe/London"), StateCodec.decodeZoneIds(encoded))
        assertTrue(StateCodec.decodeZoneIds(null).isEmpty())
        assertTrue(StateCodec.decodeZoneIds("").isEmpty())
    }

    @Test
    fun `stopwatch running state round trips`() {
        val state = StopwatchState(
            startedAtElapsedMillis = 12_345L,
            accumulatedBeforeStartMillis = 2_000L,
            lapEndMillis = listOf(1_200L, 2_500L),
            status = StopwatchState.Status.RUNNING,
        )
        assertEquals(state, StateCodec.decodeStopwatch(StateCodec.encodeStopwatch(state)))
    }

    @Test
    fun `stopwatch paused state round trips`() {
        val state = StopwatchState(
            accumulatedBeforeStartMillis = 5_000L,
            lapEndMillis = listOf(5_000L),
            status = StopwatchState.Status.PAUSED,
        )
        assertEquals(state, StateCodec.decodeStopwatch(StateCodec.encodeStopwatch(state)))
    }

    @Test
    fun `malformed stopwatch falls back to idle or paused`() {
        assertEquals(StopwatchState(), StateCodec.decodeStopwatch("garbage"))
        assertEquals(StopwatchState(), StateCodec.decodeStopwatch(null))
        // Running without a start timestamp cannot continue, so it degrades to paused at zero.
        val degraded = StateCodec.decodeStopwatch("1|RUNNING|abc|0|")
        assertEquals(StopwatchState.Status.PAUSED, degraded.status)
        assertEquals(null, degraded.startedAtElapsedMillis)
        assertEquals(0L, degraded.accumulatedBeforeStartMillis)
    }

    @Test
    fun `timers round trip all statuses`() {
        val timers = listOf(
            CountdownTimer(1, state = CountdownState(10_000, endAtMillis = 20_000, status = CountdownState.Status.RUNNING)),
            CountdownTimer(2, state = CountdownState(60_000, remainingWhenPausedMillis = 30_000, status = CountdownState.Status.PAUSED)),
            CountdownTimer(3, state = CountdownState(5_000, status = CountdownState.Status.IDLE)),
            CountdownTimer(4, state = CountdownState(5_000, remainingWhenPausedMillis = 0, status = CountdownState.Status.FINISHED)),
        )
        assertEquals(timers, StateCodec.decodeTimers(StateCodec.encodeTimers(timers)))
    }

    @Test
    fun `malformed timer lines are skipped`() {
        val raw = listOf(
            "1|1|10000|20000||RUNNING",
            "broken|line",
            "1|2|not-a-number|||IDLE",
            "1|3|5000|||FINISHED",
        ).joinToString("\n")
        assertEquals(listOf(1L, 3L), StateCodec.decodeTimers(raw).map { it.id })
    }

    @Test
    fun `alarms round trip with labels containing separators`() {
        val alarms = listOf(
            Alarm(
                id = 1,
                hour = 7,
                minute = 30,
                label = "起床|早餐\\准备",
                repeatDays = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
                enabled = true,
            ),
            Alarm(
                id = 2,
                hour = 22,
                minute = 0,
                label = "",
                repeatDays = emptySet(),
                enabled = false,
            ),
        )
        assertEquals(alarms, StateCodec.decodeAlarms(StateCodec.encodeAlarms(alarms)))
    }

    @Test
    fun `malformed alarms are skipped`() {
        val raw = listOf(
            "1|1|25|90|lunch|0|1",
            "1|2|bad|30|broken|0|1",
            "1|3|6|45|早起|1|0",
        ).joinToString("\n")
        val decoded = StateCodec.decodeAlarms(raw)
        assertEquals(2, decoded.size)
        assertEquals(23, decoded[0].hour)
        assertEquals(59, decoded[0].minute)
        assertEquals(setOf(DayOfWeek.MONDAY), decoded[1].repeatDays)
        assertEquals(false, decoded[1].enabled)
        assertTrue(StateCodec.decodeAlarms("nope").isEmpty())
        assertNull(StateCodec.decodeAlarms(null).firstOrNull())
    }
}
