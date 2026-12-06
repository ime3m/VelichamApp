package com.example

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.AsrSchool
import com.example.domain.model.CalculationMethod
import com.example.domain.model.LocationSource
import com.example.domain.model.PrayerName
import com.example.domain.model.PrepReminderStyle
import com.example.domain.model.UserLocation
import com.example.domain.model.UserPreferences
import com.example.notifications.NotificationStateStore
import com.example.notifications.PrayerNotificationCopyBuilder
import com.example.notifications.PrayerNotificationReceiver
import com.example.notifications.PrayerNotificationScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PrayerPreparationReminderTest {

    private lateinit var app: Application
    private lateinit var scheduler: PrayerNotificationScheduler

    private val chennai = UserLocation(
        city = "Chennai",
        country = "India",
        countryCode = "IN",
        latitude = 13.0827,
        longitude = 80.2707,
        timeZoneId = "Asia/Kolkata",
        source = LocationSource.MANUAL
    )

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        NotificationStateStore.clearAllForTesting(app)
        scheduler = PrayerNotificationScheduler(app)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @Test
    fun `schedules independent Wudu preparation reminders even when main prayer notifications are off`() {
        val earlyMorning = ZonedDateTime.of(2026, 11, 30, 0, 10, 0, 0, chennai.zoneId).toInstant()
        val prefs = UserPreferences(
            location = chennai,
            calculationMethod = CalculationMethod.KARACHI,
            asrSchool = AsrSchool.SHAFI,
            notificationsEnabled = false,
            prepReminderEnabled = true,
            prepEnabledPrayers = setOf(PrayerName.FAJR, PrayerName.ASR, PrayerName.MAGHRIB),
            prepMinutesPerPrayer = mapOf(
                PrayerName.FAJR to 20,
                PrayerName.DHUHR to 15,
                PrayerName.ASR to 10,
                PrayerName.MAGHRIB to 30,
                PrayerName.ISHA to 15
            )
        )

        scheduler.syncSchedule(
            preferences = prefs,
            reason = "test_wudu_prep",
            forceReschedule = true,
            now = earlyMorning
        )

        val snapshot = NotificationStateStore.loadSnapshot(app)
        val todayAlerts = snapshot.scheduledAlerts.filter { it.eventKey.startsWith("2026-11-30_") }

        // Only the 3 enabled Wudu prep reminders should exist; no main/regular notifications
        assertEquals(3, todayAlerts.size)
        assertTrue(todayAlerts.all { it.isWuduPrep })
        assertEquals(
            setOf(PrayerName.FAJR, PrayerName.ASR, PrayerName.MAGHRIB),
            todayAlerts.map { it.prayer }.toSet()
        )

        val fajrPrep = todayAlerts.first { it.prayer == PrayerName.FAJR }
        assertEquals(20, fajrPrep.leadMinutes)
        assertEquals(fajrPrep.prayerEpochMs - 20 * 60_000L, fajrPrep.triggerEpochMs)

        val maghribPrep = todayAlerts.first { it.prayer == PrayerName.MAGHRIB }
        assertEquals(30, maghribPrep.leadMinutes)
        assertEquals(maghribPrep.prayerEpochMs - 30 * 60_000L, maghribPrep.triggerEpochMs)

        // Disabling prepReminderEnabled while notificationsEnabled is false clears everything
        scheduler.syncSchedule(
            preferences = prefs.copy(prepReminderEnabled = false),
            reason = "test_wudu_prep_off",
            forceReschedule = true,
            now = earlyMorning
        )
        assertTrue(NotificationStateStore.loadSnapshot(app).scheduledAlerts.isEmpty())
    }

    @Test
    fun `Wudu preparation notification copy explicitly guides Wudu and remaining countdown`() {
        val nowMs = 1_700_000_000_000L
        val prayerMs = nowMs + Duration.ofMinutes(20).toMillis()
        val copy = PrayerNotificationCopyBuilder.buildCopy(
            prayerName = "Asr",
            formattedPrayerTime = "3:45 PM",
            prayerEpochMs = prayerMs,
            nowEpochMs = nowMs,
            isPrePrayer = true,
            nextPrayerName = "Maghrib",
            nextPrayerEpochMs = prayerMs + Duration.ofHours(2).toMillis(),
            cityLabel = "Chennai, India",
            isWuduPrep = true
        )

        assertTrue(copy.title.contains("Wudu"))
        assertTrue(copy.title.contains("Asr"))
        assertTrue(copy.title.contains("20 min"))
        assertTrue(copy.body.contains("Perform Wudu"))
        assertTrue(copy.body.contains("3:45 PM"))
        assertTrue(copy.showCountdownChronometer)
    }

    @Test
    fun `receiver delivers Wudu prep alert when enabled and suppresses unenabled prayers`() {
        val now = Instant.now()
        val prefs = UserPreferences(
            location = chennai,
            notificationsEnabled = false,
            prepReminderEnabled = true,
            prepEnabledPrayers = setOf(PrayerName.ASR),
            prepMinutesPerPrayer = mapOf(PrayerName.ASR to 15)
        )
        scheduler.syncSchedule(prefs, forceReschedule = true, now = now)
        val version = NotificationStateStore.currentScheduleVersion(app)
        val receiver = PrayerNotificationReceiver()
        val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val asrKey = "2026-11-30_ASR_WUDU_PREP_15"
        val asrIntent = Intent(app, PrayerNotificationReceiver::class.java).apply {
            action = PrayerNotificationReceiver.ACTION_PRAYER_ALERT
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Asr")
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.ASR.name)
            putExtra(PrayerNotificationReceiver.EXTRA_CITY_LABEL, "Chennai, India")
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "3:45 PM")
            putExtra(PrayerNotificationReceiver.EXTRA_IS_PRE_PRAYER, true)
            putExtra(PrayerNotificationReceiver.EXTRA_IS_WUDU_PREP, true)
            putExtra(PrayerNotificationReceiver.EXTRA_LEAD_MINUTES, 15)
            putExtra(PrayerNotificationReceiver.EXTRA_SCHEDULE_VERSION, version)
            putExtra(PrayerNotificationReceiver.EXTRA_EVENT_KEY, asrKey)
            putExtra(PrayerNotificationReceiver.EXTRA_TRIGGER_EPOCH_MS, now.toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_EPOCH_MS, now.plusSeconds(900).toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, 3002)
        }
        receiver.onReceive(app, asrIntent)
        assertTrue(NotificationStateStore.wasEventDelivered(app, asrKey))
        assertEquals(1, shadowOf(notifManager).allNotifications.size)

        // Dhuhr is not in prepEnabledPrayers -> must not be delivered
        val dhuhrKey = "2026-11-30_DHUHR_WUDU_PREP_15"
        val dhuhrIntent = Intent(asrIntent).apply {
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Dhuhr")
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.DHUHR.name)
            putExtra(PrayerNotificationReceiver.EXTRA_EVENT_KEY, dhuhrKey)
            putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, 3001)
        }
        receiver.onReceive(app, dhuhrIntent)
        assertFalse(NotificationStateStore.wasEventDelivered(app, dhuhrKey))
        assertEquals(1, shadowOf(notifManager).allNotifications.size)
    }

    @Test
    fun `supports 30 minute pre-prayer lead and shifts overlapping prep reminder to avoid conflict`() {
        val earlyMorning = ZonedDateTime.of(2026, 11, 30, 0, 10, 0, 0, chennai.zoneId).toInstant()
        val prefs = UserPreferences(
            location = chennai,
            calculationMethod = CalculationMethod.KARACHI,
            asrSchool = AsrSchool.SHAFI,
            notificationsEnabled = true,
            notificationMinutesBefore = 30,
            prepReminderEnabled = true,
            prepReminderStyle = PrepReminderStyle.SALAH_PREP,
            prepEnabledPrayers = setOf(PrayerName.DHUHR),
            prepMinutesPerPrayer = mapOf(PrayerName.DHUHR to 30)
        )

        scheduler.syncSchedule(
            preferences = prefs,
            reason = "test_conflict_guard",
            forceReschedule = true,
            now = earlyMorning
        )

        val todayAlerts = NotificationStateStore.loadSnapshot(app).scheduledAlerts
            .filter { it.eventKey.startsWith("2026-11-30_DHUHR") }

        val regularPre = todayAlerts.firstOrNull { it.isPrePrayer && !it.isWuduPrep }
        val prepAlert = todayAlerts.firstOrNull { it.isWuduPrep }

        assertTrue("30m pre-prayer alert must be scheduled", regularPre != null)
        assertEquals(30, regularPre!!.leadMinutes)
        assertTrue("Prep alert must be scheduled", prepAlert != null)
        assertTrue("Overlapping prep alert must be flagged as adjusted", prepAlert!!.isPrepConflictAdjusted)
        assertEquals("Overlapping 30m prep shifts to 35m before prayer", 35, prepAlert.leadMinutes)
        assertTrue(prepAlert.triggerEpochMs < regularPre.triggerEpochMs)

        // Verify SALAH_PREP copy differs cleanly from Wudu style
        val salahCopy = PrayerNotificationCopyBuilder.buildCopy(
            prayerName = "Dhuhr",
            formattedPrayerTime = "12:15 PM",
            prayerEpochMs = earlyMorning.toEpochMilli() + Duration.ofMinutes(35).toMillis(),
            nowEpochMs = earlyMorning.toEpochMilli(),
            isPrePrayer = true,
            nextPrayerName = "Asr",
            nextPrayerEpochMs = earlyMorning.toEpochMilli() + Duration.ofHours(3).toMillis(),
            cityLabel = "Chennai, India",
            isWuduPrep = true,
            prepStyle = PrepReminderStyle.SALAH_PREP
        )
        assertFalse(salahCopy.title.contains("Wudu"))
        assertTrue(salahCopy.title.startsWith("Dhuhr") && salahCopy.title.contains("Prepare"))
    }
}
