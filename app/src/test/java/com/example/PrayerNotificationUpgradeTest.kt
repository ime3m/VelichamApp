package com.example

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.PreferencesRepository
import com.example.domain.model.AdhanSound
import com.example.domain.model.AsrSchool
import com.example.domain.model.CalculationMethod
import com.example.domain.model.LocationSource
import com.example.domain.model.PrayerAlertMode
import com.example.domain.model.PrayerName
import com.example.domain.model.UserLocation
import com.example.domain.model.UserPreferences
import com.example.notifications.AdhanPlaybackService
import com.example.notifications.AdhanSoundHelper
import com.example.notifications.NotificationStateStore
import com.example.notifications.PrayerNotificationReceiver
import com.example.notifications.PrayerNotificationScheduler
import com.example.notifications.PrayerNotificationVisuals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.util.DataSource
import java.time.Instant
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PrayerNotificationUpgradeTest {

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

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        NotificationStateStore.clearAllForTesting(app)
        AdhanPlaybackService.resetStateForTesting()
        scheduler = PrayerNotificationScheduler(app)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val audioManager = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
        val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notifManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        AdhanSoundHelper.ensureAllChannels(app)
        AdhanSound.entries.forEach { sound ->
            val fullUri = Uri.parse("android.resource://${app.packageName}/${AdhanSoundHelper.fullRawResId(sound)}")
            val shortUri = Uri.parse("android.resource://${app.packageName}/${AdhanSoundHelper.shortRawResId(sound)}")
            ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(app, fullUri), ShadowMediaPlayer.MediaInfo(120_000, 0))
            ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(app, shortUri), ShadowMediaPlayer.MediaInfo(18_000, 0))
        }
    }

    @After
    fun tearDown() {
        AdhanPlaybackService.resetStateForTesting()
    }

    @Test
    fun `all five prayers have unique Islamic vector illustrations, accent colors, and monochrome small icon`() {
        assertNotNull(
            "Monochrome Velicham small icon must resolve",
            ContextCompat.getDrawable(app, PrayerNotificationVisuals.SMALL_ICON_RES_ID)
        )
        assertEquals(R.drawable.ic_notif_velicham, PrayerNotificationVisuals.SMALL_ICON_RES_ID)

        val themes = PrayerName.entries.map { PrayerNotificationVisuals.themeFor(it) }
        assertEquals("Each prayer must have a unique illustration drawable", 5, themes.map { it.illustrationResId }.toSet().size)
        assertEquals("Each prayer must have a unique accent color", 5, themes.map { it.accentColorInt }.toSet().size)

        PrayerName.entries.forEach { prayer ->
            val theme = PrayerNotificationVisuals.themeFor(prayer)
            assertNotNull("Drawable must load for $prayer", ContextCompat.getDrawable(app, theme.illustrationResId))

            val largeIcon = PrayerNotificationVisuals.renderLargeIconBitmap(app, prayer)
            assertNotNull("Large icon bitmap must render for $prayer", largeIcon)
            assertTrue(largeIcon!!.width >= 64 && largeIcon.height >= 64)

            val expandedBanner = PrayerNotificationVisuals.renderExpandedBannerBitmap(app, prayer, "5:12 AM")
            assertNotNull("Expanded BigPictureStyle banner must render for $prayer", expandedBanner)
            assertTrue(expandedBanner!!.width > expandedBanner.height)
        }
    }

    @Test
    fun `per-prayer Adhan sound selection persists across DataStore and offline snapshot and defaults Fajr to Fajr wording`() = runBlocking {
        // Default Fajr uses Fajr-wording Adhan even when global sound is a standard recording
        val defaultWithQatami = UserPreferences(selectedAdhanSound = AdhanSound.NASSER_AL_QATAMI)
        assertTrue(defaultWithQatami.adhanSoundFor(PrayerName.FAJR).supportsFajrWording)
        assertEquals(AdhanSound.MISHARY_AL_AFASY, defaultWithQatami.adhanSoundFor(PrayerName.FAJR))
        assertEquals(AdhanSound.NASSER_AL_QATAMI, defaultWithQatami.adhanSoundFor(PrayerName.DHUHR))

        // Persist independent Adhan sounds per prayer in DataStore
        val repo = PreferencesRepository(app)
        repo.setPrayerAdhanSound(PrayerName.FAJR, AdhanSound.MISHARY_AL_AFASY)
        repo.setPrayerAdhanSound(PrayerName.DHUHR, AdhanSound.NASSER_AL_QATAMI)
        repo.setPrayerAdhanSound(PrayerName.ASR, AdhanSound.AHMED_AL_IMADI)
        repo.setPrayerAdhanSound(PrayerName.MAGHRIB, AdhanSound.MAJED_AL_HAMATHANI)
        repo.setPrayerAdhanSound(PrayerName.ISHA, AdhanSound.NASSER_AL_QATAMI)

        val persisted = repo.preferencesFlow.first()
        assertEquals(AdhanSound.MISHARY_AL_AFASY, persisted.adhanSoundFor(PrayerName.FAJR))
        assertEquals(AdhanSound.NASSER_AL_QATAMI, persisted.adhanSoundFor(PrayerName.DHUHR))
        assertEquals(AdhanSound.AHMED_AL_IMADI, persisted.adhanSoundFor(PrayerName.ASR))
        assertEquals(AdhanSound.MAJED_AL_HAMATHANI, persisted.adhanSoundFor(PrayerName.MAGHRIB))
        assertEquals(AdhanSound.NASSER_AL_QATAMI, persisted.adhanSoundFor(PrayerName.ISHA))
        assertTrue(persisted.hasCustomPerPrayerAdhans())

        // Offline NotificationStateStore snapshot round-trip preserves all 5 per-prayer Adhans
        NotificationStateStore.savePreferencesSnapshot(app, persisted)
        val restored = NotificationStateStore.loadPreferencesSnapshot(app)
        assertNotNull(restored)
        assertEquals(AdhanSound.MISHARY_AL_AFASY, restored!!.adhanSoundFor(PrayerName.FAJR))
        assertEquals(AdhanSound.NASSER_AL_QATAMI, restored.adhanSoundFor(PrayerName.DHUHR))
        assertEquals(AdhanSound.AHMED_AL_IMADI, restored.adhanSoundFor(PrayerName.ASR))
        assertEquals(AdhanSound.MAJED_AL_HAMATHANI, restored.adhanSoundFor(PrayerName.MAGHRIB))
        assertEquals(AdhanSound.NASSER_AL_QATAMI, restored.adhanSoundFor(PrayerName.ISHA))
    }

    @Test
    fun `changing a single prayer Adhan invalidates schedule version and routes notification to that prayer's sound channel`() {
        val now = ZonedDateTime.of(2026, 11, 29, 0, 15, 0, 0, kuwait.zoneId).toInstant()
        val initialPrefs = UserPreferences(
            location = kuwait,
            calculationMethod = CalculationMethod.KUWAIT,
            asrSchool = AsrSchool.SHAFI,
            notificationsEnabled = true,
            prayerAlertModes = PrayerName.entries.associateWith { PrayerAlertMode.SHORT_ADHAN },
            prayerAdhanSounds = mapOf(
                PrayerName.FAJR to AdhanSound.MISHARY_AL_AFASY,
                PrayerName.DHUHR to AdhanSound.NASSER_AL_QATAMI,
                PrayerName.ASR to AdhanSound.AHMED_AL_IMADI,
                PrayerName.MAGHRIB to AdhanSound.MAJED_AL_HAMATHANI,
                PrayerName.ISHA to AdhanSound.MISHARY_AL_AFASY
            )
        )
        scheduler.syncSchedule(initialPrefs, reason = "initial", forceReschedule = true, now = now)
        val v1 = NotificationStateStore.currentScheduleVersion(app)

        // Change ONLY Maghrib's Adhan sound -> fingerprint changes -> version increments
        val updatedPrefs = initialPrefs.copy(
            prayerAdhanSounds = initialPrefs.prayerAdhanSounds + (PrayerName.MAGHRIB to AdhanSound.NASSER_AL_QATAMI)
        )
        scheduler.syncSchedule(updatedPrefs, reason = "maghrib_adhan_updated", forceReschedule = false, now = now)
        val v2 = NotificationStateStore.currentScheduleVersion(app)
        assertNotEquals("Per-prayer Adhan change must advance schedule version", v1, v2)

        // Deliver Maghrib and Asr alerts and verify each routes to its own Adhan channel, icon, and accent color
        val receiver = PrayerNotificationReceiver()
        val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val asrIntent = Intent(app, PrayerNotificationReceiver::class.java).apply {
            action = PrayerNotificationReceiver.ACTION_PRAYER_ALERT
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Asr")
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.ASR.name)
            putExtra(PrayerNotificationReceiver.EXTRA_CITY_LABEL, kuwait.formattedLabel)
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "2:30 PM")
            putExtra(PrayerNotificationReceiver.EXTRA_NEXT_PRAYER_NAME, "Maghrib")
            putExtra(PrayerNotificationReceiver.EXTRA_NEXT_PRAYER_TIME_TEXT, "4:49 PM")
            putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, PrayerAlertMode.SHORT_ADHAN.name)
            putExtra(PrayerNotificationReceiver.EXTRA_SCHEDULE_VERSION, v2)
            putExtra(PrayerNotificationReceiver.EXTRA_EVENT_KEY, "2026-11-29_ASR_MAIN_SHORT_ADHAN")
            putExtra(PrayerNotificationReceiver.EXTRA_TRIGGER_EPOCH_MS, Instant.now().toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_EPOCH_MS, Instant.now().toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, 4002)
        }
        receiver.onReceive(app, asrIntent)

        val maghribIntent = Intent(app, PrayerNotificationReceiver::class.java).apply {
            action = PrayerNotificationReceiver.ACTION_PRAYER_ALERT
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Maghrib")
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.MAGHRIB.name)
            putExtra(PrayerNotificationReceiver.EXTRA_CITY_LABEL, kuwait.formattedLabel)
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "4:49 PM")
            putExtra(PrayerNotificationReceiver.EXTRA_NEXT_PRAYER_NAME, "Isha")
            putExtra(PrayerNotificationReceiver.EXTRA_NEXT_PRAYER_TIME_TEXT, "6:19 PM")
            putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, PrayerAlertMode.SHORT_ADHAN.name)
            putExtra(PrayerNotificationReceiver.EXTRA_SCHEDULE_VERSION, v2)
            putExtra(PrayerNotificationReceiver.EXTRA_EVENT_KEY, "2026-11-29_MAGHRIB_MAIN_SHORT_ADHAN")
            putExtra(PrayerNotificationReceiver.EXTRA_TRIGGER_EPOCH_MS, Instant.now().toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_EPOCH_MS, Instant.now().toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, 4003)
        }
        receiver.onReceive(app, maghribIntent)

        val asrServiceIntent = shadowOf(app).nextStartedService
        assertNotNull("Asr Short Adhan must route through AdhanPlaybackService", asrServiceIntent)
        assertEquals(
            AdhanSound.AHMED_AL_IMADI.id,
            asrServiceIntent.getStringExtra(PrayerNotificationReceiver.EXTRA_ADHAN_SOUND_ID)
        )
        assertEquals(
            PrayerAlertMode.SHORT_ADHAN.name,
            asrServiceIntent.getStringExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE)
        )

        val maghribServiceIntent = shadowOf(app).nextStartedService
        assertNotNull("Maghrib Short Adhan must route through AdhanPlaybackService", maghribServiceIntent)
        assertEquals(
            AdhanSound.NASSER_AL_QATAMI.id,
            maghribServiceIntent.getStringExtra(PrayerNotificationReceiver.EXTRA_ADHAN_SOUND_ID)
        )
        assertEquals(
            PrayerAlertMode.SHORT_ADHAN.name,
            maghribServiceIntent.getStringExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE)
        )

        // Drive AdhanPlaybackService for Asr and Maghrib to verify foreground notification visuals and copy
        val service = org.robolectric.Robolectric.buildService(com.example.notifications.AdhanPlaybackService::class.java).create().get()
        service.onStartCommand(asrServiceIntent, 0, 1)
        val asrNotif = shadowOf(service).lastForegroundNotification
        assertNotNull(asrNotif)
        assertEquals(AdhanSoundHelper.CHANNEL_ADHAN_PLAYBACK, asrNotif.channelId)
        assertEquals(R.drawable.ic_notif_velicham, asrNotif.smallIcon.resId)
        assertNotNull(asrNotif.getLargeIcon())
        assertEquals(PrayerNotificationVisuals.themeFor(PrayerName.ASR).accentColorInt, asrNotif.color)

        service.onStartCommand(maghribServiceIntent, 0, 2)
        val maghribNotif = shadowOf(service).lastForegroundNotification
        assertNotNull(maghribNotif)
        assertEquals(AdhanSoundHelper.CHANNEL_ADHAN_PLAYBACK, maghribNotif.channelId)
        assertEquals(R.drawable.ic_notif_velicham, maghribNotif.smallIcon.resId)
        assertNotNull(maghribNotif.getLargeIcon())
        assertEquals(PrayerNotificationVisuals.themeFor(PrayerName.MAGHRIB).accentColorInt, maghribNotif.color)

        // Verify clean title, next prayer time, location, and no outdated countdowns
        val maghribTitle = maghribNotif.extras.getString(Notification.EXTRA_TITLE).orEmpty()
        val maghribText = maghribNotif.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        assertEquals("Maghrib · 4:49 PM", maghribTitle)
        assertTrue(maghribTitle.startsWith("Maghrib"))
        assertTrue(maghribText.contains("Next: Isha at 6:19 PM"))
        assertTrue(maghribText.contains("Al Farwaniyah, Kuwait"))
        assertFalse(maghribText.contains("0m remaining"))

        com.example.notifications.AdhanPlaybackService.resetStateForTesting()
    }

    @Test
    fun `per-prayer test notifications trigger cleanly for all five prayers with distinct IDs and themes`() {
        val prefs = UserPreferences(
            location = kuwait,
            calculationMethod = CalculationMethod.KUWAIT,
            asrSchool = AsrSchool.SHAFI,
            notificationsEnabled = true,
            prayerAlertModes = PrayerName.entries.associateWith { PrayerAlertMode.SHORT_ADHAN },
            prayerAdhanSounds = mapOf(
                PrayerName.FAJR to AdhanSound.MISHARY_AL_AFASY,
                PrayerName.DHUHR to AdhanSound.NASSER_AL_QATAMI,
                PrayerName.ASR to AdhanSound.AHMED_AL_IMADI,
                PrayerName.MAGHRIB to AdhanSound.MAJED_AL_HAMATHANI,
                PrayerName.ISHA to AdhanSound.MISHARY_AL_AFASY
            )
        )

        val receiver = PrayerNotificationReceiver()
        val service = Robolectric.buildService(AdhanPlaybackService::class.java).create().get()
        val deliveredNotifs = mutableListOf<Notification>()
        val deliveredNotifIds = mutableSetOf<Int>()

        PrayerName.entries.forEachIndexed { idx, prayer ->
            scheduler.triggerTestNotification(prefs, prayerOverride = prayer)
            val broadcastIntent = shadowOf(app).broadcastIntents.last()
            assertEquals(prayer.name, broadcastIntent.getStringExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM))
            assertEquals(prefs.adhanSoundFor(prayer).id, broadcastIntent.getStringExtra(PrayerNotificationReceiver.EXTRA_ADHAN_SOUND_ID))
            assertNotNull(broadcastIntent.getStringExtra(PrayerNotificationReceiver.EXTRA_NEXT_PRAYER_TIME_TEXT))
            deliveredNotifIds += broadcastIntent.getIntExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, -1)
            receiver.onReceive(app, broadcastIntent)

            val serviceIntent = shadowOf(app).nextStartedService
            assertNotNull("${prayer.displayName} test Adhan must route through AdhanPlaybackService", serviceIntent)
            service.onStartCommand(serviceIntent, 0, idx + 1)
            val fgNotif = shadowOf(service).lastForegroundNotification
            assertNotNull("${prayer.displayName} foreground notification must be posted", fgNotif)
            deliveredNotifs += fgNotif
        }

        assertEquals("All 5 per-prayer test intents must use distinct notification IDs", 5, deliveredNotifIds.size)
        val colors = deliveredNotifs.map { it.color }.toSet()
        assertEquals("All 5 delivered notifications should have distinct accent colors", 5, colors.size)
        assertTrue(deliveredNotifs.all { it.smallIcon.resId == R.drawable.ic_notif_velicham })
        assertTrue(deliveredNotifs.all { it.getLargeIcon() != null })
    }
}
