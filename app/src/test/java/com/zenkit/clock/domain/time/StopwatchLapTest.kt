package com.zenkit.clock.domain.time

import kotlin.test.Test
import kotlin.test.assertEquals

class StopwatchLapTest {
    @Test
    fun `laps compute split durations from cumulative ends`() {
        val state = StopwatchState(
            lapEndMillis = listOf(1_200, 2_500, 5_000),
        )

        val laps = Stopwatch.laps(state)

        assertEquals(3, laps.size)
        assertEquals(LapRecord(index = 1, lapMillis = 1_200, totalMillis = 1_200), laps[0])
        assertEquals(LapRecord(index = 2, lapMillis = 1_300, totalMillis = 2_500), laps[1])
        assertEquals(LapRecord(index = 3, lapMillis = 2_500, totalMillis = 5_000), laps[2])
    }

    @Test
    fun `no laps returns empty list`() {
        assertEquals(emptyList(), Stopwatch.laps(StopwatchState()))
    }
}
