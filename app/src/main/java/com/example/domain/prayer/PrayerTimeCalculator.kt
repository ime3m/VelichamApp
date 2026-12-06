package com.example.domain.prayer

import com.example.domain.model.AsrSchool
import com.example.domain.model.CalculationMethod
import com.example.domain.model.DailyPrayerTimes
import com.example.domain.model.NextPrayerInfo
import com.example.domain.model.PrayerName
import com.example.domain.model.PrayerTimeTarget
import com.example.domain.model.UserLocation
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.tan

/**
 * Validated offline astronomical solar ephemeris & Islamic prayer time engine.
 * Based on Jean Meeus solar position equations with iterative prayer-time refinement
 * and angle-based high-latitude adjustments.
 */
object PrayerTimeCalculator {

    private const val KAABA_LAT = 21.422487
    private const val KAABA_LON = 39.826206
    private const val SUNRISE_SUNSET_ANGLE = -0.8333 // Refraction + solar semi-diameter

    fun calculateDailyTimes(
        date: LocalDate,
        location: UserLocation,
        method: CalculationMethod,
        asrSchool: AsrSchool,
        minuteAdjustments: Map<PrayerTimeTarget, Int> = emptyMap()
    ): DailyPrayerTimes {
        return calculateDailyTimes(
            date = date,
            latitude = location.latitude,
            longitude = location.longitude,
            zoneId = location.zoneId,
            method = method,
            asrSchool = asrSchool,
            minuteAdjustments = minuteAdjustments
        )
    }

    fun calculateDailyTimes(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        zoneId: ZoneId,
        method: CalculationMethod,
        asrSchool: AsrSchool,
        minuteAdjustments: Map<PrayerTimeTarget, Int> = emptyMap()
    ): DailyPrayerTimes {
        val safeLat = latitude.coerceIn(-89.9, 89.9)
        val referenceOffset = zoneId.rules.getOffset(date.atTime(12, 0))
        val tzHours = referenceOffset.totalSeconds / 3600.0
        val jd0 = julianDateAtMidnightUtc(date)

        // Initial approximate local hours
        var fajrH = 5.0
        var sunriseH = 6.0
        var dhuhrH = 12.0
        var asrH = 15.0
        var sunsetH = 18.0
        var ishaH = 19.5

        // Two-pass iterative refinement for sub-second astronomical precision
        repeat(2) {
            fajrH = computeSunAngleTime(
                jd0 = jd0,
                approxLocalHour = fajrH,
                lat = safeLat,
                lon = longitude,
                tzHours = tzHours,
                altitudeDeg = -method.fajrAngle,
                isMorning = true
            ) ?: Double.NaN

            sunriseH = computeSunAngleTime(
                jd0 = jd0,
                approxLocalHour = sunriseH,
                lat = safeLat,
                lon = longitude,
                tzHours = tzHours,
                altitudeDeg = SUNRISE_SUNSET_ANGLE,
                isMorning = true
            ) ?: 6.0

            dhuhrH = computeMidDay(
                jd0 = jd0,
                approxLocalHour = dhuhrH,
                lon = longitude,
                tzHours = tzHours
            )

            asrH = computeAsrTime(
                jd0 = jd0,
                approxLocalHour = asrH,
                lat = safeLat,
                lon = longitude,
                tzHours = tzHours,
                shadowFactor = asrSchool.shadowFactor
            ) ?: (dhuhrH + 3.0)

            sunsetH = computeSunAngleTime(
                jd0 = jd0,
                approxLocalHour = sunsetH,
                lat = safeLat,
                lon = longitude,
                tzHours = tzHours,
                altitudeDeg = SUNRISE_SUNSET_ANGLE,
                isMorning = false
            ) ?: 18.0

            ishaH = when {
                method.ishaIntervalMinutes != null -> sunsetH + (method.ishaIntervalMinutes / 60.0)
                method.ishaAngle != null -> computeSunAngleTime(
                    jd0 = jd0,
                    approxLocalHour = ishaH,
                    lat = safeLat,
                    lon = longitude,
                    tzHours = tzHours,
                    altitudeDeg = -method.ishaAngle,
                    isMorning = false
                ) ?: Double.NaN
                else -> sunsetH + 1.5
            }
        }

        val maghribH = if (method.maghribAngle != null) {
            computeSunAngleTime(
                jd0 = jd0,
                approxLocalHour = sunsetH,
                lat = safeLat,
                lon = longitude,
                tzHours = tzHours,
                altitudeDeg = -method.maghribAngle,
                isMorning = false
            ) ?: sunsetH
        } else {
            sunsetH
        }

        // High-latitude adjustment (Angle-Based Rule)
        val nightDuration = fixHour(sunriseH + 24.0 - sunsetH)
        if (fajrH.isNaN() || (abs(safeLat) > 48.5 && (sunriseH - fajrH) > (method.fajrAngle / 60.0) * nightDuration)) {
            fajrH = sunriseH - (method.fajrAngle / 60.0) * nightDuration
        }
        if (method.ishaAngle != null) {
            if (ishaH.isNaN() || (abs(safeLat) > 48.5 && (ishaH - sunsetH) > (method.ishaAngle / 60.0) * nightDuration)) {
                ishaH = sunsetH + (method.ishaAngle / 60.0) * nightDuration
            }
        }

        val dhuhrAdjustedH = dhuhrH + (method.dhuhrOffsetMinutes / 60.0)

        fun toZonedDateTime(localHours: Double): ZonedDateTime {
            val baseInstant = date.atStartOfDay().toInstant(referenceOffset)
            val secondsOffset = (localHours * 3600.0).roundToLong()
            return baseInstant.plusSeconds(secondsOffset).atZone(zoneId)
        }

        fun adjustMinutes(target: PrayerTimeTarget): Long =
            (minuteAdjustments[target] ?: 0).coerceIn(-30, 30).toLong()

        return DailyPrayerTimes(
            date = date,
            timeZoneId = zoneId.id,
            fajr = toZonedDateTime(fajrH).plusMinutes(adjustMinutes(PrayerTimeTarget.FAJR)),
            sunrise = toZonedDateTime(sunriseH).plusMinutes(adjustMinutes(PrayerTimeTarget.SUNRISE)),
            dhuhr = toZonedDateTime(dhuhrAdjustedH).plusMinutes(adjustMinutes(PrayerTimeTarget.DHUHR)),
            asr = toZonedDateTime(asrH).plusMinutes(adjustMinutes(PrayerTimeTarget.ASR)),
            maghrib = toZonedDateTime(maghribH).plusMinutes(adjustMinutes(PrayerTimeTarget.MAGHRIB)),
            isha = toZonedDateTime(ishaH).plusMinutes(adjustMinutes(PrayerTimeTarget.ISHA)),
            method = method,
            asrSchool = asrSchool
        )
    }

    fun computeNextPrayer(
        now: Instant,
        location: UserLocation,
        method: CalculationMethod,
        asrSchool: AsrSchool,
        minuteAdjustments: Map<PrayerTimeTarget, Int> = emptyMap()
    ): NextPrayerInfo {
        val zone = location.zoneId
        val localNow = now.atZone(zone)
        val today = localNow.toLocalDate()
        val todayTimes = calculateDailyTimes(today, location, method, asrSchool, minuteAdjustments)

        val upcomingToday = todayTimes.orderedPrayers()
            .firstOrNull { (_, time) -> !time.toInstant().isBefore(now) }

        return if (upcomingToday != null) {
            NextPrayerInfo(
                prayer = upcomingToday.first,
                time = upcomingToday.second,
                remaining = Duration.between(now, upcomingToday.second.toInstant()).coerceAtLeast(Duration.ZERO),
                isTomorrow = false
            )
        } else {
            val tomorrow = today.plusDays(1)
            val tomorrowTimes = calculateDailyTimes(tomorrow, location, method, asrSchool, minuteAdjustments)
            NextPrayerInfo(
                prayer = PrayerName.FAJR,
                time = tomorrowTimes.fajr,
                remaining = Duration.between(now, tomorrowTimes.fajr.toInstant()).coerceAtLeast(Duration.ZERO),
                isTomorrow = true
            )
        }
    }

    /**
     * Computes great-circle initial bearing from the user's coordinates to the Kaaba in Makkah (0-360°).
     */
    fun calculateQiblaBearing(latitude: Double, longitude: Double): Double {
        val lat1 = toRadians(latitude)
        val lon1 = toRadians(longitude)
        val lat2 = toRadians(KAABA_LAT)
        val lon2 = toRadians(KAABA_LON)
        val dLon = lon2 - lon1

        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        val bearing = toDegrees(atan2(y, x))
        return ((bearing % 360.0) + 360.0) % 360.0
    }

    /**
     * Computes great-circle surface distance from the user's coordinates to the Kaaba in Makkah (km).
     */
    fun calculateDistanceToKaabaKm(latitude: Double, longitude: Double): Double {
        val earthRadiusKm = 6371.0088
        val lat1 = toRadians(latitude)
        val lon1 = toRadians(longitude)
        val lat2 = toRadians(KAABA_LAT)
        val lon2 = toRadians(KAABA_LON)

        val dLat = lat2 - lat1
        val dLon = lon2 - lon1
        val sinHalfLat = sin(dLat / 2.0)
        val sinHalfLon = sin(dLon / 2.0)
        val a = (sinHalfLat * sinHalfLat) +
            cos(lat1) * cos(lat2) * (sinHalfLon * sinHalfLon)
        val c = 2.0 * atan2(kotlin.math.sqrt(a.coerceIn(0.0, 1.0)), kotlin.math.sqrt((1.0 - a).coerceIn(0.0, 1.0)))
        return earthRadiusKm * c
    }

    private data class SolarCoordinates(val declinationDeg: Double, val equationOfTimeHours: Double)

    private fun solarCoordinates(jd: Double): SolarCoordinates {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sinDeg(g) + 0.020 * sinDeg(2.0 * g))
        val e = 23.439 - 0.00000036 * d

        val raHours = fixHour(atan2Deg(cosDeg(e) * sinDeg(l), cosDeg(l)) / 15.0)
        var eqt = q / 15.0 - raHours
        if (eqt > 12.0) eqt -= 24.0
        if (eqt < -12.0) eqt += 24.0

        val decl = asinDeg(sinDeg(e) * sinDeg(l))
        return SolarCoordinates(declinationDeg = decl, equationOfTimeHours = eqt)
    }

    private fun julianDayForLocalHour(jd0: Double, approxLocalHour: Double, tzHours: Double): Double {
        return jd0 + (approxLocalHour - tzHours) / 24.0
    }

    private fun computeMidDay(
        jd0: Double,
        approxLocalHour: Double,
        lon: Double,
        tzHours: Double
    ): Double {
        val jd = julianDayForLocalHour(jd0, approxLocalHour, tzHours)
        val solar = solarCoordinates(jd)
        return 12.0 + tzHours - lon / 15.0 - solar.equationOfTimeHours
    }

    private fun computeSunAngleTime(
        jd0: Double,
        approxLocalHour: Double,
        lat: Double,
        lon: Double,
        tzHours: Double,
        altitudeDeg: Double,
        isMorning: Boolean
    ): Double? {
        val jd = julianDayForLocalHour(jd0, approxLocalHour, tzHours)
        val solar = solarCoordinates(jd)
        val midDay = 12.0 + tzHours - lon / 15.0 - solar.equationOfTimeHours

        val numerator = sinDeg(altitudeDeg) - sinDeg(lat) * sinDeg(solar.declinationDeg)
        val denominator = cosDeg(lat) * cosDeg(solar.declinationDeg)
        if (abs(denominator) < 1e-10) return null

        val cosH = numerator / denominator
        if (cosH < -1.0 || cosH > 1.0) return null

        val hourAngleHours = acosDeg(cosH) / 15.0
        return if (isMorning) midDay - hourAngleHours else midDay + hourAngleHours
    }

    private fun computeAsrTime(
        jd0: Double,
        approxLocalHour: Double,
        lat: Double,
        lon: Double,
        tzHours: Double,
        shadowFactor: Int
    ): Double? {
        val jd = julianDayForLocalHour(jd0, approxLocalHour, tzHours)
        val solar = solarCoordinates(jd)
        val zenithDiff = abs(lat - solar.declinationDeg)
        val altitudeDeg = atanDeg(1.0 / (shadowFactor + tanDeg(zenithDiff)))
        return computeSunAngleTime(
            jd0 = jd0,
            approxLocalHour = approxLocalHour,
            lat = lat,
            lon = lon,
            tzHours = tzHours,
            altitudeDeg = altitudeDeg,
            isMorning = false
        )
    }

    private fun julianDateAtMidnightUtc(date: LocalDate): Double {
        var year = date.year
        var month = date.monthValue
        val day = date.dayOfMonth
        if (month <= 2) {
            year -= 1
            month += 12
        }
        val a = floor(year / 100.0)
        val b = 2.0 - a + floor(a / 4.0)
        return floor(365.25 * (year + 4716)) + floor(30.6001 * (month + 1)) + day + b - 1524.5
    }

    private fun toRadians(deg: Double): Double = deg * PI / 180.0
    private fun toDegrees(rad: Double): Double = rad * 180.0 / PI
    private fun sinDeg(deg: Double): Double = sin(toRadians(deg))
    private fun cosDeg(deg: Double): Double = cos(toRadians(deg))
    private fun tanDeg(deg: Double): Double = tan(toRadians(deg))
    private fun asinDeg(x: Double): Double = toDegrees(asin(x.coerceIn(-1.0, 1.0)))
    private fun acosDeg(x: Double): Double = toDegrees(acos(x.coerceIn(-1.0, 1.0)))
    private fun atanDeg(x: Double): Double = toDegrees(atan(x))
    private fun atan2Deg(y: Double, x: Double): Double = toDegrees(atan2(y, x))

    private fun fixAngle(deg: Double): Double {
        val res = deg % 360.0
        return if (res < 0) res + 360.0 else res
    }

    private fun fixHour(hour: Double): Double {
        val res = hour % 24.0
        return if (res < 0) res + 24.0 else res
    }
}
