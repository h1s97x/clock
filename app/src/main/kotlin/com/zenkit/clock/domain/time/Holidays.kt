package com.zenkit.clock.domain.time

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Statutory holiday calendar for mainland China.
 * [offDays] are statutory rest days (法定放假日 / 周末连休),
 * [makeupWorkdays] are adjusted working weekends (调休补班日).
 */
class HolidayCalendar(
    offDays: Set<LocalDate>,
    makeupWorkdays: Set<LocalDate>,
) {
    private val offDays: Set<LocalDate> = offDays
    private val makeupWorkdays: Set<LocalDate> = makeupWorkdays

    val offDayCount: Int = offDays.size
    val makeupWorkdayCount: Int = makeupWorkdays.size
    val yearRange: IntRange? = (offDays + makeupWorkdays).takeIf { it.isNotEmpty() }?.let { dates ->
        dates.minOf { it.year }..dates.maxOf { it.year }
    }

    fun isHoliday(date: LocalDate): Boolean = date in offDays

    fun isMakeupWorkday(date: LocalDate): Boolean = date in makeupWorkdays

    /** Official working day: adjusted weekend workdays count, statutory holidays and weekends do not. */
    fun isOfficialWorkday(date: LocalDate): Boolean = when {
        date in makeupWorkdays -> true
        date in offDays -> false
        else -> date.dayOfWeek != DayOfWeek.SATURDAY && date.dayOfWeek != DayOfWeek.SUNDAY
    }

    companion object {
        /** No holiday data: every weekday is a workday and nothing is skipped. */
        val EMPTY = HolidayCalendar(emptySet(), emptySet())
    }
}

/**
 * Offline China statutory holiday data for 2024–2027.
 * Sources: State Council annual holiday arrangement notices (via holiday-cn data set).
 */
object ChinaHolidays {
    val years: IntRange = 2024..2027

    private val builtinCalendar: HolidayCalendar by lazy {
        HolidayCalendar(parseDates(OFF_DAYS_2024_2027), parseDates(MAKEUP_WORKDAYS_2024_2027))
    }

    @Volatile
    private var customCalendar: HolidayCalendar? = null

    /** Bundled 2024–2027 data, ignoring any imported override. */
    val builtin: HolidayCalendar get() = builtinCalendar

    /** Active calendar: imported custom holiday data when present, otherwise the bundled 2024–2027 data. */
    val calendar: HolidayCalendar get() = customCalendar ?: builtinCalendar

    /** Replaces the active calendar; pass null to fall back to the bundled data. */
    fun setCustomCalendar(calendar: HolidayCalendar?) {
        customCalendar = calendar
    }

    /**
     * Whether a date is a statutory holiday, makeup workday, or regular weekday/weekend day.
     * Dates outside the active data fall back to plain weekday rules.
     */
    fun isHoliday(date: LocalDate): Boolean = calendar.isHoliday(date)

    private fun parseDates(raw: String): Set<LocalDate> =
        raw.trim().split(Regex("\\s+")).mapNotNull { token ->
            if (token.isEmpty()) null else runCatching { LocalDate.parse(token) }.getOrNull()
        }.toSet()

    // 2024: 元旦 1/1；春节 2/10-2/17（2/4、2/18 上班）；清明 4/4-4/6（4/7 上班）；
    // 劳动节 5/1-5/5（4/28、5/11 上班）；端午 6/8-6/10；中秋 9/15-9/17（9/14 上班）；
    // 国庆 10/1-10/7（9/29、10/12 上班）
    private val OFF_DAYS_2024 = """
        2024-01-01
        2024-02-10 2024-02-11 2024-02-12 2024-02-13 2024-02-14 2024-02-15 2024-02-16 2024-02-17
        2024-04-04 2024-04-05 2024-04-06
        2024-05-01 2024-05-02 2024-05-03 2024-05-04 2024-05-05
        2024-06-08 2024-06-09 2024-06-10
        2024-09-15 2024-09-16 2024-09-17
        2024-10-01 2024-10-02 2024-10-03 2024-10-04 2024-10-05 2024-10-06 2024-10-07
    """

    private val MAKEUP_WORKDAYS_2024 = """
        2024-02-04 2024-02-18 2024-04-07 2024-04-28 2024-05-11 2024-09-14 2024-09-29 2024-10-12
    """

    // 2025: 元旦 1/1；春节 1/28-2/4（1/26、2/8 上班）；清明 4/4-4/6；
    // 劳动节 5/1-5/5（4/27 上班）；端午 5/31-6/2；国庆中秋 10/1-10/8（9/28、10/11 上班）
    private val OFF_DAYS_2025 = """
        2025-01-01
        2025-01-28 2025-01-29 2025-01-30 2025-01-31 2025-02-01 2025-02-02 2025-02-03 2025-02-04
        2025-04-04 2025-04-05 2025-04-06
        2025-05-01 2025-05-02 2025-05-03 2025-05-04 2025-05-05
        2025-05-31 2025-06-01 2025-06-02
        2025-10-01 2025-10-02 2025-10-03 2025-10-04 2025-10-05 2025-10-06 2025-10-07 2025-10-08
    """

    private val MAKEUP_WORKDAYS_2025 = """
        2025-01-26 2025-02-08 2025-04-27 2025-09-28 2025-10-11
    """

    // 2026: 元旦 1/1-1/3（1/4 上班）；春节 2/15-2/23（2/14、2/28 上班）；清明 4/4-4/6；
    // 劳动节 5/1-5/5（5/9 上班）；端午 6/19-6/21；中秋 9/25-9/27（9/20 上班）；
    // 国庆 10/1-10/7（10/10 上班）
    private val OFF_DAYS_2026 = """
        2026-01-01 2026-01-02 2026-01-03
        2026-02-15 2026-02-16 2026-02-17 2026-02-18 2026-02-19 2026-02-20 2026-02-21 2026-02-22 2026-02-23
        2026-04-04 2026-04-05 2026-04-06
        2026-05-01 2026-05-02 2026-05-03 2026-05-04 2026-05-05
        2026-06-19 2026-06-20 2026-06-21
        2026-09-25 2026-09-26 2026-09-27
        2026-10-01 2026-10-02 2026-10-03 2026-10-04 2026-10-05 2026-10-06 2026-10-07
    """

    private val MAKEUP_WORKDAYS_2026 = """
        2026-01-04 2026-02-14 2026-02-28 2026-05-09 2026-09-20 2026-10-10
    """

    // 2027: 元旦 1/1-1/3（1/31 上班）；春节 2/5-2/13（2/14 上班）；清明 4/3-4/5；
    // 劳动节 5/1-5/5（5/8 上班）；端午 6/9；中秋 9/15（9/26 上班）；国庆 10/1-10/7（10/9 上班）
    private val OFF_DAYS_2027 = """
        2027-01-01 2027-01-02 2027-01-03
        2027-02-05 2027-02-06 2027-02-07 2027-02-08 2027-02-09 2027-02-10 2027-02-11 2027-02-12 2027-02-13
        2027-04-03 2027-04-04 2027-04-05
        2027-05-01 2027-05-02 2027-05-03 2027-05-04 2027-05-05
        2027-06-09
        2027-09-15
        2027-10-01 2027-10-02 2027-10-03 2027-10-04 2027-10-05 2027-10-06 2027-10-07
    """

    private val MAKEUP_WORKDAYS_2027 = """
        2027-01-31 2027-02-14 2027-05-08 2027-09-26 2027-10-09
    """

    private val OFF_DAYS_2024_2027 = listOf(
        OFF_DAYS_2024, OFF_DAYS_2025, OFF_DAYS_2026, OFF_DAYS_2027,
    ).joinToString(" ")

    private val MAKEUP_WORKDAYS_2024_2027 = listOf(
        MAKEUP_WORKDAYS_2024, MAKEUP_WORKDAYS_2025, MAKEUP_WORKDAYS_2026, MAKEUP_WORKDAYS_2027,
    ).joinToString(" ")
}

/** Summary of the active holiday data shown on the alarm settings page. */
data class HolidayDataInfo(
    val customName: String?,
    val offDayCount: Int,
    val makeupWorkdayCount: Int,
    val startYear: Int,
    val endYear: Int,
) {
    val isCustom: Boolean get() = customName != null

    companion object {
        fun from(calendar: HolidayCalendar, customName: String?): HolidayDataInfo {
            val range = calendar.yearRange
            return HolidayDataInfo(
                customName = customName,
                offDayCount = calendar.offDayCount,
                makeupWorkdayCount = calendar.makeupWorkdayCount,
                startYear = range?.first ?: ChinaHolidays.years.first,
                endYear = range?.last ?: ChinaHolidays.years.last,
            )
        }
    }
}

/**
 * Offline plain-text format for updating statutory holiday data without a new app release.
 * One entry per line: `YYYY-MM-DD 休` for a statutory day off, `YYYY-MM-DD 班` for an adjusted makeup workday.
 * Blank lines and lines starting with `#` are ignored; `off` / `work` are accepted as aliases.
 */
object HolidayDataFormat {
    const val MAX_CHARS = 64_000
    const val MAX_ENTRIES = 2_000
    const val DEFAULT_DISPLAY_NAME = "自定义节假日"
    private const val MAX_DISPLAY_NAME_LENGTH = 40
    private const val MIN_YEAR = 2000
    private const val MAX_YEAR = 2100

    /** Parses [raw] into a [HolidayCalendar], or returns null when the text is empty or has any invalid line. */
    fun parse(raw: String): HolidayCalendar? {
        if (raw.length > MAX_CHARS) return null
        val offDays = mutableSetOf<LocalDate>()
        val makeupWorkdays = mutableSetOf<LocalDate>()
        var entries = 0
        raw.removePrefix("\uFEFF").lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEach
            val parts = line.split(Regex("\\s+"))
            // Exactly two columns: a trailing token (e.g. "2028-01-01 休 班") must not be silently dropped.
            if (parts.size != 2) return null
            val date = runCatching { LocalDate.parse(parts[0]) }.getOrNull() ?: return null
            if (date.year !in MIN_YEAR..MAX_YEAR) return null
            entries++
            if (entries > MAX_ENTRIES) return null
            when (parts[1].lowercase()) {
                "休", "off", "holiday" -> offDays += date
                "班", "work", "makeup" -> makeupWorkdays += date
                else -> return null
            }
        }
        if (entries == 0) return null
        if (offDays.any { it in makeupWorkdays }) return null
        return HolidayCalendar(offDays, makeupWorkdays)
    }

    /** Display name derived from a picked file name, e.g. `2028年节假日.txt` -> `2028年节假日`. */
    fun displayNameFrom(fileName: String?): String {
        val base = fileName
            ?.substringAfterLast('/')?.substringAfterLast('\\')?.trim()
            ?.let { name -> if (name.contains('.')) name.substringBeforeLast('.') else name }
            ?.trim()
            .orEmpty()
        return base.take(MAX_DISPLAY_NAME_LENGTH).ifEmpty { DEFAULT_DISPLAY_NAME }
    }
}
