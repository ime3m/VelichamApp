package com.example

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.AdhanSound
import com.example.domain.model.AsrSchool
import com.example.domain.model.CalculationMethod
import com.example.domain.model.LocationSource
import com.example.domain.model.PrayerAlertMode
import com.example.domain.model.PrayerName
import com.example.domain.model.UserLocation
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.PrayerTimeCalculator
import com.example.notifications.AdhanSoundHelper
import com.example.notifications.AudioAllowanceReason
import com.example.notifications.NotificationStateStore
import com.example.notifications.PrayerNotificationCopyBuilder
import com.example.notifications.PrayerNotificationReceiver
import com.example.notifications.PrayerNotificationScheduler
import com.example.notifications.PrayerSystemEventsReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PrayerNotificationSchedulerTest {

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

    private val newYork = UserLocation(
        city = "New York",
        country = "United States",
        countryCode = "US",
        latitude = 40.7128,
        longitude = -74.0060,
        timeZoneId = "America/New_York",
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
    fun `schedules all five daily prayers at exact astronomical times`() {
        val earlyMorning = ZonedDateTime.of(2026, 11, 29, 0, 15, 0, 0, chennai.zoneId).toInstant()
        val prefs = UserPreferences(
            location = chennai,
            calculationMethod = CalculationMethod.KARACHI,
            asrSchool = AsrSchool.HANAFI,
            notificationsEnabled = true,
            notificationMinutesBefore = 0
        )

        scheduler.syncSchedule(prefs, reason = "test_five_prayers", forceReschedule = true, now = earlyMorning)

        val snapshot = NotificationStateStore.loadSnapshot(app)
        val expectedToday = PrayerTimeCalculator.calculateDailyTimes(
            LocalDate.of(2026, 11, 29),
            chennai,
            CalculationMethod.KARACHI,
            AsrSchool.HANAFI
        )

        val todayAlerts = snapshot.scheduledAlerts.filter {
            it.eventKey.startsWith("2026-11-29_") && !it.isPrePrayer
        }
        assertEquals(5, todayAlerts.size)
        PrayerName.entries.forEach { prayer ->
            val match = todayAlerts.firstOrNull { it.prayer == prayer }
            assertNotNull("Expected alert for $prayer", match)
            assertEquals(expectedToday.timeFor(prayer).toInstant().toEpochMilli(), match!!.triggerEpochMs)
        }

        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val scheduledAlarms = shadowOf(alarmManager).scheduledAlarms
        assertTrue("Expected alarms registered with AlarmManager", scheduledAlarms.size >= 15)
    }

    @Test
    fun `schedules pre-prayer reminders 5, 10, or 15 minutes before enabled prayers`() {
        val earlyMorning = ZonedDateTime.of(2026, 11, 29, 0, 15, 0, 0, chennai.zoneId).toInstant()
        val prefs = UserPreferences(
            location = chennai,
            calculationMethod = CalculationMethod.KARACHI,
            asrSchool = AsrSchool.SHAFI,
            notificationsEnabled = true,
            notificationMinutesBefore = 10,
            prayerAlertModes = mapOf(
                PrayerName.FAJR to PrayerAlertMode.FULL_ADHAN,
                PrayerName.DHUHR to PrayerAlertMode.SHORT_ADHAN,
                PrayerName.ASR to PrayerAlertMode.SILENT,
                PrayerName.MAGHRIB to PrayerAlertMode.OFF,
                PrayerName.ISHA to PrayerAlertMode.SHORT_ADHAN
            )
        )

        scheduler.syncSchedule(prefs, reason = "test_pre_prayer", forceReschedule = true, now = earlyMorning)

        val snapshot = NotificationStateStore.loadSnapshot(app)
        val todayAll = snapshot.scheduledAlerts.filter { it.eventKey.startsWith("2026-11-29_") }

        // 4 active prayers x 2 (main + 10m pre-prayer) = 8 alerts for today; Maghrib is OFF
        assertEquals(8, todayAll.size)
        assertTrue(todayAll.none { it.prayer == PrayerName.MAGHRIB })

        val dhuhrPre = todayAll.first { it.prayer == PrayerName.DHUHR && it.isPrePrayer }
        val dhuhrMain = todayAll.first { it.prayer == PrayerName.DHUHR && !it.isPrePrayer }
        assertEquals(10, dhuhrPre.leadMinutes)
        assertEquals(dhuhrMain.prayerEpochMs - 10 * 60_000L, dhuhrPre.triggerEpochMs)
    }

    @Test
    fun `changing settings invalidates old schedule version and reschedules`() {
        val now = ZonedDateTime.of(2026, 11, 29, 0, 15, 0, 0, chennai.zoneId).toInstant()
        val shafiPrefs = UserPreferences(
            location = chennai,
            calculationMethod = CalculationMethod.KARACHI,
            asrSchool = AsrSchool.SHAFI,
            notificationsEnabled = true
        )
        scheduler.syncSchedule(shafiPrefs, now = now)
        val v1 = NotificationStateStore.currentScheduleVersion(app)

        val hanafiPrefs = shafiPrefs.copy(asrSchool = AsrSchool.HANAFI)
        scheduler.syncSchedule(hanafiPrefs, now = now)
        val v2 = NotificationStateStore.currentScheduleVersion(app)

        assertNotEquals(v1, v2)

        // Attempt delivering an outdated v1 alarm -> must be dropped without marking delivered
        val outdatedKey = "2026-11-29_ASR_MAIN_SHORT_ADHAN"
        val staleIntent = Intent(app, PrayerNotificationReceiver::class.java).apply {
            action = PrayerNotificationReceiver.ACTION_PRAYER_ALERT
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Asr")
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.ASR.name)
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "3:30 PM")
            putExtra(PrayerNotificationReceiver.EXTRA_SCHEDULE_VERSION, v1)
            putExtra(PrayerNotificationReceiver.EXTRA_EVENT_KEY, outdatedKey)
            putExtra(PrayerNotificationReceiver.EXTRA_TRIGGER_EPOCH_MS, Instant.now().toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_EPOCH_MS, Instant.now().toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, 2002)
        }
        PrayerNotificationReceiver().onReceive(app, staleIntent)
        assertFalse(
            "Outdated schedule trigger must not deliver notification",
            NotificationStateStore.wasEventDelivered(app, outdatedKey)
        )
    }

    @Test
    fun `duplicate delivery for same prayer occurrence is prevented`() {
        val now = Instant.now()
        val prefs = UserPreferences(
            location = chennai,
            calculationMethod = CalculationMethod.KARACHI,
            asrSchool = AsrSchool.SHAFI,
            notificationsEnabled = true,
            prayerAlertModes = mapOf(PrayerName.MAGHRIB to PrayerAlertMode.SILENT)
        )
        scheduler.syncSchedule(prefs, forceReschedule = true, now = now)
        val version = NotificationStateStore.currentScheduleVersion(app)
        val eventKey = "2026-11-29_MAGHRIB_MAIN_SILENT"

        val intent = Intent(app, PrayerNotificationReceiver::class.java).apply {
            action = PrayerNotificationReceiver.ACTION_PRAYER_ALERT
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Maghrib")
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.MAGHRIB.name)
            putExtra(PrayerNotificationReceiver.EXTRA_CITY_LABEL, "Chennai, India")
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "5:42 PM")
            putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, PrayerAlertMode.SILENT.name)
            putExtra(PrayerNotificationReceiver.EXTRA_SCHEDULE_VERSION, version)
            putExtra(PrayerNotificationReceiver.EXTRA_EVENT_KEY, eventKey)
            putExtra(PrayerNotificationReceiver.EXTRA_TRIGGER_EPOCH_MS, now.toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_EPOCH_MS, now.toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, 2003)
        }

        val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val receiver = PrayerNotificationReceiver()

        receiver.onReceive(app, intent)
        assertTrue(NotificationStateStore.wasEventDelivered(app, eventKey))
        val firstCount = shadowOf(notifManager).allNotifications.size
        assertEquals(1, firstCount)

        // Second identical trigger must be ignored
        receiver.onReceive(app, intent)
        val secondCount = shadowOf(notifManager).allNotifications.size
        assertEquals(1, secondCount)
    }

    @Test
    fun `handles DST spring forward and fall back transitions accurately`() {
        // US DST spring-forward is Sunday 2026-03-08; fall-back is Sunday 2026-11-01
        val beforeSpringForward = ZonedDateTime.of(2026, 3, 7, 12, 0, 0, 0, newYork.zoneId).toInstant()
        val prefs = UserPreferences(
            location = newYork,
            calculationMethod = CalculationMethod.ISNA,
            asrSchool = AsrSchool.SHAFI,
            notificationsEnabled = true
        )

        scheduler.syncSchedule(prefs, forceReschedule = true, now = beforeSpringForward)
        val springAlerts = NotificationStateStore.loadSnapshot(app).scheduledAlerts
            .filter { it.eventKey.startsWith("2026-03-08_") && !it.isPrePrayer }
        assertEquals(5, springAlerts.size)
        val dhuhrSpring = springAlerts.first { it.prayer == PrayerName.DHUHR }
        val dhuhrZdtSpring = Instant.ofEpochMilli(dhuhrSpring.prayerEpochMs).atZone(newYork.zoneId)
        assertEquals(ZoneId.of("America/New_York"), dhuhrZdtSpring.zone)
        // After 2 AM EDT starts (-04:00)
        assertEquals(-4 * 3600, dhuhrZdtSpring.offset.totalSeconds)

        val beforeFallBack = ZonedDateTime.of(2026, 10, 31, 12, 0, 0, 0, newYork.zoneId).toInstant()
        scheduler.syncSchedule(prefs, forceReschedule = true, now = beforeFallBack)
        val fallAlerts = NotificationStateStore.loadSnapshot(app).scheduledAlerts
            .filter { it.eventKey.startsWith("2026-11-01_") && !it.isPrePrayer }
        assertEquals(5, fallAlerts.size)
        val dhuhrFall = fallAlerts.first { it.prayer == PrayerName.DHUHR }
        val dhuhrZdtFall = Instant.ofEpochMilli(dhuhrFall.prayerEpochMs).atZone(newYork.zoneId)
        // After 2 AM EST resumes (-05:00)
        assertEquals(-5 * 3600, dhuhrZdtFall.offset.totalSeconds)
    }

    @Test
    fun `system boot timezone and package update receivers reschedule from offline snapshot`() {
        val now = ZonedDateTime.of(2026, 11, 29, 1, 0, 0, 0, chennai.zoneId).toInstant()
        val prefs = UserPreferences(
            location = chennai,
            calculationMethod = CalculationMethod.KARACHI,
            asrSchool = AsrSchool.HANAFI,
            notificationsEnabled = true,
            selectedAdhanSound = AdhanSound.NASSER_AL_QATAMI
        )
        NotificationStateStore.savePreferencesSnapshot(app, prefs)
        val vBefore = NotificationStateStore.currentScheduleVersion(app)

        val systemReceiver = PrayerSystemEventsReceiver()
        systemReceiver.onReceive(app, Intent(Intent.ACTION_BOOT_COMPLETED))
        val vAfterBoot = NotificationStateStore.currentScheduleVersion(app)
        assertTrue("Boot receiver must advance schedule version", vAfterBoot > vBefore)

        systemReceiver.onReceive(app, Intent(Intent.ACTION_TIMEZONE_CHANGED))
        val vAfterTz = NotificationStateStore.currentScheduleVersion(app)
        assertTrue("Timezone receiver must advance schedule version", vAfterTz > vAfterBoot)

        systemReceiver.onReceive(app, Intent(Intent.ACTION_MY_PACKAGE_REPLACED))
        val vAfterUpdate = NotificationStateStore.currentScheduleVersion(app)
        assertTrue("Package replaced receiver must advance schedule version", vAfterUpdate > vAfterTz)
        assertTrue(NotificationStateStore.loadSnapshot(app).scheduledAlerts.isNotEmpty())
    }

    @Test
    fun `respects Android DND and device silent ringer mode`() {
        val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val audioManager = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager

        notifManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
        assertEquals(
            AudioAllowanceReason.ALLOWED,
            AdhanSoundHelper.evaluateAudioAllowance(app, respectDndAndSilent = true).reason
        )

        audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
        val silentCheck = AdhanSoundHelper.evaluateAudioAllowance(app, respectDndAndSilent = true)
        assertFalse(silentCheck.canPlayFullAdhan)
        assertFalse(silentCheck.canPlayShortSound)
        assertEquals(AudioAllowanceReason.RINGER_SILENT, silentCheck.reason)

        audioManager.ringerMode = AudioManager.RINGER_MODE_VIBRATE
        val vibrateCheck = AdhanSoundHelper.evaluateAudioAllowance(app, respectDndAndSilent = true)
        assertFalse(vibrateCheck.canPlayFullAdhan)
        assertEquals(AudioAllowanceReason.RINGER_VIBRATE, vibrateCheck.reason)

        audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
        notifManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS)
        val dndCheck = AdhanSoundHelper.evaluateAudioAllowance(app, respectDndAndSilent = true)
        assertFalse(dndCheck.canPlayFullAdhan)
        assertEquals(AudioAllowanceReason.DND_ACTIVE, dndCheck.reason)
    }

    @Test
    fun `notification copy includes prayer name, prayer time, and remaining time`() {
        val nowMs = 1_700_000_000_000L
        val prayerMs = nowMs + Duration.ofMinutes(15).toMillis()
        val preCopy = PrayerNotificationCopyBuilder.buildCopy(
            prayerName = "Asr",
            formattedPrayerTime = "3:45 PM",
            prayerEpochMs = prayerMs,
            nowEpochMs = nowMs,
            isPrePrayer = true,
            nextPrayerName = "Maghrib",
            nextPrayerEpochMs = prayerMs + Duration.ofHours(2).toMillis(),
            cityLabel = "Chennai, India"
        )
        assertTrue(preCopy.title.contains("Asr"))
        assertTrue(preCopy.title.contains("3:45 PM"))
        assertTrue(preCopy.title.contains("15 min"))
        assertTrue(preCopy.body.contains("15 min remaining"))
        assertTrue(preCopy.showCountdownChronometer)

        val exactCopy = PrayerNotificationCopyBuilder.buildCopy(
            prayerName = "Maghrib",
            formattedPrayerTime = "5:50 PM",
            prayerEpochMs = nowMs,
            nowEpochMs = nowMs,
            isPrePrayer = false,
            nextPrayerName = "Isha",
            nextPrayerEpochMs = nowMs + Duration.ofMinutes(80).toMillis(),
            cityLabel = "Chennai, India",
            nextPrayerTimeText = "7:10 PM"
        )
        assertTrue(exactCopy.title.contains("Maghrib"))
        assertTrue(exactCopy.title.contains("5:50 PM"))
        assertTrue(exactCopy.body.contains("Next: Isha at 7:10 PM"))
        assertTrue(exactCopy.body.contains("Chennai, India"))
        assertFalse("Main prayer alert must not show outdated countdown", exactCopy.body.contains("in 1h"))
        assertFalse(exactCopy.showCountdownChronometer)
    }
}
