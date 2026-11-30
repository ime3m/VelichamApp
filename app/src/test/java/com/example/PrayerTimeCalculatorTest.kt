package com.example

import com.example.domain.model.AsrSchool
import com.example.domain.model.CalculationMethod
import com.example.domain.model.LocationSource
import com.example.domain.model.PrayerName
import com.example.domain.model.UserLocation
import com.example.domain.prayer.CountryMethodMapper
import com.example.domain.prayer.PrayerTimeCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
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
}
