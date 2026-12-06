package com.example.domain.ramadan

import com.example.domain.hijri.HijriCalendarEngine
import com.example.domain.model.AsrSchool
import com.example.domain.model.CalculationMethod
import com.example.domain.model.PrayerTimeTarget
import com.example.domain.model.UserLocation
import com.example.domain.prayer.PrayerTimeCalculator
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoUnit

data class RamadanDaySchedule(
    val ramadanDay: Int,
    val hijriYear: Int,
    val gregorianDate: LocalDate,
    val suhoorEndsAt: ZonedDateTime?,
    val iftarAt: ZonedDateTime?,
    val isToday: Boolean,
    val isLastTenNights: Boolean,
    val isOddLastTenNight: Boolean
)

data class RamadanDashboardSummary(
    val activeHijriYear: Int,
    val isCurrentlyRamadan: Boolean,
    val currentRamadanDay: Int?,
    val totalDaysInRamadan: Int,
    val daysUntilRamadanStart: Long,
    val daysUntilEidAlFitr: Long,
    val ramadanStartGregorian: LocalDate,
    val eidAlFitrGregorian: LocalDate,
    val todaySuhoorEnds: ZonedDateTime?,
    val todayIftar: ZonedDateTime?,
    val nextMilestoneLabel: String,
    val nextMilestoneTime: ZonedDateTime?,
    val nextMilestoneRemaining: Duration?,
    val scheduleDays: List<RamadanDaySchedule>,
    val moonSightingDisclaimer: String
)

/**
 * Computes Ramadan Suhoor (Fajr), Iftar (Maghrib), full 29/30-day calendar,
 * Last 10 Nights markers, and Eid al-Fitr countdown anchored to the user's
 * location, calculation settings, and manual Hijri moon-sighting offset.
 */
object RamadanEngine {

    const val MOON_SIGHTING_DISCLAIMER =
        "Calculated using the Umm al-Qura tabular lunar calendar with your manual Hijri adjustment. Actual Ramadan, Laylat al-Qadr, and Eid al-Fitr dates depend on local moon sighting and may vary by ±1–2 days."

    fun buildDashboard(
        now: Instant,
        location: UserLocation?,
        method: CalculationMethod,
        asrSchool: AsrSchool,
        minuteAdjustments: Map<PrayerTimeTarget, Int>,
        hijriOffsetDays: Int
    ): RamadanDashboardSummary {
        val zone = location?.zoneId ?: java.time.ZoneId.systemDefault()
        val localNow = now.atZone(zone)
        val today = localNow.toLocalDate()
        val currentHijri = HijriCalendarEngine.computeAdjustedHijriDate(today, hijriOffsetDays)

        val isCurrentlyRamadan = currentHijri.monthNumber == 9
        val targetHijriYear = when {
            currentHijri.monthNumber <= 9 -> currentHijri.year
            else -> currentHijri.year + 1
        }

        val ramadanLength = runCatching {
            HijrahDate.of(targetHijriYear, 9, 1).lengthOfMonth()
        }.getOrDefault(30)

        val ramadanStartGreg = HijriCalendarEngine.resolveGregorianDate(
            hijriYear = targetHijriYear,
            hijriMonth = 9,
            hijriDay = 1,
            offsetDays = hijriOffsetDays
        )
        val eidAlFitrGreg = HijriCalendarEngine.resolveGregorianDate(
            hijriYear = targetHijriYear,
            hijriMonth = 10,
            hijriDay = 1,
            offsetDays = hijriOffsetDays
        )

        val daysUntilRamadan = ChronoUnit.DAYS.between(today, ramadanStartGreg).coerceAtLeast(0L)
        val daysUntilEid = ChronoUnit.DAYS.between(today, eidAlFitrGreg).coerceAtLeast(0L)

        val todayTimes = location?.let { loc ->
            PrayerTimeCalculator.calculateDailyTimes(today, loc, method, asrSchool, minuteAdjustments)
        }
        val tomorrowTimes = location?.let { loc ->
            PrayerTimeCalculator.calculateDailyTimes(today.plusDays(1), loc, method, asrSchool, minuteAdjustments)
        }

        val (milestoneLabel, milestoneTime) = when {
            todayTimes == null -> "Set Location" to null
            now.isBefore(todayTimes.fajr.toInstant()) -> "Suhoor Ends (Fajr)" to todayTimes.fajr
            now.isBefore(todayTimes.maghrib.toInstant()) -> "Iftar (Maghrib)" to todayTimes.maghrib
            tomorrowTimes != null -> "Tomorrow's Suhoor (Fajr)" to tomorrowTimes.fajr
            else -> "Iftar (Maghrib)" to todayTimes.maghrib
        }
        val milestoneRemaining = milestoneTime?.let {
            Duration.between(now, it.toInstant()).coerceAtLeast(Duration.ZERO)
        }

        val scheduleDays = (1..ramadanLength).map { dayNum ->
            val greg = HijriCalendarEngine.resolveGregorianDate(
                hijriYear = targetHijriYear,
                hijriMonth = 9,
                hijriDay = dayNum,
                offsetDays = hijriOffsetDays
            )
            val times = location?.let { loc ->
                PrayerTimeCalculator.calculateDailyTimes(greg, loc, method, asrSchool, minuteAdjustments)
            }
            RamadanDaySchedule(
                ramadanDay = dayNum,
                hijriYear = targetHijriYear,
                gregorianDate = greg,
                suhoorEndsAt = times?.fajr,
                iftarAt = times?.maghrib,
                isToday = greg == today,
                isLastTenNights = dayNum >= 21,
                isOddLastTenNight = dayNum in setOf(21, 23, 25, 27, 29)
            )
        }

        return RamadanDashboardSummary(
            activeHijriYear = targetHijriYear,
            isCurrentlyRamadan = isCurrentlyRamadan,
            currentRamadanDay = if (isCurrentlyRamadan) currentHijri.day else null,
            totalDaysInRamadan = ramadanLength,
            daysUntilRamadanStart = daysUntilRamadan,
            daysUntilEidAlFitr = daysUntilEid,
            ramadanStartGregorian = ramadanStartGreg,
            eidAlFitrGregorian = eidAlFitrGreg,
            todaySuhoorEnds = todayTimes?.fajr,
            todayIftar = todayTimes?.maghrib,
            nextMilestoneLabel = milestoneLabel,
            nextMilestoneTime = milestoneTime,
            nextMilestoneRemaining = milestoneRemaining,
            scheduleDays = scheduleDays,
            moonSightingDisclaimer = MOON_SIGHTING_DISCLAIMER
        )
    }
}
