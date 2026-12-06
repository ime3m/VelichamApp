package com.example

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.data.quran.QuranRepository
import com.example.data.reminders.DailyReminderRepository
import com.example.domain.model.DailyReminderPreferences
import com.example.domain.model.ReminderCategory
import com.example.localization.AppLocaleManager
import com.example.notifications.DailyReminderReceiver
import com.example.notifications.DailyReminderScheduler
import com.example.notifications.DailyReminderStateStore
import com.example.notifications.PrayerSystemEventsReceiver
import com.example.ui.navigation.VelichamRoutes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DailyReminderTest {

    private lateinit var app: Application
    private lateinit var repository: DailyReminderRepository
    private lateinit var scheduler: DailyReminderScheduler

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        DailyReminderStateStore.clearAllForTesting(app)
        AppLocaleManager.clearForTesting(app)
        repository = DailyReminderRepository(app)
        scheduler = DailyReminderScheduler(app)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @Test
    fun `offline seed contains authentic quran verses matching local uthmani db plus verified hadith and duas`() = runTest {
        repository.ensureOfflineSeeded()
        val reminders = repository.observeReminders().first()

        assertTrue("Expected at least 30 authentic offline reminders", reminders.size >= 30)
        assertTrue(reminders.any { it.category == ReminderCategory.QURAN_VERSE })
        assertTrue(reminders.any { it.category == ReminderCategory.HADITH })
        assertTrue(reminders.any { it.category == ReminderCategory.DAILY_DUA })

        // Verify all entries have complete non-blank Arabic, English, Malayalam, and source citations
        reminders.forEach { item ->
            assertTrue("Missing Arabic in ${item.id}", item.arabicText.isNotBlank())
            assertTrue("Missing English in ${item.id}", item.englishMeaning.isNotBlank())
            assertTrue("Missing Malayalam in ${item.id}", item.malayalamMeaning.isNotBlank())
            assertTrue("Missing citation in ${item.id}", item.sourceReference.isNotBlank())
            assertTrue("Missing sourceDetail in ${item.id}", item.sourceDetail.isNotBlank())
        }

        // Cross-verify every Quran entry against the verified Uthmani Quran database
        val quranRepo = QuranRepository(app)
        quranRepo.ensureArabicQuranLoaded()
        reminders.filter { it.surahNumber != null && it.ayahNumber != null }.forEach { item ->
            val dbAyah = quranRepo.getArabicAyah(item.surahNumber!!, item.ayahNumber!!)
            assertNotNull("Ayah ${item.surahNumber}:${item.ayahNumber} missing in DB", dbAyah)
            assertTrue(
                "Arabic text mismatch for ${item.id} (${item.surahNumber}:${item.ayahNumber})",
                dbAyah!!.arabicText.contains(item.arabicText) || item.arabicText == dbAyah.arabicText.trim()
            )
        }
    }

    @Test
    fun `date rotation and bookmarking work fully offline`() = runTest {
        val day1 = LocalDate.of(2026, 11, 30)
        val day2 = LocalDate.of(2026, 12, 1)

        val first = repository.getReminderForDate(day1)
        val second = repository.getReminderForDate(day2)

        assertNotNull(first)
        assertNotNull(second)
        assertFalse("Consecutive days should rotate reflections", first!!.id == second!!.id)

        repository.toggleBookmark(first.id)
        val updated = repository.observeReminders().first().first { it.id == first.id }
        assertTrue(updated.isBookmarked)

        repository.toggleBookmark(first.id)
        val reverted = repository.observeReminders().first().first { it.id == first.id }
        assertFalse(reverted.isBookmarked)
    }

    @Test
    fun `scheduler schedules at preferred time today or tomorrow and cancels when disabled`() {
        val zone = ZoneId.of("Asia/Kolkata")
        val morningNow = ZonedDateTime.of(2026, 11, 30, 6, 0, 0, 0, zone).toInstant()
        val prefs = DailyReminderPreferences(
            enabled = true,
            hour = 8,
            minute = 15,
            showEnglishMeaning = true,
            showMalayalamMeaning = true
        )

        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarm = shadowOf(alarmManager)

        scheduler.syncDailySchedule(prefs, forceReschedule = true, now = morningNow, zone = zone)
        val scheduledToday = ZonedDateTime.of(2026, 11, 30, 8, 15, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(scheduledToday, DailyReminderStateStore.scheduledTriggerEpochMs(app))
        assertEquals(1, shadowAlarm.scheduledAlarms.size)
        assertEquals(scheduledToday, shadowAlarm.scheduledAlarms.first().triggerAtMs)

        // If current time has passed 8:15 AM, schedule rolls to tomorrow 8:15 AM
        val eveningNow = ZonedDateTime.of(2026, 11, 30, 18, 0, 0, 0, zone).toInstant()
        scheduler.syncDailySchedule(prefs, forceReschedule = true, now = eveningNow, zone = zone)
        val scheduledTomorrow = ZonedDateTime.of(2026, 12, 1, 8, 15, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(scheduledTomorrow, DailyReminderStateStore.scheduledTriggerEpochMs(app))
        assertEquals(scheduledTomorrow, shadowAlarm.scheduledAlarms.first().triggerAtMs)

        // Disabling clears alarm
        scheduler.syncDailySchedule(prefs.copy(enabled = false), forceReschedule = true, now = eveningNow, zone = zone)
        assertEquals(0L, DailyReminderStateStore.scheduledTriggerEpochMs(app))
        assertTrue(shadowAlarm.scheduledAlarms.isEmpty())
    }

    @Test
    fun `receiver posts notification honoring translation toggles prevents same-day duplicate and rolls over`() {
        val prefs = DailyReminderPreferences(
            enabled = true,
            hour = 7,
            minute = 30,
            showEnglishMeaning = true,
            showMalayalamMeaning = false
        )
        DailyReminderStateStore.savePreferencesSnapshot(app, prefs)
        val version = DailyReminderStateStore.nextScheduleVersion(app)
        val dateKey = "2026-11-30"
        val expectedReminder = repository.getReminderForDateBlocking(LocalDate.parse(dateKey))!!

        val intent = Intent(app, DailyReminderReceiver::class.java).apply {
            action = DailyReminderReceiver.ACTION_DAILY_REMINDER
            putExtra(DailyReminderReceiver.EXTRA_SCHEDULE_VERSION, version)
            putExtra(DailyReminderReceiver.EXTRA_TARGET_DATE_KEY, dateKey)
            putExtra(DailyReminderReceiver.EXTRA_SHOW_ENGLISH, true)
            putExtra(DailyReminderReceiver.EXTRA_SHOW_MALAYALAM, false)
            putExtra(DailyReminderReceiver.EXTRA_IS_TEST, false)
        }

        val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotif = shadowOf(notifManager)

        DailyReminderReceiver().onReceive(app, intent)

        assertEquals(1, shadowNotif.allNotifications.size)
        val posted = shadowNotif.allNotifications.first()
        val bigText = posted.extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        assertTrue("Notification must include Arabic text", bigText.contains(expectedReminder.arabicText))
        assertTrue("Notification must include English when enabled", bigText.contains(expectedReminder.englishMeaning))
        assertFalse("Notification must omit Malayalam when disabled", bigText.contains(expectedReminder.malayalamMeaning))
        assertTrue("Notification must cite verified source", bigText.contains(expectedReminder.sourceReference))

        val launchIntent = shadowOf(posted.contentIntent).savedIntent
        assertEquals(VelichamRoutes.DAILY_REMINDERS, launchIntent.getStringExtra(DailyReminderReceiver.EXTRA_NAVIGATE_ROUTE))

        // Duplicate delivery for same dateKey must be suppressed
        notifManager.cancelAll()
        DailyReminderReceiver().onReceive(app, intent)
        assertEquals(0, shadowNotif.allNotifications.size)

        // Rollover alarm must be scheduled after delivery
        assertTrue(DailyReminderStateStore.scheduledTriggerEpochMs(app) > 0L)
    }

    @Test
    fun `system reboot and timezone change reschedule daily reminder`() {
        val prefs = DailyReminderPreferences(enabled = true, hour = 6, minute = 45)
        DailyReminderStateStore.savePreferencesSnapshot(app, prefs)

        PrayerSystemEventsReceiver().onReceive(app, Intent(Intent.ACTION_BOOT_COMPLETED))
        val bootScheduledMs = DailyReminderStateStore.scheduledTriggerEpochMs(app)
        assertTrue("Boot receiver must schedule daily reminder", bootScheduledMs > 0L)

        PrayerSystemEventsReceiver().onReceive(app, Intent(Intent.ACTION_TIMEZONE_CHANGED))
        assertTrue("Timezone change must maintain active schedule", DailyReminderStateStore.scheduledTriggerEpochMs(app) > 0L)
    }
}
