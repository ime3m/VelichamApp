package com.example

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.test.core.app.ApplicationProvider
import com.example.data.qibla.CompassAccuracyLevel
import com.example.data.qibla.QiblaCompassController
import com.example.data.qibla.QiblaMath
import com.example.domain.hijri.HijriCalendarEngine
import com.example.domain.prayer.PrayerTimeCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSensor
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QiblaAndHijriCalendarTest {

    @Test
    fun `qibla bearing and kaaba distance match real geographic coordinates`() {
        val makkahDistance = PrayerTimeCalculator.calculateDistanceToKaabaKm(21.422487, 39.826206)
        assertTrue("Makkah distance should be near 0 km, got $makkahDistance", makkahDistance < 0.05)

        val nyBearing = PrayerTimeCalculator.calculateQiblaBearing(40.7128, -74.0060)
        val nyDistance = PrayerTimeCalculator.calculateDistanceToKaabaKm(40.7128, -74.0060)
        assertEquals(58.5, nyBearing, 1.0)
        assertEquals(10300.0, nyDistance, 150.0)

        val londonBearing = PrayerTimeCalculator.calculateQiblaBearing(51.5072, -0.1276)
        val londonDistance = PrayerTimeCalculator.calculateDistanceToKaabaKm(51.5072, -0.1276)
        assertEquals(119.0, londonBearing, 1.0)
        assertEquals(4800.0, londonDistance, 150.0)

        val tokyoBearing = PrayerTimeCalculator.calculateQiblaBearing(35.6762, 139.6503)
        val tokyoDistance = PrayerTimeCalculator.calculateDistanceToKaabaKm(35.6762, 139.6503)
        assertEquals(293.0, tokyoBearing, 1.5)
        assertEquals(9480.0, tokyoDistance, 150.0)

        val chennaiBearing = PrayerTimeCalculator.calculateQiblaBearing(13.0827, 80.2707)
        val chennaiDistance = PrayerTimeCalculator.calculateDistanceToKaabaKm(13.0827, 80.2707)
        assertEquals(289.0, chennaiBearing, 2.0)
        assertEquals(4350.0, chennaiDistance, 250.0)
    }

    @Test
    fun `qibla circular angle math handles north wraparound without jumping`() {
        assertEquals(10f, QiblaMath.shortestAngleDelta(355f, 5f), 0.01f)
        assertEquals(-10f, QiblaMath.shortestAngleDelta(5f, 355f), 0.01f)
        assertEquals(0f, QiblaMath.shortestAngleDelta(180f, 180f), 0.01f)

        val smoothed = QiblaMath.lowPassFilterAngle(currentDegrees = 358f, targetDegrees = 2f, alpha = 0.25f)
        assertEquals(359f, smoothed, 0.01f)

        assertEquals(12.5f, QiblaMath.magneticToTrueNorth(10f, 2.5f), 0.01f)
        assertEquals(356.0f, QiblaMath.magneticToTrueNorth(2f, -6.0f), 0.01f)
    }

    @Test
    fun `compass controller detects missing sensors and reports unavailable gracefully`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val controller = QiblaCompassController(context)
        assertFalse(controller.hasCompassSensor)
        assertEquals(CompassAccuracyLevel.UNAVAILABLE, controller.state.value.accuracyLevel)
        assertFalse(controller.state.value.hasCompassSensor)
    }

    @Test
    fun `compass controller activates when rotation vector sensor exists and computes declination`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val shadowSensorManager = Shadows.shadowOf(sensorManager)
        shadowSensorManager.addSensor(ShadowSensor.newInstance(Sensor.TYPE_ROTATION_VECTOR))

        val controller = QiblaCompassController(context)
        assertTrue(controller.hasCompassSensor)
        assertTrue(controller.state.value.hasCompassSensor)
        assertTrue(controller.state.value.usingRotationVector)

        controller.updateLocation(latitude = 40.7128, longitude = -74.0060)
        // New York has negative (west) magnetic declination around -12°
        assertTrue(
            "Expected negative declination in NYC, got ${controller.state.value.magneticDeclinationDegrees}",
            controller.state.value.magneticDeclinationDegrees < -5f
        )

        controller.start()
        controller.stop()
    }

    @Test
    fun `hijri calendar offset round trips cleanly and preserves grid structure`() {
        val referenceDate = LocalDate.of(2026, 11, 30)
        for (offset in -2..2) {
            val hijri = HijriCalendarEngine.computeAdjustedHijriDate(referenceDate, offset)
            val convertedBack = HijriCalendarEngine.resolveGregorianDate(
                hijriYear = hijri.year,
                hijriMonth = hijri.monthNumber,
                hijriDay = hijri.day,
                offsetDays = offset
            )
            assertEquals("Round-trip failed for offset=$offset", referenceDate, convertedBack)

            val grid = HijriCalendarEngine.buildMonthGrid(
                hijriYear = hijri.year,
                hijriMonth = hijri.monthNumber,
                localToday = referenceDate,
                offsetDays = offset
            )
            assertTrue(grid.days.size in 29..30)
            assertTrue(grid.leadingEmptyCells in 0..6)
            assertEquals(1, grid.days.count { it.isToday })
            assertEquals(referenceDate, grid.days.first { it.isToday }.gregorianDate)
        }

        val zeroHijri = HijriCalendarEngine.computeAdjustedHijriDate(referenceDate, 0)
        val plusOneHijri = HijriCalendarEngine.computeAdjustedHijriDate(referenceDate, 1)
        assertNotEquals(zeroHijri.day, plusOneHijri.day)
    }

    @Test
    fun `hijri calendar month navigation and islamic events are accurate`() {
        assertEquals(1449 to 1, HijriCalendarEngine.stepHijriMonth(1448, 12, 1))
        assertEquals(1447 to 12, HijriCalendarEngine.stepHijriMonth(1448, 1, -1))

        val ramadanEvents = HijriCalendarEngine.eventsForHijriDate(9, 1)
        assertTrue(ramadanEvents.any { it.title.contains("Ramadan", ignoreCase = true) && it.isMajor })

        val eidFitrEvents = HijriCalendarEngine.eventsForHijriDate(10, 1)
        assertTrue(eidFitrEvents.any { it.title.contains("Eid al-Fitr", ignoreCase = true) && it.isMajor })

        val arafahEvents = HijriCalendarEngine.eventsForHijriDate(12, 9)
        assertTrue(arafahEvents.any { it.title.contains("Arafah", ignoreCase = true) && it.isMajor })

        val eidAdhaEvents = HijriCalendarEngine.eventsForHijriDate(12, 10)
        assertTrue(eidAdhaEvents.any { it.title.contains("Eid al-Adha", ignoreCase = true) && it.isMajor })

        val upcoming = HijriCalendarEngine.upcomingMajorEvents(LocalDate.of(2026, 11, 30), offsetDays = 0)
        assertTrue(upcoming.isNotEmpty())
        assertTrue(upcoming.zipWithNext().all { (a, b) -> a.daysUntil <= b.daysUntil })
    }
}
