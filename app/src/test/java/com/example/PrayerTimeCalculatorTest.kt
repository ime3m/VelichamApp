package com.example

import com.example.domain.model.AsrSchool
import com.example.domain.model.CalculationMethod
import com.example.domain.model.LocationSource
import com.example.domain.model.PrayerName
import com.example.domain.model.PrayerTimeTarget
import com.example.domain.model.UserLocation
import com.example.domain.prayer.CountryMethodMapper
import com.example.domain.prayer.PrayerTimeCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class PrayerTimeCalculatorTest {

    @Test
    fun `daily prayers are strictly chronological across global cities`() {
        val cities = listOf(
            UserLocation("Makkah", "Saudi Arabia", "SA", 21.4225, 39.8262, "Asia/Riyadh", LocationSource.MANUAL),
            UserLocation("Chennai", "India", "IN", 13.0827, 80.2707, "Asia/Kolkata", LocationSource.MANUAL),
            UserLocation("London", "United Kingdom", "GB", 51.5072, -0.1276, "Europe/London", LocationSource.MANUAL),
            UserLocation("New York", "United States", "US", 40.7128, -74.0060, "America/New_York", LocationSource.MANUAL),
            UserLocation("Jakarta", "Indonesia", "ID", -6.2088, 106.8456, "Asia/Jakarta", LocationSource.MANUAL)
        )
        val dates = listOf(
            LocalDate.of(2026, 1, 15),
            LocalDate.of(2026, 6, 21),
            LocalDate.of(2026, 11, 29)
        )

        for (city in cities) {
            val method = CountryMethodMapper.methodForCountry(city.countryCode, city.country)
            for (date in dates) {
                val times = PrayerTimeCalculator.calculateDailyTimes(
                    date = date,
                    location = city,
                    method = method,
                    asrSchool = AsrSchool.SHAFI
                )
                assertTrue("Fajr < Sunrise for ${city.city}", times.fajr.isBefore(times.sunrise))
                assertTrue("Sunrise < Dhuhr for ${city.city}", times.sunrise.isBefore(times.dhuhr))
                assertTrue("Dhuhr < Asr for ${city.city}", times.dhuhr.isBefore(times.asr))
                assertTrue("Asr < Maghrib for ${city.city}", times.asr.isBefore(times.maghrib))
                assertTrue("Maghrib < Isha for ${city.city}", times.maghrib.isBefore(times.isha))
                assertEquals(city.timeZoneId, times.fajr.zone.id)
            }
        }
    }

    @Test
    fun `hanafi asr is strictly later than shafi asr`() {
        val chennai = UserLocation("Chennai", "India", "IN", 13.0827, 80.2707, "Asia/Kolkata", LocationSource.MANUAL)
        val date = LocalDate.of(2026, 11, 29)

        val shafi = PrayerTimeCalculator.calculateDailyTimes(date, chennai, CalculationMethod.KARACHI, AsrSchool.SHAFI)
        val hanafi = PrayerTimeCalculator.calculateDailyTimes(date, chennai, CalculationMethod.KARACHI, AsrSchool.HANAFI)

        assertTrue("Hanafi Asr must be later than Shafi Asr", hanafi.asr.isAfter(shafi.asr))
        assertEquals(shafi.fajr.toInstant().epochSecond, hanafi.fajr.toInstant().epochSecond)
    }

    @Test
    fun `country mapper selects expected regional conventions`() {
        assertEquals(CalculationMethod.UMM_AL_QURA, CountryMethodMapper.methodForCountry("SA", "Saudi Arabia"))
        assertEquals(CalculationMethod.KARACHI, CountryMethodMapper.methodForCountry("IN", "India"))
        assertEquals(CalculationMethod.KARACHI, CountryMethodMapper.methodForCountry("PK", "Pakistan"))
        assertEquals(CalculationMethod.EGYPTIAN, CountryMethodMapper.methodForCountry("EG", "Egypt"))
        assertEquals(CalculationMethod.ISNA, CountryMethodMapper.methodForCountry("US", "United States"))
        assertEquals(CalculationMethod.SINGAPORE, CountryMethodMapper.methodForCountry("MY", "Malaysia"))
        assertEquals(CalculationMethod.MUSLIM_WORLD_LEAGUE, CountryMethodMapper.methodForCountry("GB", "United Kingdom"))
    }

    @Test
    fun `next prayer rolls over to tomorrow fajr after isha`() {
        val makkah = UserLocation("Makkah", "Saudi Arabia", "SA", 21.4225, 39.8262, "Asia/Riyadh", LocationSource.MANUAL)
        val lateNight = ZonedDateTime.of(2026, 11, 29, 23, 30, 0, 0, ZoneId.of("Asia/Riyadh")).toInstant()

        val next = PrayerTimeCalculator.computeNextPrayer(
            now = lateNight,
            location = makkah,
            method = CalculationMethod.UMM_AL_QURA,
            asrSchool = AsrSchool.SHAFI
        )

        assertEquals(PrayerName.FAJR, next.prayer)
        assertTrue(next.isTomorrow)
        assertEquals(LocalDate.of(2026, 11, 30), next.time.toLocalDate())
    }

    @Test
    fun `qibla bearing returns expected directions`() {
        val nyBearing = PrayerTimeCalculator.calculateQiblaBearing(40.7128, -74.0060)
        assertTrue("New York Qibla should be ~58 deg NE, got $nyBearing", nyBearing in 55.0..62.0)

        val jakartaBearing = PrayerTimeCalculator.calculateQiblaBearing(-6.2088, 106.8456)
        assertTrue("Jakarta Qibla should be ~295 deg WNW, got $jakartaBearing", jakartaBearing in 290.0..300.0)
    }

    @Test
    fun `kuwait philippines saudi india uk and high latitudes compute valid chronological schedules across DST`() {
        val cities = listOf(
            UserLocation("Kuwait City", "Kuwait", "KW", 29.3759, 47.9774, "Asia/Kuwait", LocationSource.MANUAL),
            UserLocation("Manila", "Philippines", "PH", 14.5995, 120.9842, "Asia/Manila", LocationSource.MANUAL),
            UserLocation("Riyadh", "Saudi Arabia", "SA", 24.7136, 46.6753, "Asia/Riyadh", LocationSource.MANUAL),
            UserLocation("Mumbai", "India", "IN", 19.0760, 72.8777, "Asia/Kolkata", LocationSource.MANUAL),
            UserLocation("London", "United Kingdom", "GB", 51.5072, -0.1276, "Europe/London", LocationSource.MANUAL),
            UserLocation("Oslo", "Norway", "NO", 59.9139, 10.7522, "Europe/Oslo", LocationSource.MANUAL)
        )
        assertEquals(CalculationMethod.SINGAPORE, CountryMethodMapper.methodForCountry("PH", "Philippines"))
        assertEquals(CalculationMethod.KUWAIT, CountryMethodMapper.methodForCountry("KW", "Kuwait"))

        val dstAndSolsticeDates = listOf(
            LocalDate.of(2026, 3, 29), // Europe DST spring forward
            LocalDate.of(2026, 6, 21), // Northern summer solstice (high latitude fallback)
            LocalDate.of(2026, 10, 25), // Europe DST fall back
            LocalDate.of(2026, 12, 21) // Northern winter solstice
        )

        for (city in cities) {
            val method = CountryMethodMapper.methodForCountry(city.countryCode, city.country)
            for (date in dstAndSolsticeDates) {
                val times = PrayerTimeCalculator.calculateDailyTimes(date, city, method, AsrSchool.SHAFI)
                assertTrue("Fajr < Sunrise for ${city.city} on $date", times.fajr.isBefore(times.sunrise))
                assertTrue("Sunrise < Dhuhr for ${city.city} on $date", times.sunrise.isBefore(times.dhuhr))
                assertTrue("Dhuhr < Asr for ${city.city} on $date", times.dhuhr.isBefore(times.asr))
                assertTrue("Asr < Maghrib for ${city.city} on $date", times.asr.isBefore(times.maghrib))
                assertTrue("Maghrib < Isha for ${city.city} on $date", times.maghrib.isBefore(times.isha))
            }
        }
    }

    @Test
    fun `manual minute adjustments shift individual prayers accurately and clamp bounds`() {
        val manila = UserLocation("Manila", "Philippines", "PH", 14.5995, 120.9842, "Asia/Manila", LocationSource.MANUAL)
        val date = LocalDate.of(2026, 5, 15)
        val base = PrayerTimeCalculator.calculateDailyTimes(date, manila, CalculationMethod.SINGAPORE, AsrSchool.SHAFI)
        val adjusted = PrayerTimeCalculator.calculateDailyTimes(
            date = date,
            location = manila,
            method = CalculationMethod.SINGAPORE,
            asrSchool = AsrSchool.SHAFI,
            minuteAdjustments = mapOf(
                PrayerTimeTarget.FAJR to 5,
                PrayerTimeTarget.MAGHRIB to -3,
                PrayerTimeTarget.ISHA to 99 // should clamp to +30
            )
        )

        assertEquals(5L, Duration.between(base.fajr, adjusted.fajr).toMinutes())
        assertEquals(0L, Duration.between(base.dhuhr, adjusted.dhuhr).toMinutes())
        assertEquals(-3L, Duration.between(base.maghrib, adjusted.maghrib).toMinutes())
        assertEquals(30L, Duration.between(base.isha, adjusted.isha).toMinutes())
    }
}
