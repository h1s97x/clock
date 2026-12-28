package com.zenkit.clock.data

import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.CountdownTimer
import com.zenkit.clock.domain.time.StopwatchState
import java.time.ZoneId

class ClockRepository(
    private val store: KeyValueStore,
) {
    fun loadWorldZoneIds(): List<String> {
        val raw = store.getString(KEY_WORLD_ZONES) ?: return DEFAULT_WORLD_ZONE_IDS
        return StateCodec.decodeZoneIds(raw).filter { zoneId ->
            runCatching { ZoneId.of(zoneId) }.isSuccess
        }
    }

    fun saveWorldZoneIds(ids: List<String>) {
        store.putString(KEY_WORLD_ZONES, StateCodec.encodeZoneIds(ids))
    }

    fun loadStopwatch(): StopwatchState =
        StateCodec.decodeStopwatch(store.getString(KEY_STOPWATCH))

    fun saveStopwatch(state: StopwatchState) {
        store.putString(KEY_STOPWATCH, StateCodec.encodeStopwatch(state))
    }

    fun loadTimers(): List<CountdownTimer> =
        StateCodec.decodeTimers(store.getString(KEY_TIMERS))

    fun saveTimers(timers: List<CountdownTimer>) {
        store.putString(KEY_TIMERS, StateCodec.encodeTimers(timers))
    }

    fun loadAlarms(): List<Alarm> =
        StateCodec.decodeAlarms(store.getString(KEY_ALARMS))

    fun saveAlarms(alarms: List<Alarm>) {
        store.putString(KEY_ALARMS, StateCodec.encodeAlarms(alarms))
    }

    companion object {
        const val KEY_WORLD_ZONES = "world_zone_ids"
        const val KEY_STOPWATCH = "stopwatch_state"
        const val KEY_TIMERS = "countdown_timers"
        const val KEY_ALARMS = "alarms"

        val DEFAULT_WORLD_ZONE_IDS: List<String> = listOf(
            "America/New_York",
            "Europe/London",
            "Asia/Tokyo",
            "Australia/Sydney",
        )
    }
}
