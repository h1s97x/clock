package com.zenkit.clock.domain.time

import kotlin.random.Random

/** Per-alarm wake-up mission that must be solved before an alarm can be dismissed. */
enum class WakeMissionType(val key: String) {
    NONE("none"),
    MATH_EASY("math_easy"),
    MATH_MEDIUM("math_medium"),
    MATH_HARD("math_hard"),
    TYPING("typing"),

    /** Digits shown briefly, then hidden; the user must type them from memory. */
    MEMORY("memory"),
    ;

    companion object {
        fun fromKey(key: String?): WakeMissionType =
            entries.firstOrNull { it.key == key } ?: NONE
    }
}

/** A generated offline challenge. [answer] is the canonical answer used by [WakeMission.check]. */
data class MissionChallenge(
    val type: WakeMissionType,
    val prompt: String,
    val answer: String,
)

/** Pure local generator/validator for anti-snooze missions; no network or system dependencies. */
object WakeMission {
    private val TYPING_PHRASES = listOf(
        "早安",
        "我起床了",
        "新的一天",
        "马上起床",
        "今天也要加油",
    )

    fun generate(type: WakeMissionType, random: Random = Random.Default): MissionChallenge? = when (type) {
        WakeMissionType.NONE -> null
        WakeMissionType.MATH_EASY -> easyMath(random)
        WakeMissionType.MATH_MEDIUM -> mediumMath(random)
        WakeMissionType.MATH_HARD -> hardMath(random)
        WakeMissionType.TYPING -> typing(random)
        WakeMissionType.MEMORY -> memory(random)
    }

    /** Number of digits in a memory challenge. */
    const val MEMORY_DIGIT_COUNT = 6

    fun check(challenge: MissionChallenge, input: String): Boolean {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return false
        return when (challenge.type) {
            WakeMissionType.TYPING -> trimmed == challenge.answer
            WakeMissionType.MEMORY -> trimmed.filterNot { it.isWhitespace() } == challenge.answer
            WakeMissionType.NONE -> true
            else -> trimmed.toIntOrNull() == challenge.answer.toIntOrNull()
        }
    }

    /** Addition/subtraction with results within 0..20. */
    private fun easyMath(random: Random): MissionChallenge =
        if (random.nextBoolean()) {
            val a = random.nextInt(2, 18)
            val b = random.nextInt(1, 21 - a)
            MissionChallenge(WakeMissionType.MATH_EASY, "$a + $b = ?", (a + b).toString())
        } else {
            val a = random.nextInt(5, 21)
            val b = random.nextInt(1, a)
            MissionChallenge(WakeMissionType.MATH_EASY, "$a - $b = ?", (a - b).toString())
        }

    /** Single-digit multiplication table. */
    private fun mediumMath(random: Random): MissionChallenge {
        val a = random.nextInt(2, 10)
        val b = random.nextInt(2, 10)
        return MissionChallenge(WakeMissionType.MATH_MEDIUM, "$a × $b = ?", (a * b).toString())
    }

    /** Two-step arithmetic: (a + b) × c. */
    private fun hardMath(random: Random): MissionChallenge {
        val a = random.nextInt(2, 10)
        val b = random.nextInt(2, 10)
        val c = random.nextInt(2, 10)
        return MissionChallenge(WakeMissionType.MATH_HARD, "($a + $b) × $c = ?", ((a + b) * c).toString())
    }

    private fun typing(random: Random): MissionChallenge {
        val phrase = TYPING_PHRASES[random.nextInt(TYPING_PHRASES.size)]
        return MissionChallenge(WakeMissionType.TYPING, phrase, phrase)
    }

    /** Six random digits displayed spaced out for a few seconds; the raw digits are the answer. */
    private fun memory(random: Random): MissionChallenge {
        val digits = buildString(MEMORY_DIGIT_COUNT) {
            repeat(MEMORY_DIGIT_COUNT) { append(random.nextInt(10)) }
        }
        return MissionChallenge(WakeMissionType.MEMORY, digits.toCharArray().joinToString(" "), digits)
    }
}
