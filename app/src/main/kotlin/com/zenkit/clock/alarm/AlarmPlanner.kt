package com.zenkit.clock.alarm

import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.Alarms
import com.zenkit.clock.domain.time.ClockSettings
import com.zenkit.clock.domain.time.HolidayCalendar
import java.time.ZoneId

/** Pure scheduling decision for one alarm at a given instant. */
data class AlarmSchedule(
    val triggerAtMillis: Long?,
    val upcomingAtMillis: Long?,
) {
    val hasTrigger: Boolean get() = triggerAtMillis != null
}

/**
 * Single source of truth for turning an [Alarm] into system alarms:
 * disabled alarms cancel both the ring and the upcoming reminder; enabled alarms ring at
 * [Alarms.nextTriggerMillis] and optionally remind [ClockSettings.UPCOMING_NOTIFY_LEAD_MILLIS] earlier.
 */
object AlarmPlanner {
    fun plan(
        alarm: Alarm,
        settings: ClockSettings,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        calendar: HolidayCalendar = HolidayCalendar.EMPTY,
    ): AlarmSchedule {
        if (!alarm.enabled) return AlarmSchedule(null, null)
        val next = Alarms.nextTriggerMillis(alarm, nowMillis, zoneId, calendar)
            ?: return AlarmSchedule(null, null)
        val upcoming = next - ClockSettings.UPCOMING_NOTIFY_LEAD_MILLIS
        return AlarmSchedule(
            triggerAtMillis = next,
            upcomingAtMillis = if (settings.upcomingNotifyEnabled && upcoming > nowMillis) upcoming else null,
        )
    }

    fun apply(
        scheduler: AlarmScheduler,
        alarm: Alarm,
        settings: ClockSettings,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        calendar: HolidayCalendar = HolidayCalendar.EMPTY,
    ) {
        val plan = plan(alarm, settings, nowMillis, zoneId, calendar)
        val trigger = plan.triggerAtMillis
        if (trigger == null) {
            scheduler.cancel(alarm)
            scheduler.cancelUpcoming(alarm)
            return
        }
        scheduler.schedule(alarm, trigger)
        val upcoming = plan.upcomingAtMillis
        if (upcoming != null) {
            scheduler.scheduleUpcoming(alarm, upcoming)
        } else {
            scheduler.cancelUpcoming(alarm)
        }
    }

    fun rescheduleAll(
        scheduler: AlarmScheduler,
        alarms: List<Alarm>,
        settings: ClockSettings,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        calendar: HolidayCalendar = HolidayCalendar.EMPTY,
    ) {
        alarms.forEach { apply(scheduler, it, settings, nowMillis, zoneId, calendar) }
    }
}
