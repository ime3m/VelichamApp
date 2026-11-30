package com.example.domain.hijri

import com.example.ui.HijriDateSummary
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoField
import java.time.temporal.ChronoUnit
import java.util.Locale

data class HijriEvent(
    val title: String,
    val subtitle: String,
    val hijriMonth: Int,
    val hijriDay: Int,
    val isMajor: Boolean = false
)

data class HijriDayCell(
    val hijriDay: Int,
    val hijriMonth: Int,
    val hijriYear: Int,
    val gregorianDate: LocalDate,
    val isToday: Boolean,
    val events: List<HijriEvent>
) {
    val hasEvents: Boolean get() = events.isNotEmpty()
    val hasMajorEvent: Boolean get() = events.any { it.isMajor }
}

data class HijriMonthGrid(
    val hijriYear: Int,
    val hijriMonth: Int,
    val monthName: String,
    val arabicMonthName: String,
    val leadingEmptyCells: Int,
    val days: List<HijriDayCell>,
    val gregorianSpanLabel: String,
    val eventsInMonth: List<Pair<HijriDayCell, HijriEvent>>
)

data class UpcomingHijriEvent(
    val event: HijriEvent,
    val hijriYear: Int,
    val gregorianDate: LocalDate,
    val daysUntil: Long
)

object HijriCalendarEngine {

    val MONTHS_ENGLISH = listOf(
        "Muharram",
        "Safar",
        "Rabi' al-Awwal",
        "Rabi' al-Thani",
        "Jumada al-Ula",
        "Jumada al-Akhirah",
        "Rajab",
        "Sha'ban",
        "Ramadan",
        "Shawwal",
        "Dhu al-Qi'dah",
        "Dhu al-Hijjah"
    )

    val MONTHS_ARABIC = listOf(
        "مُحَرَّم",
        "صَفَر",
        "رَبِيع الأَوَّل",
        "رَبِيع الثَّانِي",
        "جُمَادَى الأُولَى",
        "جُمَادَى الآخِرَة",
        "رَجَب",
        "شَعْبَان",
        "رَمَضَان",
        "شَوَّال",
        "ذُو القَعْدَة",
        "ذُو الحِجَّة"
    )

    fun englishMonthName(monthNumber: Int): String =
        MONTHS_ENGLISH.getOrElse(monthNumber - 1) { "Month $monthNumber" }

    fun arabicMonthName(monthNumber: Int): String =
        MONTHS_ARABIC.getOrElse(monthNumber - 1) { "" }

    fun clampOffset(offsetDays: Int): Int = offsetDays.coerceIn(-2, 2)

    fun computeAdjustedHijriDate(
        gregorianDate: LocalDate,
        offsetDays: Int = 0
    ): HijriDateSummary {
        val safeOffset = clampOffset(offsetDays)
        val hijrah = HijrahDate.from(gregorianDate.plusDays(safeOffset.toLong()))
        val day = hijrah.get(ChronoField.DAY_OF_MONTH)
        val month = hijrah.get(ChronoField.MONTH_OF_YEAR)
        val year = hijrah.get(ChronoField.YEAR)
        return HijriDateSummary(
            day = day,
            monthNumber = month,
            monthName = englishMonthName(month),
            arabicMonthName = arabicMonthName(month),
            year = year
        )
    }

    /**
     * Converts a Hijri date back to its corresponding local Gregorian date under the active [offsetDays].
     * Guaranteed inverse of [computeAdjustedHijriDate]:
     * computeAdjustedHijriDate(resolveGregorianDate(y, m, d, o), o) == (y, m, d).
     */
    fun resolveGregorianDate(
        hijriYear: Int,
        hijriMonth: Int,
        hijriDay: Int,
        offsetDays: Int = 0
    ): LocalDate {
        val safeOffset = clampOffset(offsetDays)
        val hijrah = HijrahDate.of(hijriYear, hijriMonth, hijriDay)
        return LocalDate.from(hijrah).minusDays(safeOffset.toLong())
    }

    fun stepHijriMonth(
        hijriYear: Int,
        hijriMonth: Int,
        deltaMonths: Int
    ): Pair<Int, Int> {
        val zeroBased = hijriYear * 12 + (hijriMonth - 1) + deltaMonths
        val nextYear = Math.floorDiv(zeroBased, 12)
        val nextMonth = Math.floorMod(zeroBased, 12) + 1
        return nextYear to nextMonth
    }

    fun buildMonthGrid(
        hijriYear: Int,
        hijriMonth: Int,
        localToday: LocalDate,
        offsetDays: Int = 0
    ): HijriMonthGrid {
        val safeOffset = clampOffset(offsetDays)
        val firstOfMonth = HijrahDate.of(hijriYear, hijriMonth, 1)
        val monthLength = firstOfMonth.lengthOfMonth()
        val firstGregorian = resolveGregorianDate(hijriYear, hijriMonth, 1, safeOffset)

        // Sunday = 0, Monday = 1, ..., Saturday = 6
        val leadingEmptyCells = firstGregorian.dayOfWeek.value % 7

        val days = (1..monthLength).map { day ->
            val greg = resolveGregorianDate(hijriYear, hijriMonth, day, safeOffset)
            HijriDayCell(
                hijriDay = day,
                hijriMonth = hijriMonth,
                hijriYear = hijriYear,
                gregorianDate = greg,
                isToday = greg == localToday,
                events = eventsForHijriDate(hijriMonth, day)
            )
        }

        val lastGregorian = days.last().gregorianDate
        val gregorianSpanLabel = formatGregorianSpan(firstGregorian, lastGregorian)
        val eventsInMonth = days.flatMap { cell ->
            cell.events.map { event -> cell to event }
        }

        return HijriMonthGrid(
            hijriYear = hijriYear,
            hijriMonth = hijriMonth,
            monthName = englishMonthName(hijriMonth),
            arabicMonthName = arabicMonthName(hijriMonth),
            leadingEmptyCells = leadingEmptyCells,
            days = days,
            gregorianSpanLabel = gregorianSpanLabel,
            eventsInMonth = eventsInMonth
        )
    }

    fun eventsForHijriDate(hijriMonth: Int, hijriDay: Int): List<HijriEvent> {
        val specific = FIXED_ISLAMIC_EVENTS.filter {
            it.hijriMonth == hijriMonth && it.hijriDay == hijriDay
        }
        val extra = buildList {
            if (hijriDay == 1 && hijriMonth !in setOf(1, 9, 10)) {
                add(
                    HijriEvent(
                        title = "1st of ${englishMonthName(hijriMonth)}",
                        subtitle = "Beginning of the Hijri lunar month",
                        hijriMonth = hijriMonth,
                        hijriDay = 1,
                        isMajor = false
                    )
                )
            }
            if (hijriDay in 13..15 && hijriMonth != 12) {
                add(
                    HijriEvent(
                        title = "Ayyam al-Bid (White Days)",
                        subtitle = "Recommended Sunnah fasting on the 13th–15th of the lunar month",
                        hijriMonth = hijriMonth,
                        hijriDay = hijriDay,
                        isMajor = false
                    )
                )
            }
            if (hijriMonth == 12 && hijriDay in 1..8) {
                add(
                    HijriEvent(
                        title = "First Ten Days of Dhu al-Hijjah",
                        subtitle = "Sacred days of remembrance, charity, and devotion",
                        hijriMonth = 12,
                        hijriDay = hijriDay,
                        isMajor = false
                    )
                )
            }
        }
        return specific + extra
    }

    fun upcomingMajorEvents(
        fromGregorianDate: LocalDate,
        offsetDays: Int = 0,
        limit: Int = 8
    ): List<UpcomingHijriEvent> {
        val currentHijri = computeAdjustedHijriDate(fromGregorianDate, offsetDays)
        val yearsToInspect = listOf(currentHijri.year, currentHijri.year + 1)
        val results = mutableListOf<UpcomingHijriEvent>()

        for (year in yearsToInspect) {
            for (event in FIXED_ISLAMIC_EVENTS.filter { it.isMajor }) {
                val monthLength = runCatching {
                    HijrahDate.of(year, event.hijriMonth, 1).lengthOfMonth()
                }.getOrDefault(30)
                if (event.hijriDay <= monthLength) {
                    val gregDate = resolveGregorianDate(
                        hijriYear = year,
                        hijriMonth = event.hijriMonth,
                        hijriDay = event.hijriDay,
                        offsetDays = offsetDays
                    )
                    val daysUntil = ChronoUnit.DAYS.between(fromGregorianDate, gregDate)
                    if (daysUntil >= 0) {
                        results.add(
                            UpcomingHijriEvent(
                                event = event,
                                hijriYear = year,
                                gregorianDate = gregDate,
                                daysUntil = daysUntil
                            )
                        )
                    }
                }
            }
        }

        return results.sortedBy { it.daysUntil }.take(limit)
    }

    private fun formatGregorianSpan(start: LocalDate, end: LocalDate): String {
        val monthFormatter = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)
        val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
        return when {
            start.year == end.year && start.month == end.month -> {
                start.format(monthYearFormatter)
            }
            start.year == end.year -> {
                "${start.format(monthFormatter)} – ${end.format(monthFormatter)} ${end.year}"
            }
            else -> {
                "${start.format(monthFormatter)} ${start.year} – ${end.format(monthFormatter)} ${end.year}"
            }
        }
    }

    private val FIXED_ISLAMIC_EVENTS = listOf(
        HijriEvent(
            title = "Islamic New Year (1 Muharram)",
            subtitle = "First day of the Hijri calendar marking the Hijrah to Madinah",
            hijriMonth = 1,
            hijriDay = 1,
            isMajor = true
        ),
        HijriEvent(
            title = "Tasu'a",
            subtitle = "9th of Muharram — recommended fasting day preceding Ashura",
            hijriMonth = 1,
            hijriDay = 9,
            isMajor = false
        ),
        HijriEvent(
            title = "Day of Ashura",
            subtitle = "10th of Muharram — day of gratitude and recommended fasting",
            hijriMonth = 1,
            hijriDay = 10,
            isMajor = true
        ),
        HijriEvent(
            title = "12th Rabi' al-Awwal",
            subtitle = "Historical commemoration of the birth of Prophet Muhammad (peace be upon him)",
            hijriMonth = 3,
            hijriDay = 12,
            isMajor = true
        ),
        HijriEvent(
            title = "27th Rajab (Isra' & Mi'raj)",
            subtitle = "Commemoration of the Night Journey and Ascension",
            hijriMonth = 7,
            hijriDay = 27,
            isMajor = true
        ),
        HijriEvent(
            title = "15th Sha'ban (Mid-Sha'ban)",
            subtitle = "Night of mid-Sha'ban in the sacred lunar calendar",
            hijriMonth = 8,
            hijriDay = 15,
            isMajor = false
        ),
        HijriEvent(
            title = "Start of Ramadan",
            subtitle = "1st of Ramadan — beginning of the blessed month of fasting",
            hijriMonth = 9,
            hijriDay = 1,
            isMajor = true
        ),
        HijriEvent(
            title = "Last 10 Nights Begin",
            subtitle = "21st of Ramadan — seeking Laylat al-Qadr in the odd nights",
            hijriMonth = 9,
            hijriDay = 21,
            isMajor = false
        ),
        HijriEvent(
            title = "27th Night of Ramadan",
            subtitle = "27th of Ramadan — widely observed odd night in search of Laylat al-Qadr",
            hijriMonth = 9,
            hijriDay = 27,
            isMajor = true
        ),
        HijriEvent(
            title = "Eid al-Fitr",
            subtitle = "1st of Shawwal — Festival of Breaking the Fast",
            hijriMonth = 10,
            hijriDay = 1,
            isMajor = true
        ),
        HijriEvent(
            title = "Day of Arafah",
            subtitle = "9th of Dhu al-Hijjah — pinnacle day of Hajj and recommended fast for non-pilgrims",
            hijriMonth = 12,
            hijriDay = 9,
            isMajor = true
        ),
        HijriEvent(
            title = "Eid al-Adha",
            subtitle = "10th of Dhu al-Hijjah — Festival of Sacrifice",
            hijriMonth = 12,
            hijriDay = 10,
            isMajor = true
        ),
        HijriEvent(
            title = "Days of Tashreeq",
            subtitle = "11th–13th of Dhu al-Hijjah — days of remembrance and gratitude following Eid al-Adha",
            hijriMonth = 12,
            hijriDay = 11,
            isMajor = false
        ),
        HijriEvent(
            title = "Days of Tashreeq",
            subtitle = "11th–13th of Dhu al-Hijjah — days of remembrance and gratitude following Eid al-Adha",
            hijriMonth = 12,
            hijriDay = 12,
            isMajor = false
        ),
        HijriEvent(
            title = "Days of Tashreeq",
            subtitle = "11th–13th of Dhu al-Hijjah — days of remembrance and gratitude following Eid al-Adha",
            hijriMonth = 12,
            hijriDay = 13,
            isMajor = false
        )
    )
}
