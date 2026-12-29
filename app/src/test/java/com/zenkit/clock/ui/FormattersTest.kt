package com.zenkit.clock.ui

import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals

class FormattersTest {
    @Test
    fun `utc offset label omits zero offset and keeps sign and minutes`() {
        assertEquals("UTC", utcOffsetLabel(ZoneOffset.UTC))
        assertEquals("UTC", utcOffsetLabel(ZoneOffset.ofHours(0)))
        assertEquals("UTC+08:00", utcOffsetLabel(ZoneOffset.ofHours(8)))
        assertEquals("UTC-05:00", utcOffsetLabel(ZoneOffset.ofHours(-5)))
        assertEquals("UTC+05:30", utcOffsetLabel(ZoneOffset.ofHoursMinutes(5, 30)))
        assertEquals("UTC-03:30", utcOffsetLabel(ZoneOffset.ofHoursMinutes(-3, -30)))
        assertEquals("UTC+14:00", utcOffsetLabel(ZoneOffset.ofHours(14)))
        assertEquals("UTC-12:00", utcOffsetLabel(ZoneOffset.ofHours(-12)))
    }

    @Test
    fun `zone offset label reads the current offset of a valid zone`() {
        assertEquals("UTC", zoneOffsetLabel("UTC"))
        assertEquals("UTC+08:00", zoneOffsetLabel("Asia/Shanghai"))
    }
}
