package com.example

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.location.CityGazetteer
import com.example.data.preferences.PreferencesRepository
import com.example.domain.model.AdhanSound
import com.example.domain.model.AsrSchool
import com.example.domain.model.CalculationMethod
import com.example.domain.model.JumuahReminderPreferences
import com.example.domain.model.LocationSource
import com.example.domain.model.PrayerAlertMode
import com.example.domain.model.PrayerName
import com.example.domain.model.UserLocation
import com.example.domain.model.UserPreferences
import com.example.notifications.AdhanPlaybackService
import com.example.notifications.AdhanSoundHelper
import com.example.notifications.DailyReminderReceiver
import com.example.notifications.DailyReminderStateStore
import com.example.notifications.NotificationStateStore
import com.example.notifications.PrayerNotificationReceiver
import com.example.notifications.PrayerNotificationScheduler
import com.example.notifications.PrayerNotificationVisuals
import com.example.notifications.PrayerSystemEventsReceiver
import com.example.notifications.TestNotificationBlockReason
import com.example.notifications.TestNotificationResult
import com.example.notifications.WorshipAlertKind
import com.example.notifications.WorshipReminderReceiver
import com.example.notifications.WorshipReminderStateStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.ShadowPowerManager
import org.robolectric.shadows.util.DataSource
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PrayerNotificationsV41Test {

    private lateinit var app: Application
    private lateinit var scheduler: PrayerNotificationScheduler

    private val kuwait = UserLocation(
        city = "Al Farwaniyah",
        country = "Kuwait",
        countryCode = "KW",
        latitude = 29.2775,
        longitude = 47.9586,
        timeZoneId = "Asia/Kuwait",
        source = LocationSource.MANUAL
    )

    private val keralaKochi = UserLocation(
        city = "Kochi",
        country = "India",
        countryCode = "IN",
        latitude = 9.9312,
        longitude = 76.2673,
        timeZoneId = "Asia/Kolkata",
        source = LocationSource.MANUAL
    )

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        NotificationStateStore.clearAllForTesting(app)
        DailyReminderStateStore.clearAllForTesting(app)
        WorshipReminderStateStore.clearAllForTesting(app)
        AdhanPlaybackService.resetStateForTesting()
        scheduler = PrayerNotificationScheduler(app)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
    }

    @Test
    fun `city gazetteer resolves Kerala and Kuwait cities cleanly for manual selection`() {
        val keralaResults = CityGazetteer.search("Kerala")
        assertTrue("Expected Kerala cities to appear when searching 'Kerala'", keralaResults.any { it.city == "Kochi" })
        assertTrue(keralaResults.all { it.timeZoneId == "Asia/Kolkata" })

        val kuwaitResults = CityGazetteer.search("Kuwait")
        assertTrue(kuwaitResults.any { it.city == "Al Farwaniyah" || it.city == "Kuwait City" })
        assertTrue(kuwaitResults.all { it.timeZoneId == "Asia/Kuwait" })
    }

    @Test
    fun `all notification receivers use monochrome Velicham small icon and prayer name leads prayer titles`() {
        val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // 1. Prayer notification (SILENT posts directly; Short/Full Adhan route via AdhanPlaybackService)
        val prayerReceiver = PrayerNotificationReceiver()
        val prayerIntent = Intent(app, PrayerNotificationReceiver::class.java).apply {
            action = PrayerNotificationReceiver.ACTION_PRAYER_ALERT
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Fajr")
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.FAJR.name)
            putExtra(PrayerNotificationReceiver.EXTRA_CITY_LABEL, kuwait.formattedLabel)
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "5:02 AM")
            putExtra(PrayerNotificationReceiver.EXTRA_NEXT_PRAYER_NAME, "Dhuhr")
            putExtra(PrayerNotificationReceiver.EXTRA_NEXT_PRAYER_TIME_TEXT, "11:44 AM")
            putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, PrayerAlertMode.SILENT.name)
            putExtra(PrayerNotificationReceiver.EXTRA_IS_TEST, true)
            putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, 4201)
        }
        prayerReceiver.onReceive(app, prayerIntent)

        // 2. Daily reflection reminder notification
        val dailyIntent = Intent(app, DailyReminderReceiver::class.java).apply {
            action = DailyReminderReceiver.ACTION_DAILY_REMINDER
            putExtra(DailyReminderReceiver.EXTRA_IS_TEST, true)
            putExtra(DailyReminderReceiver.EXTRA_TARGET_DATE_KEY, "2026-12-04")
        }
        DailyReminderReceiver().onReceive(app, dailyIntent)

        // 3. Worship reminder notification
        val worshipIntent = Intent(app, WorshipReminderReceiver::class.java).apply {
            action = WorshipReminderReceiver.ACTION_WORSHIP_REMINDER
            putExtra(WorshipReminderReceiver.EXTRA_KIND, WorshipAlertKind.MORNING_ADHKAR.name)
            putExtra(WorshipReminderReceiver.EXTRA_IS_TEST, true)
            putExtra(WorshipReminderReceiver.EXTRA_TITLE, "Morning Adhkar")
            putExtra(WorshipReminderReceiver.EXTRA_BODY, "Take a moment for Morning Adhkar.")
            putExtra(WorshipReminderReceiver.EXTRA_NOTIFICATION_ID, 7101)
        }
        WorshipReminderReceiver().onReceive(app, worshipIntent)

        val notifications = shadowOf(notifManager).allNotifications
        assertTrue("Expected at least 3 notifications posted", notifications.size >= 3)
        notifications.forEach { notification ->
            assertEquals(
                "Every VELICHAM notification must use monochrome ic_notif_velicham",
                R.drawable.ic_notif_velicham,
                notification.smallIcon.resId
            )
        }

        val fajrNotif = notifications.first {
            it.extras.getString(Notification.EXTRA_TITLE)?.startsWith("Test · Fajr") == true
        }
        assertNotNull("Prayer notification must carry distinct large icon", fajrNotif.getLargeIcon())
        assertEquals(PrayerNotificationVisuals.themeFor(PrayerName.FAJR).accentColorInt, fajrNotif.color)
    }

    @Test
    fun `permission changes trigger schedule invalidation and update exact alarm state`() {
        val now = ZonedDateTime.of(2026, 12, 3, 9, 0, 0, 0, kuwait.zoneId).toInstant()
        val prefs = UserPreferences(
            location = kuwait,
            calculationMethod = CalculationMethod.KUWAIT,
            asrSchool = AsrSchool.SHAFI,
            notificationsEnabled = true,
            prayerAlertModes = PrayerName.entries.associateWith { PrayerAlertMode.SHORT_ADHAN }
        )

        // Start WITHOUT exact alarm permission
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        scheduler.syncSchedule(prefs, reason = "initial_inexact", forceReschedule = false, now = now)
        val snap1 = NotificationStateStore.loadSnapshot(app)
        assertFalse(snap1.usedExactAlarms)
        val v1 = NotificationStateStore.currentScheduleVersion(app)

        // Grant exact alarm permission -> syncSchedule without forceReschedule MUST reschedule
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        scheduler.syncSchedule(prefs, reason = "exact_granted", forceReschedule = false, now = now)
        val snap2 = NotificationStateStore.loadSnapshot(app)
        assertTrue(snap2.usedExactAlarms)
        val v2 = NotificationStateStore.currentScheduleVersion(app)
        assertNotEquals("Granting exact alarms must advance schedule version", v1, v2)

        // Revoke POST_NOTIFICATIONS -> syncSchedule without forceReschedule MUST detect fingerprint change
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        scheduler.syncSchedule(prefs, reason = "notif_denied", forceReschedule = false, now = now)
        val v3 = NotificationStateStore.currentScheduleVersion(app)
        assertNotEquals("Notification permission change must update schedule version", v2, v3)

        // Re-grant POST_NOTIFICATIONS -> reschedules again
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        scheduler.syncSchedule(prefs, reason = "notif_granted", forceReschedule = false, now = now)
        val v4 = NotificationStateStore.currentScheduleVersion(app)
        assertNotEquals("Re-granting notification permission must advance schedule version", v3, v4)
    }

    @Test
    fun `kuwait to kerala timezone and location change reschedules cleanly, preserves manual location, and prevents duplicates`() {
        val now = ZonedDateTime.of(2026, 12, 3, 6, 0, 0, 0, ZoneId.of("UTC")).toInstant()
        val kuwaitPrefs = UserPreferences(
            location = kuwait,
            calculationMethod = CalculationMethod.KUWAIT,
            asrSchool = AsrSchool.SHAFI,
            notificationsEnabled = true,
            prayerAlertModes = PrayerName.entries.associateWith { PrayerAlertMode.SHORT_ADHAN },
            jumuahReminder = JumuahReminderPreferences(
                enabled = true,
                khutbahHour = 12,
                khutbahMinute = 30,
                minutesBefore = 30
            )
        )

        scheduler.syncSchedule(kuwaitPrefs, reason = "kuwait_initial", forceReschedule = true, now = now)
        val kuwaitSnap = NotificationStateStore.loadSnapshot(app)
        val kuwaitVersion = kuwaitSnap.scheduleVersion
        val kuwaitJumuah = kuwaitSnap.scheduledAlerts.first { it.isJumuahReminder }
        // Friday 2026-12-04 12:00 Asia/Kuwait (UTC+3) = 09:00 UTC
        val expectedKuwaitJumuah = ZonedDateTime.of(2026, 12, 4, 12, 0, 0, 0, ZoneId.of("Asia/Kuwait")).toInstant().toEpochMilli()
        assertEquals(expectedKuwaitJumuah, kuwaitJumuah.triggerEpochMs)

        // Switch manually to Kerala (Kochi, Asia/Kolkata, UTC+5:30)
        val keralaPrefs = kuwaitPrefs.copy(location = keralaKochi)
        scheduler.syncSchedule(keralaPrefs, reason = "manual_city_kerala", forceReschedule = false, now = now)
        val keralaSnap = NotificationStateStore.loadSnapshot(app)
        val keralaVersion = keralaSnap.scheduleVersion
        assertNotEquals("Switching Kuwait -> Kerala must invalidate schedule version", kuwaitVersion, keralaVersion)

        // Verify manually selected location is preserved verbatim in DE snapshot
        val savedSnapshot = NotificationStateStore.loadPreferencesSnapshot(app)
        assertNotNull(savedSnapshot)
        assertEquals("Kochi", savedSnapshot!!.location?.city)
        assertEquals("Asia/Kolkata", savedSnapshot.location?.timeZoneId)
        assertEquals(LocationSource.MANUAL, savedSnapshot.location?.source)

        // Verify Jumu'ah shifted strictly to Asia/Kolkata: Friday 2026-12-04 12:00 IST (UTC+5:30) = 06:30 UTC
        val keralaJumuah = keralaSnap.scheduledAlerts.first { it.isJumuahReminder }
        val expectedKeralaJumuah = ZonedDateTime.of(2026, 12, 4, 12, 0, 0, 0, ZoneId.of("Asia/Kolkata")).toInstant().toEpochMilli()
        assertEquals(expectedKeralaJumuah, keralaJumuah.triggerEpochMs)
        assertNotEquals(kuwaitJumuah.triggerEpochMs, keralaJumuah.triggerEpochMs)

        // Verify stale Kuwait alarm from old schedule version is ignored (no duplicate alert)
        val receiver = PrayerNotificationReceiver()
        val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val staleKuwaitIntent = Intent(app, PrayerNotificationReceiver::class.java).apply {
            action = PrayerNotificationReceiver.ACTION_PRAYER_ALERT
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Dhuhr")
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.DHUHR.name)
            putExtra(PrayerNotificationReceiver.EXTRA_CITY_LABEL, kuwait.formattedLabel)
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "11:44 AM")
            putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, PrayerAlertMode.SHORT_ADHAN.name)
            putExtra(PrayerNotificationReceiver.EXTRA_SCHEDULE_VERSION, kuwaitVersion)
            putExtra(PrayerNotificationReceiver.EXTRA_EVENT_KEY, "stale_kuwait_dhuhr")
            putExtra(PrayerNotificationReceiver.EXTRA_TRIGGER_EPOCH_MS, Instant.now().toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_EPOCH_MS, Instant.now().toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, 4301)
        }
        receiver.onReceive(app, staleKuwaitIntent)
        assertEquals("Stale Kuwait alarm must be dropped after Kerala switch", 0, shadowOf(notifManager).allNotifications.size)
        assertNull("Stale Kuwait alarm must not start AdhanPlaybackService", shadowOf(app).nextStartedService)

        // Verify valid Kerala alarm delivers once via AdhanPlaybackService and blocks duplicate replay
        val validKeralaIntent = Intent(app, PrayerNotificationReceiver::class.java).apply {
            action = PrayerNotificationReceiver.ACTION_PRAYER_ALERT
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Dhuhr")
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.DHUHR.name)
            putExtra(PrayerNotificationReceiver.EXTRA_CITY_LABEL, keralaKochi.formattedLabel)
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "12:15 PM")
            putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, PrayerAlertMode.SHORT_ADHAN.name)
            putExtra(PrayerNotificationReceiver.EXTRA_SCHEDULE_VERSION, keralaVersion)
            putExtra(PrayerNotificationReceiver.EXTRA_EVENT_KEY, "kerala_dhuhr_2026_12_03")
            putExtra(PrayerNotificationReceiver.EXTRA_TRIGGER_EPOCH_MS, Instant.now().toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_EPOCH_MS, Instant.now().toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, 4302)
        }
        receiver.onReceive(app, validKeralaIntent)
        receiver.onReceive(app, validKeralaIntent) // duplicate replay
        val firstStarted = shadowOf(app).nextStartedService
        assertNotNull("Valid Kerala Short Adhan must start AdhanPlaybackService", firstStarted)
        assertNull("Duplicate Kerala alert must be deduplicated", shadowOf(app).nextStartedService)
    }

    @Test
    fun `reboot, locked boot, and manual clock change reschedule alarms and block premature clock skew`() {
        val now = ZonedDateTime.of(2026, 12, 3, 8, 0, 0, 0, keralaKochi.zoneId).toInstant()
        val prefs = UserPreferences(
            location = keralaKochi,
            calculationMethod = CalculationMethod.KARACHI,
            asrSchool = AsrSchool.SHAFI,
            notificationsEnabled = true,
            prayerAlertModes = PrayerName.entries.associateWith { PrayerAlertMode.SHORT_ADHAN },
            jumuahReminder = JumuahReminderPreferences(enabled = true, khutbahHour = 13, khutbahMinute = 0, minutesBefore = 30)
        )
        scheduler.syncSchedule(prefs, reason = "seed", forceReschedule = true, now = now)
        val vBefore = NotificationStateStore.currentScheduleVersion(app)

        val sysReceiver = PrayerSystemEventsReceiver()
        sysReceiver.onReceive(app, Intent(Intent.ACTION_LOCKED_BOOT_COMPLETED))
        val vLockedBoot = NotificationStateStore.currentScheduleVersion(app)
        assertTrue("LOCKED_BOOT_COMPLETED must reschedule from DE storage", vLockedBoot > vBefore)

        sysReceiver.onReceive(app, Intent(Intent.ACTION_BOOT_COMPLETED))
        val vBoot = NotificationStateStore.currentScheduleVersion(app)
        assertTrue("BOOT_COMPLETED must reschedule alarms", vBoot > vLockedBoot)

        sysReceiver.onReceive(app, Intent(Intent.ACTION_TIME_CHANGED))
        val vTimeChanged = NotificationStateStore.currentScheduleVersion(app)
        assertTrue("ACTION_TIME_CHANGED must reschedule alarms", vTimeChanged > vBoot)

        // Verify premature alarm due to backward manual clock change (>90s early) is dropped & rescheduled
        val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val futureTriggerMs = Instant.now().plusSeconds(600).toEpochMilli()
        val prematureIntent = Intent(app, PrayerNotificationReceiver::class.java).apply {
            action = PrayerNotificationReceiver.ACTION_PRAYER_ALERT
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Asr")
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.ASR.name)
            putExtra(PrayerNotificationReceiver.EXTRA_CITY_LABEL, keralaKochi.formattedLabel)
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "3:35 PM")
            putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, PrayerAlertMode.SHORT_ADHAN.name)
            putExtra(PrayerNotificationReceiver.EXTRA_SCHEDULE_VERSION, vTimeChanged)
            putExtra(PrayerNotificationReceiver.EXTRA_EVENT_KEY, "premature_asr_skew")
            putExtra(PrayerNotificationReceiver.EXTRA_TRIGGER_EPOCH_MS, futureTriggerMs)
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_EPOCH_MS, futureTriggerMs)
            putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, 4401)
        }
        PrayerNotificationReceiver().onReceive(app, prematureIntent)
        assertEquals("Premature alarm after backward clock change must not fire", 0, shadowOf(notifManager).allNotifications.size)
    }

    @Test
    fun `screen-locked AdhanPlaybackService starts foreground with public lockscreen visibility, wake lock, monochrome icon, and cleans up on stop`() {
        val audioManager = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
        val adhanResId = AdhanSoundHelper.fullRawResId(AdhanSound.MISHARY_AL_AFASY)
        val uri = Uri.parse("android.resource://${app.packageName}/$adhanResId")
        ShadowMediaPlayer.addMediaInfo(
            DataSource.toDataSource(app, uri),
            ShadowMediaPlayer.MediaInfo(120_000, 0)
        )
        ShadowMediaPlayer.setCreateListener { _, shadow ->
            shadow.setState(ShadowMediaPlayer.State.IDLE)
        }

        val controller = Robolectric.buildService(AdhanPlaybackService::class.java).create()
        val service = controller.get()

        val startIntent = Intent(app, AdhanPlaybackService::class.java).apply {
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Maghrib")
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.MAGHRIB.name)
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "6:08 PM")
            putExtra(PrayerNotificationReceiver.EXTRA_CITY_LABEL, keralaKochi.formattedLabel)
            putExtra(PrayerNotificationReceiver.EXTRA_NEXT_PRAYER_NAME, "Isha")
            putExtra(PrayerNotificationReceiver.EXTRA_NEXT_PRAYER_TIME_TEXT, "7:22 PM")
            putExtra(PrayerNotificationReceiver.EXTRA_ADHAN_SOUND_ID, AdhanSound.MISHARY_AL_AFASY.id)
            putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, 4501)
        }
        service.onStartCommand(startIntent, 0, 1)

        val shadowService = shadowOf(service)
        val fgNotification = shadowService.lastForegroundNotification
        assertNotNull("AdhanPlaybackService must enter foreground for locked-screen reliability", fgNotification)
        assertEquals(R.drawable.ic_notif_velicham, fgNotification!!.smallIcon.resId)
        assertNotNull("Foreground Adhan notification should include prayer large icon", fgNotification.getLargeIcon())
        assertEquals(Notification.VISIBILITY_PUBLIC, fgNotification.visibility)
        val title = fgNotification.extras.getString(Notification.EXTRA_TITLE).orEmpty()
        assertTrue("Prayer name must lead foreground Adhan title (was '$title')", title.startsWith("Maghrib"))
        assertTrue("Foreground notification must expose Stop action", (fgNotification.actions?.size ?: 0) >= 1)

        // Verify partial wake lock was acquired and released when stopping Adhan
        val latestWakeLock = ShadowPowerManager.getLatestWakeLock()
        assertNotNull("AdhanPlaybackService must acquire a partial wake lock for screen-off playback", latestWakeLock)
        assertTrue("Wake lock should be held while Adhan is playing", latestWakeLock!!.isHeld)

        val stopIntent = Intent(app, AdhanPlaybackService::class.java).apply {
            action = AdhanPlaybackService.ACTION_STOP_ADHAN
        }
        service.onStartCommand(stopIntent, 0, 2)
        assertFalse("Wake lock must be released when Adhan stops", latestWakeLock.isHeld)
        assertTrue("Service should stop itself after ACTION_STOP_ADHAN", shadowService.isStoppedBySelf)
    }

    @Test
    fun `jumuah reminder defaults to off, persists edits, cancels when disabled, and leaves Friday Dhuhr independent`() = runBlocking {
        // 1. Default OFF in both model and DataStore repository
        val defaultModel = UserPreferences()
        assertFalse("Jumu'ah reminder must default to OFF", defaultModel.jumuahReminder.enabled)

        val repo = PreferencesRepository(app)
        val initialStored = repo.preferencesFlow.first()
        assertFalse("Persisted Jumu'ah reminder must default to OFF", initialStored.jumuahReminder.enabled)

        // 2. Enable and customize Khutbah time + lead minutes
        repo.setJumuahReminderEnabled(true)
        repo.setJumuahKhutbahTime(13, 15)
        repo.setJumuahMinutesBefore(45)
        val updated = repo.preferencesFlow.first()
        assertTrue(updated.jumuahReminder.enabled)
        assertEquals(13, updated.jumuahReminder.khutbahHour)
        assertEquals(15, updated.jumuahReminder.khutbahMinute)
        assertEquals(45, updated.jumuahReminder.minutesBefore)

        // 3. Schedule on Friday morning in Kerala with Dhuhr set to OFF:
        // Jumu'ah MUST schedule independently; Friday Dhuhr MUST remain OFF!
        val fridayMorningIst = ZonedDateTime.of(2026, 12, 4, 9, 0, 0, 0, keralaKochi.zoneId)
        assertEquals(DayOfWeek.FRIDAY, fridayMorningIst.dayOfWeek)

        val dhuhrOffPrefs = UserPreferences(
            location = keralaKochi,
            calculationMethod = CalculationMethod.KARACHI,
            asrSchool = AsrSchool.SHAFI,
            notificationsEnabled = true,
            prayerAlertModes = PrayerName.entries.associateWith { prayer ->
                if (prayer == PrayerName.DHUHR) PrayerAlertMode.OFF else PrayerAlertMode.SHORT_ADHAN
            },
            jumuahReminder = JumuahReminderPreferences(
                enabled = true,
                khutbahHour = 13,
                khutbahMinute = 15,
                minutesBefore = 45
            )
        )

        scheduler.syncSchedule(
            preferences = dhuhrOffPrefs,
            reason = "jumuah_enabled_dhuhr_off",
            forceReschedule = true,
            now = fridayMorningIst.toInstant()
        )
        val snapWithJumuah = NotificationStateStore.loadSnapshot(app)
        val jumuahAlerts = snapWithJumuah.scheduledAlerts.filter { it.isJumuahReminder }
        assertEquals("Exactly one upcoming Jumu'ah reminder should be scheduled", 1, jumuahAlerts.size)
        val expectedTrigger = ZonedDateTime.of(2026, 12, 4, 12, 30, 0, 0, keralaKochi.zoneId).toInstant().toEpochMilli()
        assertEquals(expectedTrigger, jumuahAlerts.first().triggerEpochMs)

        // Friday Dhuhr main alert must NOT be scheduled when Dhuhr is OFF
        val fridayDhuhrMain = snapWithJumuah.scheduledAlerts.filter {
            !it.isJumuahReminder && !it.isWuduPrep && !it.isPrePrayer && it.prayer == PrayerName.DHUHR
        }
        assertTrue("Friday Dhuhr must remain controlled by its own setting (OFF)", fridayDhuhrMain.isEmpty())

        // 4. Turn Friday Dhuhr ON while Jumu'ah is ON -> BOTH Friday Dhuhr and Jumu'ah coexist independently
        val bothOnPrefs = dhuhrOffPrefs.copy(
            prayerAlertModes = dhuhrOffPrefs.prayerAlertModes + (PrayerName.DHUHR to PrayerAlertMode.FULL_ADHAN)
        )
        scheduler.syncSchedule(
            preferences = bothOnPrefs,
            reason = "dhuhr_and_jumuah_both_on",
            forceReschedule = false,
            now = fridayMorningIst.toInstant()
        )
        val snapBothOn = NotificationStateStore.loadSnapshot(app)
        assertTrue(snapBothOn.scheduledAlerts.any { it.isJumuahReminder })
        assertTrue(snapBothOn.scheduledAlerts.any { !it.isJumuahReminder && it.prayer == PrayerName.DHUHR })

        // 5. Deliver Jumu'ah notification and verify content, monochrome icon, channel, and deduplication
        val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val jumuahAlert = snapBothOn.scheduledAlerts.first { it.isJumuahReminder }
        val jumuahDeliveryIntent = Intent(app, PrayerNotificationReceiver::class.java).apply {
            action = PrayerNotificationReceiver.ACTION_PRAYER_ALERT
            putExtra(PrayerNotificationReceiver.EXTRA_IS_JUMUAH_REMINDER, true)
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Jumu'ah")
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.DHUHR.name)
            putExtra(PrayerNotificationReceiver.EXTRA_CITY_LABEL, keralaKochi.formattedLabel)
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "1:15 PM")
            putExtra(PrayerNotificationReceiver.EXTRA_LEAD_MINUTES, 45)
            putExtra(PrayerNotificationReceiver.EXTRA_SCHEDULE_VERSION, snapBothOn.scheduleVersion)
            putExtra(PrayerNotificationReceiver.EXTRA_EVENT_KEY, jumuahAlert.eventKey)
            putExtra(PrayerNotificationReceiver.EXTRA_TRIGGER_EPOCH_MS, Instant.now().toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_EPOCH_MS, Instant.now().plusSeconds(2700).toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, 4700)
        }
        val receiver = PrayerNotificationReceiver()
        receiver.onReceive(app, jumuahDeliveryIntent)
        receiver.onReceive(app, jumuahDeliveryIntent) // duplicate blocked

        val posted = shadowOf(notifManager).allNotifications
        assertEquals(1, posted.size)
        val jumuahNotif = posted.first()
        assertEquals(AdhanSoundHelper.CHANNEL_JUMUAH_REMINDER, jumuahNotif.channelId)
        assertEquals(R.drawable.ic_notif_velicham, jumuahNotif.smallIcon.resId)
        assertNotNull(jumuahNotif.getLargeIcon())
        val jTitle = jumuahNotif.extras.getString(Notification.EXTRA_TITLE).orEmpty()
        assertTrue("Jumu'ah notification title must clearly mention Jumu'ah", jTitle.contains("Jumu'ah"))

        // 6. Disable Jumu'ah -> pending alarm is cancelled and removed from scheduled alerts
        val disabledPrefs = bothOnPrefs.copy(jumuahReminder = bothOnPrefs.jumuahReminder.copy(enabled = false))
        scheduler.syncSchedule(
            preferences = disabledPrefs,
            reason = "jumuah_disabled",
            forceReschedule = false,
            now = fridayMorningIst.toInstant()
        )
        val snapDisabled = NotificationStateStore.loadSnapshot(app)
        assertTrue("No Jumu'ah reminder should remain after disabling", snapDisabled.scheduledAlerts.none { it.isJumuahReminder })
        assertTrue("Disabling Jumu'ah must NOT affect Friday Dhuhr alert", snapDisabled.scheduledAlerts.any { !it.isJumuahReminder && it.prayer == PrayerName.DHUHR })
    }

    @Test
    fun `test notification respects all four modes and explains blocked states cleanly`() {
        val prefs = UserPreferences(
            location = keralaKochi,
            calculationMethod = CalculationMethod.KARACHI,
            asrSchool = AsrSchool.SHAFI,
            notificationsEnabled = true,
            prayerAlertModes = mapOf(
                PrayerName.FAJR to PrayerAlertMode.FULL_ADHAN,
                PrayerName.DHUHR to PrayerAlertMode.SHORT_ADHAN,
                PrayerName.ASR to PrayerAlertMode.SILENT,
                PrayerName.MAGHRIB to PrayerAlertMode.OFF,
                PrayerName.ISHA to PrayerAlertMode.SHORT_ADHAN
            ),
            prayerAdhanSounds = mapOf(
                PrayerName.FAJR to AdhanSound.MISHARY_AL_AFASY,
                PrayerName.DHUHR to AdhanSound.NASSER_AL_QATAMI,
                PrayerName.ISHA to AdhanSound.AHMED_AL_IMADI
            )
        )

        // 1. OFF prayer must return Blocked(PRAYER_MODE_OFF) instead of silently overriding mode
        val offResult = scheduler.triggerTestNotification(prefs, prayerOverride = PrayerName.MAGHRIB)
        assertTrue(offResult is TestNotificationResult.Blocked)
        assertEquals(
            TestNotificationBlockReason.PRAYER_MODE_OFF,
            (offResult as TestNotificationResult.Blocked).reason
        )

        // 2. SILENT prayer must launch quietly on CHANNEL_SILENT and clearly label as Test
        val silentResult = scheduler.triggerTestNotification(prefs, prayerOverride = PrayerName.ASR)
        assertTrue(silentResult is TestNotificationResult.Launched)
        assertEquals(PrayerAlertMode.SILENT, (silentResult as TestNotificationResult.Launched).mode)
        val silentBroadcast = shadowOf(app).broadcastIntents.last()
        PrayerNotificationReceiver().onReceive(app, silentBroadcast)
        val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val silentNotif = shadowOf(notifManager).allNotifications.last()
        assertEquals(AdhanSoundHelper.CHANNEL_SILENT, silentNotif.channelId)
        assertEquals(R.drawable.ic_notif_velicham, silentNotif.smallIcon.resId)
        assertNotNull(silentNotif.getLargeIcon())
        assertTrue(
            "Test notification must be clearly labeled as a test",
            silentNotif.extras.getString(Notification.EXTRA_TITLE).orEmpty().startsWith("Test · Asr")
        )

        // 3. SHORT_ADHAN prayer must route to AdhanPlaybackService with its selected reciter
        val shortResult = scheduler.triggerTestNotification(prefs, prayerOverride = PrayerName.DHUHR)
        assertTrue(shortResult is TestNotificationResult.Launched)
        val shortBroadcast = shadowOf(app).broadcastIntents.last()
        PrayerNotificationReceiver().onReceive(app, shortBroadcast)
        val startedDhuhrService = shadowOf(app).nextStartedService
        assertNotNull("SHORT_ADHAN must route through AdhanPlaybackService", startedDhuhrService)
        assertEquals(
            AdhanSound.NASSER_AL_QATAMI.id,
            startedDhuhrService.getStringExtra(PrayerNotificationReceiver.EXTRA_ADHAN_SOUND_ID)
        )
        assertEquals(
            PrayerAlertMode.SHORT_ADHAN.name,
            startedDhuhrService.getStringExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE)
        )

        // 4. Master alerts OFF -> Blocked(MASTER_ALERTS_OFF)
        val masterOffResult = scheduler.triggerTestNotification(
            prefs.copy(notificationsEnabled = false),
            prayerOverride = PrayerName.DHUHR
        )
        assertTrue(masterOffResult is TestNotificationResult.Blocked)
        assertEquals(
            TestNotificationBlockReason.MASTER_ALERTS_OFF,
            (masterOffResult as TestNotificationResult.Blocked).reason
        )

        // 5. Denied POST_NOTIFICATIONS -> Blocked(PERMISSION_DENIED)
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val permDeniedResult = scheduler.triggerTestNotification(prefs, prayerOverride = PrayerName.DHUHR)
        assertTrue(permDeniedResult is TestNotificationResult.Blocked)
        assertEquals(
            TestNotificationBlockReason.PERMISSION_DENIED,
            (permDeniedResult as TestNotificationResult.Blocked).reason
        )
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        // 6. Muted notification channel -> Blocked(CHANNEL_BLOCKED) + channelsHealth reports it
        AdhanSoundHelper.ensureAllChannels(app)
        val playbackChannelId = AdhanSoundHelper.CHANNEL_ADHAN_PLAYBACK
        notifManager.getNotificationChannel(playbackChannelId)?.importance = NotificationManager.IMPORTANCE_NONE
        val mutedResult = scheduler.triggerTestNotification(prefs, prayerOverride = PrayerName.ISHA)
        assertTrue(mutedResult is TestNotificationResult.Blocked)
        val blockedChannel = mutedResult as TestNotificationResult.Blocked
        assertEquals(TestNotificationBlockReason.CHANNEL_BLOCKED, blockedChannel.reason)
        assertEquals(playbackChannelId, blockedChannel.channelId)

        val health = AdhanSoundHelper.inspectPrayerChannelsHealth(app, prefs)
        assertFalse("Muted active channel must flag channelsHealth as unhealthy", health.allActiveChannelsEnabled)
        assertTrue(health.blockedChannelIds.contains(playbackChannelId))
    }

    @Test
    fun `test notifications never alter next scheduled alert or real prayer delivery state`() {
        val now = ZonedDateTime.of(2026, 12, 3, 9, 0, 0, 0, kuwait.zoneId).toInstant()
        val prefs = UserPreferences(
            location = kuwait,
            calculationMethod = CalculationMethod.KUWAIT,
            asrSchool = AsrSchool.SHAFI,
            notificationsEnabled = true,
            prayerAlertModes = PrayerName.entries.associateWith { PrayerAlertMode.SHORT_ADHAN }
        )
        scheduler.syncSchedule(prefs, reason = "baseline", forceReschedule = true, now = now)

        val snapshotBefore = NotificationStateStore.loadSnapshot(app)
        val versionBefore = NotificationStateStore.currentScheduleVersion(app)
        val deliveredBefore = NotificationStateStore.getDeliveredEventKeys(app)

        val receiver = PrayerNotificationReceiver()
        PrayerName.entries.forEach { prayer ->
            val res = scheduler.triggerTestNotification(prefs, prayerOverride = prayer)
            assertTrue(res is TestNotificationResult.Launched)
            receiver.onReceive(app, shadowOf(app).broadcastIntents.last())
        }

        val snapshotAfter = NotificationStateStore.loadSnapshot(app)
        val versionAfter = NotificationStateStore.currentScheduleVersion(app)
        val deliveredAfter = NotificationStateStore.getDeliveredEventKeys(app)

        assertEquals("Test notifications must not alter schedule version", versionBefore, versionAfter)
        assertEquals("Test notifications must not alter scheduled alerts", snapshotBefore.scheduledAlerts, snapshotAfter.scheduledAlerts)
        assertEquals("Test notifications must not pollute delivered real-prayer keys", deliveredBefore, deliveredAfter)
    }

    @Test
    fun `real prayer takes immediate priority over running test audio and test never interrupts live real prayer`() {
        val audioManager = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
        AdhanSound.entries.forEach { sound ->
            val uri = Uri.parse("android.resource://${app.packageName}/${AdhanSoundHelper.fullRawResId(sound)}")
            ShadowMediaPlayer.addMediaInfo(
                DataSource.toDataSource(app, uri),
                ShadowMediaPlayer.MediaInfo(120_000, 0)
            )
        }
        ShadowMediaPlayer.setCreateListener { _, shadow ->
            shadow.setState(ShadowMediaPlayer.State.IDLE)
        }

        val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val prefs = UserPreferences(
            location = keralaKochi,
            calculationMethod = CalculationMethod.KARACHI,
            asrSchool = AsrSchool.SHAFI,
            notificationsEnabled = true,
            prayerAlertModes = PrayerName.entries.associateWith { PrayerAlertMode.FULL_ADHAN }
        )
        scheduler.syncSchedule(
            prefs,
            reason = "priority_test",
            forceReschedule = true,
            now = ZonedDateTime.of(2026, 12, 3, 9, 0, 0, 0, keralaKochi.zoneId).toInstant()
        )
        val version = NotificationStateStore.currentScheduleVersion(app)

        // 1. Start a test Adhan via AdhanPlaybackService AND post a test notification
        val serviceController = Robolectric.buildService(AdhanPlaybackService::class.java).create()
        val service = serviceController.get()
        val testServiceIntent = Intent(app, AdhanPlaybackService::class.java).apply {
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Fajr")
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.FAJR.name)
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "5:10 AM")
            putExtra(PrayerNotificationReceiver.EXTRA_CITY_LABEL, keralaKochi.formattedLabel)
            putExtra(PrayerNotificationReceiver.EXTRA_ADHAN_SOUND_ID, AdhanSound.MISHARY_AL_AFASY.id)
            putExtra(PrayerNotificationReceiver.EXTRA_IS_TEST, true)
            putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, PrayerNotificationScheduler.TEST_NOTIFICATION_ID_BASE)
        }
        service.onStartCommand(testServiceIntent, 0, 1)
        assertTrue("Test audio should be active", AdhanPlaybackService.isTestPlaying())
        assertFalse("Real prayer audio should not be active yet", AdhanPlaybackService.isRealPrayerPlaying())

        // Also post a non-FGS test notification (Silent reminder)
        val silentTestIntent = Intent(app, PrayerNotificationReceiver::class.java).apply {
            action = PrayerNotificationReceiver.ACTION_PRAYER_ALERT
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Asr")
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.ASR.name)
            putExtra(PrayerNotificationReceiver.EXTRA_CITY_LABEL, keralaKochi.formattedLabel)
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "3:30 PM")
            putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, PrayerAlertMode.SILENT.name)
            putExtra(PrayerNotificationReceiver.EXTRA_IS_TEST, true)
            putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, PrayerNotificationScheduler.TEST_NOTIFICATION_ID_BASE + PrayerName.ASR.ordinal)
        }
        PrayerNotificationReceiver().onReceive(app, silentTestIntent)
        assertTrue(shadowOf(notifManager).allNotifications.isNotEmpty())

        // 2. Real prayer arrives while test is active -> test notification dismissed & real prayer starts!
        val realPrayerIntent = Intent(app, PrayerNotificationReceiver::class.java).apply {
            action = PrayerNotificationReceiver.ACTION_PRAYER_ALERT
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Dhuhr")
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.DHUHR.name)
            putExtra(PrayerNotificationReceiver.EXTRA_CITY_LABEL, keralaKochi.formattedLabel)
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "12:15 PM")
            putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, PrayerAlertMode.FULL_ADHAN.name)
            putExtra(PrayerNotificationReceiver.EXTRA_SCHEDULE_VERSION, version)
            putExtra(PrayerNotificationReceiver.EXTRA_EVENT_KEY, "real_dhuhr_priority_test")
            putExtra(PrayerNotificationReceiver.EXTRA_TRIGGER_EPOCH_MS, Instant.now().toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_EPOCH_MS, Instant.now().toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, 4801)
        }
        PrayerNotificationReceiver().onReceive(app, realPrayerIntent)

        // All test notifications must have been cleared by real prayer arrival
        val remainingTestNotifs = shadowOf(notifManager).allNotifications.filter {
            it.extras.getString(Notification.EXTRA_TITLE).orEmpty().startsWith("Test ·")
        }
        assertTrue("Real prayer arrival must dismiss active test notifications", remainingTestNotifs.isEmpty())

        // Deliver the real AdhanPlaybackService start intent -> preempts test playback cleanly
        val realServiceIntent = Intent(app, AdhanPlaybackService::class.java).apply {
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Dhuhr")
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.DHUHR.name)
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "12:15 PM")
            putExtra(PrayerNotificationReceiver.EXTRA_CITY_LABEL, keralaKochi.formattedLabel)
            putExtra(PrayerNotificationReceiver.EXTRA_ADHAN_SOUND_ID, AdhanSound.NASSER_AL_QATAMI.id)
            putExtra(PrayerNotificationReceiver.EXTRA_IS_TEST, false)
            putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, 4801)
        }
        service.onStartCommand(realServiceIntent, 0, 2)
        assertTrue("Real prayer playback must now be active", AdhanPlaybackService.isRealPrayerPlaying())
        assertFalse("Test playback must no longer be active", AdhanPlaybackService.isTestPlaying())

        // 3. Tapping "Test notification" while real prayer is playing must be blocked & leave real prayer untouched
        val blockedDuringReal = scheduler.triggerTestNotification(prefs, prayerOverride = PrayerName.FAJR)
        assertTrue(blockedDuringReal is TestNotificationResult.Blocked)
        assertEquals(
            TestNotificationBlockReason.REAL_PRAYER_PLAYING,
            (blockedDuringReal as TestNotificationResult.Blocked).reason
        )
        // Even a direct test start intent to AdhanPlaybackService must be ignored while real prayer plays
        service.onStartCommand(testServiceIntent, 0, 3)
        assertTrue("Real prayer must remain active and uninterrupted", AdhanPlaybackService.isRealPrayerPlaying())
        assertEquals(PrayerName.DHUHR, AdhanPlaybackService.activePlayback.value?.prayer)

        // Cleanup
        service.onStartCommand(
            Intent(app, AdhanPlaybackService::class.java).apply { action = AdhanPlaybackService.ACTION_STOP_ADHAN },
            0,
            4
        )
        assertFalse(AdhanPlaybackService.isRealPrayerPlaying())
    }

    @Test
    fun `kuwait to kerala GPS location change recalculates timezone and offline schedule without duplicates`() {
        val now = ZonedDateTime.of(2026, 12, 3, 6, 0, 0, 0, ZoneId.of("UTC")).toInstant()
        val kuwaitGps = kuwait.copy(source = LocationSource.GPS)
        val keralaGps = keralaKochi.copy(source = LocationSource.GPS)

        val gpsKuwaitPrefs = UserPreferences(
            location = kuwaitGps,
            calculationMethod = CalculationMethod.KUWAIT,
            asrSchool = AsrSchool.SHAFI,
            notificationsEnabled = true,
            prayerAlertModes = PrayerName.entries.associateWith { PrayerAlertMode.SHORT_ADHAN }
        )
        scheduler.syncSchedule(gpsKuwaitPrefs, reason = "gps_kuwait", forceReschedule = true, now = now)
        val kuwaitSnap = NotificationStateStore.loadSnapshot(app)
        assertEquals("Asia/Kuwait", NotificationStateStore.loadPreferencesSnapshot(app)?.location?.timeZoneId)

        val gpsKeralaPrefs = gpsKuwaitPrefs.copy(
            location = keralaGps,
            calculationMethod = CalculationMethod.KARACHI
        )
        scheduler.syncSchedule(gpsKeralaPrefs, reason = "gps_kerala", forceReschedule = false, now = now)
        val keralaSnap = NotificationStateStore.loadSnapshot(app)
        assertEquals("Asia/Kolkata", NotificationStateStore.loadPreferencesSnapshot(app)?.location?.timeZoneId)
        assertNotEquals(kuwaitSnap.scheduleVersion, keralaSnap.scheduleVersion)
        assertTrue("Offline Kerala snapshot should have upcoming alerts queued", keralaSnap.scheduledAlerts.isNotEmpty())
        assertEquals(
            "All scheduled event keys must be unique (no duplicates)",
            keralaSnap.scheduledAlerts.size,
            keralaSnap.scheduledAlerts.map { it.eventKey }.toSet().size
        )
    }
}
