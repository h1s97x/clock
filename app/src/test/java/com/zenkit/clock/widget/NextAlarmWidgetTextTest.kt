package com.zenkit.clock.widget

import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.ChinaHolidays
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NextAlarmWidgetTextTest {
    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    private fun millis(text: String): Long =
        LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `next alarm info exposes the label and countdown lines`() {
        val now = millis("2026-12-29T07:30:00")
        val alarms = listOf(
            Alarm(id = 1, hour = 7, minute = 0, enabled = false, label = "已关闭"),
            Alarm(id = 2, hour = 8, minute = 0, enabled = true, label = " 起床 "),
            Alarm(id = 3, hour = 9, minute = 0, enabled = true, label = "上班"),
        )
        val info = ClockWidgetText.nextAlarmInfo(alarms, now, zone, ChinaHolidays.builtin)
        assertEquals(millis("2026-12-29T08:00:00"), info?.triggerAtMillis)
        assertEquals("起床", info?.label)
        assertEquals("今天 · 起床", ClockWidgetText.alarmDayLine(info!!.triggerAtMillis, now, zone, info.label))
        assertEquals("今天", ClockWidgetText.alarmDayLine(info.triggerAtMillis, now, zone, " "))
        assertEquals("还有 30 分钟", ClockWidgetText.countdownLine(info.triggerAtMillis, now))
        assertEquals("暂无已开启的闹钟", ClockWidgetText.countdownLine(null, now))

        val later = millis("2026-12-29T09:30:00")
        val next = ClockWidgetText.nextAlarmInfo(alarms, later, zone, ChinaHolidays.builtin)
        assertEquals("明天 · 起床", ClockWidgetText.alarmDayLine(next!!.triggerAtMillis, later, zone, next.label))
        assertEquals("还有 22 小时 30 分钟", ClockWidgetText.countdownLine(next.triggerAtMillis, later))
        assertNull(ClockWidgetText.nextAlarmInfo(alarms.filter { !it.enabled }, now, zone, ChinaHolidays.builtin))
    }
}
