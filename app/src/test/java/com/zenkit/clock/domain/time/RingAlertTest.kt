package com.zenkit.clock.domain.time

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RingAlertTest {
    private val settings = ClockSettings(defaultRingtone = AlarmRingtone.BELL)

    @Test
    fun `default ringtone resolves to the settings default`() {
        val alarm = Alarm(id = 1, hour = 7, minute = 0, ringtone = AlarmRingtone.DEFAULT)
        assertEquals(AlarmRingtone.BELL, RingAlert.fromAlarm(alarm, settings).ringtone)
    }

    @Test
    fun `explicit ringtone is kept`() {
        val alarm = Alarm(id = 1, hour = 7, minute = 0, ringtone = AlarmRingtone.BREEZE)
        assertEquals(AlarmRingtone.BREEZE, RingAlert.fromAlarm(alarm, settings).ringtone)
    }

    @Test
    fun `snooze budget follows snooze settings`() {
        val enabled = Alarm(id = 1, hour = 7, minute = 0, snoozeEnabled = true, snoozeIntervalMinutes = 10, snoozeMaxCount = 2)
        val alert = RingAlert.fromAlarm(enabled, settings)
        assertEquals(2, alert.snoozeRemaining)
        assertEquals(10, alert.snoozeIntervalMinutes)
        assertTrue(alert.canSnooze())
        assertTrue(alert.afterSnooze().canSnooze())
        val last = alert.afterSnooze().afterSnooze()
        assertEquals(0, last.snoozeRemaining)
        assertFalse(last.canSnooze())
        assertEquals(0, last.afterSnooze().snoozeRemaining)

        val disabled = Alarm(id = 2, hour = 7, minute = 0, snoozeEnabled = false, snoozeMaxCount = 3)
        val disabledAlert = RingAlert.fromAlarm(disabled, settings)
        assertEquals(0, disabledAlert.snoozeRemaining)
        assertFalse(disabledAlert.canSnooze())
    }

    @Test
    fun `snooze trigger time uses the configured interval and clamps it`() {
        val base = RingAlert.fromAlarm(Alarm(id = 1, hour = 7, minute = 0, snoozeIntervalMinutes = 5), settings)
        assertEquals(1_000_000L + 5 * 60_000L, base.snoozeTriggerAtMillis(1_000_000L))
        assertEquals(1_000_000L + 60_000L, base.copy(snoozeIntervalMinutes = 0).snoozeTriggerAtMillis(1_000_000L))
        assertEquals(1_000_000L + 30 * 60_000L, base.copy(snoozeIntervalMinutes = 99).snoozeTriggerAtMillis(1_000_000L))
    }

    @Test
    fun `ring alert copies every field from the alarm`() {
        val alarm = Alarm(
            id = 9,
            hour = 6,
            minute = 15,
            label = "起床",
            ringtone = AlarmRingtone.MORNING,
            vibrate = VibrateMode.OFF,
            snoozeEnabled = true,
            snoozeIntervalMinutes = 15,
            snoozeMaxCount = 5,
        )
        val alert = RingAlert.fromAlarm(alarm, settings)
        assertEquals(9L, alert.alarmId)
        assertEquals(6, alert.hour)
        assertEquals(15, alert.minute)
        assertEquals("起床", alert.label)
        assertEquals(VibrateMode.OFF, alert.vibrate)
        assertEquals(AlarmRingtone.MORNING, alert.ringtone)
    }

    @Test
    fun `ring volume fades in linearly from fifteen percent`() {
        val eps = 1e-4f
        assertEquals(0.15f, RingVolume.at(0, fadeIn = true, target = 1f), eps)
        assertEquals(0.15f + 0.85f * 0.5f, RingVolume.at(15_000, fadeIn = true, target = 1f), eps)
        assertEquals(1f, RingVolume.at(30_000, fadeIn = true, target = 1f), eps)
        assertEquals(1f, RingVolume.at(90_000, fadeIn = true, target = 1f), eps)
        assertEquals(0.15f * 0.5f, RingVolume.at(0, fadeIn = true, target = 0.5f), eps)
        assertEquals(0.5f, RingVolume.at(30_000, fadeIn = true, target = 0.5f), eps)
    }

    @Test
    fun `ring volume without fade equals the clamped target`() {
        val eps = 1e-4f
        assertEquals(0.7f, RingVolume.at(0, fadeIn = false, target = 0.7f), eps)
        assertEquals(1f, RingVolume.at(0, fadeIn = false, target = 1.8f), eps)
        assertEquals(0f, RingVolume.at(0, fadeIn = false, target = -0.5f), eps)
        assertEquals(0.15f, RingVolume.at(-5_000, fadeIn = true, target = 1f), eps)
    }
}
