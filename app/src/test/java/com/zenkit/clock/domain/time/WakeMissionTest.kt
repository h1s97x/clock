package com.zenkit.clock.domain.time

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WakeMissionTest {
    @Test
    fun `none mission has no challenge and keys round trip`() {
        assertNull(WakeMission.generate(WakeMissionType.NONE))
        WakeMissionType.entries.forEach { type ->
            assertEquals(type, WakeMissionType.fromKey(type.key))
        }
        assertEquals(WakeMissionType.NONE, WakeMissionType.fromKey("unknown"))
        assertEquals(WakeMissionType.NONE, WakeMissionType.fromKey(null))
    }

    @Test
    fun `easy math stays within twenty and validates answers`() {
        val pattern = Regex("""(\d+) ([+-]) (\d+) = \?""")
        repeat(100) { seed ->
            val challenge = assertNotNull(WakeMission.generate(WakeMissionType.MATH_EASY, Random(seed)))
            val match = assertNotNull(pattern.matchEntire(challenge.prompt), "bad prompt ${challenge.prompt}")
            val a = match.groupValues[1].toInt()
            val op = match.groupValues[2]
            val b = match.groupValues[3].toInt()
            val expected = if (op == "+") a + b else a - b
            assertEquals(expected.toString(), challenge.answer)
            assertTrue(expected in 0..20)
            assertTrue(WakeMission.check(challenge, " ${challenge.answer} "))
            assertFalse(WakeMission.check(challenge, (expected + 1).toString()))
            assertFalse(WakeMission.check(challenge, "abc"))
            assertFalse(WakeMission.check(challenge, "   "))
        }
    }

    @Test
    fun `medium math uses single digit multiplication`() {
        val pattern = Regex("""(\d+) × (\d+) = \?""")
        repeat(100) { seed ->
            val challenge = assertNotNull(WakeMission.generate(WakeMissionType.MATH_MEDIUM, Random(seed)))
            val match = assertNotNull(pattern.matchEntire(challenge.prompt))
            val a = match.groupValues[1].toInt()
            val b = match.groupValues[2].toInt()
            assertTrue(a in 2..9 && b in 2..9)
            assertEquals(a * b, challenge.answer.toInt())
            assertTrue(WakeMission.check(challenge, challenge.answer))
            assertFalse(WakeMission.check(challenge, (a * b + 1).toString()))
        }
    }

    @Test
    fun `hard math combines addition and multiplication`() {
        val pattern = Regex("""\((\d+) \+ (\d+)\) × (\d+) = \?""")
        repeat(100) { seed ->
            val challenge = assertNotNull(WakeMission.generate(WakeMissionType.MATH_HARD, Random(seed)))
            val match = assertNotNull(pattern.matchEntire(challenge.prompt))
            val a = match.groupValues[1].toInt()
            val b = match.groupValues[2].toInt()
            val c = match.groupValues[3].toInt()
            assertTrue(a in 2..9 && b in 2..9 && c in 2..9)
            assertEquals((a + b) * c, challenge.answer.toInt())
            assertTrue(WakeMission.check(challenge, challenge.answer))
            assertFalse(WakeMission.check(challenge, ""))
        }
    }

    @Test
    fun `typing mission requires the exact phrase`() {
        val challenge = assertNotNull(WakeMission.generate(WakeMissionType.TYPING, Random(7)))
        assertEquals(WakeMissionType.TYPING, challenge.type)
        assertEquals(challenge.prompt, challenge.answer)
        assertTrue(challenge.prompt.isNotBlank())
        assertTrue(WakeMission.check(challenge, "  ${challenge.answer}  "))
        assertFalse(WakeMission.check(challenge, challenge.answer + "!"))
        assertFalse(WakeMission.check(challenge, ""))
    }

    @Test
    fun `memory mission hides a six digit sequence and accepts the digits with or without spaces`() {
        repeat(50) { seed ->
            val challenge = assertNotNull(WakeMission.generate(WakeMissionType.MEMORY, Random(seed)))
            assertEquals(WakeMissionType.MEMORY, challenge.type)
            assertEquals(WakeMission.MEMORY_DIGIT_COUNT, challenge.answer.length)
            assertTrue(challenge.answer.all { it.isDigit() })
            assertEquals(challenge.answer.toCharArray().joinToString(" "), challenge.prompt)
            assertTrue(WakeMission.check(challenge, challenge.answer))
            assertTrue(WakeMission.check(challenge, " ${challenge.prompt} "))
            val wrong = (challenge.answer.toInt() + 1).toString().padStart(WakeMission.MEMORY_DIGIT_COUNT, '0')
            if (wrong != challenge.answer) assertFalse(WakeMission.check(challenge, wrong))
            assertFalse(WakeMission.check(challenge, ""))
            assertFalse(WakeMission.check(challenge, challenge.answer.dropLast(1)))
        }
    }

    @Test
    fun `ring alert carries the alarm wake mission`() {
        val alarm = Alarm(
            id = 9,
            hour = 7,
            minute = 0,
            snoozeEnabled = true,
            snoozeMaxCount = 2,
            wakeMission = WakeMissionType.MATH_MEDIUM,
        )
        val alert = RingAlert.fromAlarm(alarm, ClockSettings())
        assertEquals(WakeMissionType.MATH_MEDIUM, alert.wakeMission)
        assertEquals(WakeMissionType.NONE, RingAlert.fromAlarm(alarm.copy(wakeMission = WakeMissionType.NONE), ClockSettings()).wakeMission)
        assertEquals(WakeMissionType.NONE, RingAlert(alarmId = 1, hour = 7, minute = 0, label = "", ringtone = AlarmRingtone.MORNING, vibrate = VibrateMode.DEFAULT, snoozeEnabled = false, snoozeIntervalMinutes = 5, snoozeRemaining = 0).wakeMission)
    }
}
