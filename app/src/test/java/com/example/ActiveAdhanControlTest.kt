package com.example

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.AdhanSound
import com.example.domain.model.AppLanguage
import com.example.domain.model.AsrSchool
import com.example.domain.model.CalculationMethod
import com.example.domain.model.LocationSource
import com.example.domain.model.PrayerAlertMode
import com.example.domain.model.PrayerName
import com.example.domain.model.UserLocation
import com.example.domain.model.UserPreferences
import com.example.localization.AppLocaleManager
import com.example.localization.ProvideAppLanguage
import com.example.notifications.AdhanPlaybackService
import com.example.notifications.AdhanSoundHelper
import com.example.notifications.NotificationStateStore
import com.example.notifications.PrayerNotificationReceiver
import com.example.notifications.PrayerNotificationScheduler
import com.example.ui.VelichamUiState
import com.example.ui.components.ActiveAdhanPopupOverlay
import com.example.ui.screens.HijriCalendarScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.QiblaScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.quran.QuranScreen
import com.example.ui.theme.VelichamTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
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
import java.time.Instant
import java.time.ZonedDateTime
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class ActiveAdhanControlTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var scheduler: PrayerNotificationScheduler
    private val mediaPlayerCreateCount = AtomicInteger(0)

    private val kochi = UserLocation(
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
        AppLocaleManager.clearForTesting(app)
        AdhanPlaybackService.resetStateForTesting()
        scheduler = PrayerNotificationScheduler(app)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)

        val audioManager = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
        val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notifManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        AdhanSoundHelper.ensureAllChannels(app)

        mediaPlayerCreateCount.set(0)
        AdhanSound.entries.forEach { sound ->
            val fullUri = Uri.parse("android.resource://${app.packageName}/${AdhanSoundHelper.fullRawResId(sound)}")
            val shortUri = Uri.parse("android.resource://${app.packageName}/${AdhanSoundHelper.shortRawResId(sound)}")
            ShadowMediaPlayer.addMediaInfo(
                DataSource.toDataSource(app, fullUri),
                ShadowMediaPlayer.MediaInfo(120_000, 0)
            )
            ShadowMediaPlayer.addMediaInfo(
                DataSource.toDataSource(app, shortUri),
                ShadowMediaPlayer.MediaInfo(18_000, 0)
            )
        }
        ShadowMediaPlayer.setCreateListener { _, shadow ->
            mediaPlayerCreateCount.incrementAndGet()
            shadow.setState(ShadowMediaPlayer.State.IDLE)
        }
    }

    @After
    fun tearDown() {
        AdhanPlaybackService.resetStateForTesting()
        AppLocaleManager.clearForTesting(app)
        NotificationStateStore.clearAllForTesting(app)
    }

    @Test
    fun `app-open flow shows compact pop-up for scheduled Adhan, Keep listening preserves playback, reopening never restarts audio, and Stop Adhan ends immediately`() {
        val serviceController = Robolectric.buildService(AdhanPlaybackService::class.java).create()
        val service = serviceController.get()

        composeTestRule.setContent {
            val activePlayback by AdhanPlaybackService.activePlayback.collectAsState()
            ProvideAppLanguage(AppLanguage.ENGLISH) {
                VelichamTheme {
                    ActiveAdhanPopupOverlay(
                        activePlayback = activePlayback,
                        onStopAdhan = {
                            service.onStartCommand(
                                Intent(app, AdhanPlaybackService::class.java).apply {
                                    action = AdhanPlaybackService.ACTION_STOP_ADHAN
                                },
                                0,
                                99
                            )
                        },
                        onKeepListening = {
                            AdhanPlaybackService.dismissCardForCurrentSession()
                        }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Initially no pop-up is shown
        assertTrue(
            composeTestRule.onAllNodesWithTag("active_adhan_popup_card").fetchSemanticsNodes().isEmpty()
        )

        // Start a scheduled Maghrib Full Adhan via AdhanPlaybackService
        val startIntent = Intent(app, AdhanPlaybackService::class.java).apply {
            action = AdhanPlaybackService.ACTION_PLAY_ADHAN
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Maghrib")
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.MAGHRIB.name)
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "6:14 PM")
            putExtra(PrayerNotificationReceiver.EXTRA_CITY_LABEL, kochi.formattedLabel)
            putExtra(PrayerNotificationReceiver.EXTRA_ADHAN_SOUND_ID, AdhanSound.NASSER_AL_QATAMI.id)
            putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, PrayerAlertMode.FULL_ADHAN.name)
            putExtra(PrayerNotificationReceiver.EXTRA_EVENT_KEY, "2026-12-05_MAGHRIB_FULL")
            putExtra(PrayerNotificationReceiver.EXTRA_IS_TEST, false)
        }
        service.onStartCommand(startIntent, 0, 1)
        composeTestRule.waitForIdle()

        val initialSession = AdhanPlaybackService.activePlayback.value
        assertNotNull("Playback session must be active", initialSession)
        assertEquals(1, mediaPlayerCreateCount.get())

        // Compact pop-up appears with prayer name, scheduled time, reciter, and both buttons
        composeTestRule.onNodeWithTag("active_adhan_popup_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("active_adhan_prayer_name").assertTextEquals("Maghrib")
        composeTestRule.onNodeWithTag("active_adhan_time_text").assertTextEquals("6:14 PM")
        composeTestRule.onNodeWithTag("active_adhan_reciter_text")
            .assertTextContains(AdhanSound.NASSER_AL_QATAMI.displayName, substring = true)
        composeTestRule.onNodeWithTag("active_adhan_stop_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("active_adhan_keep_listening_button").assertIsDisplayed()

        // Tap "Keep listening" -> pop-up closes, playback continues, card stays dismissed for session
        composeTestRule.onNodeWithTag("active_adhan_keep_listening_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(
            "Pop-up should close after Keep listening",
            composeTestRule.onAllNodesWithTag("active_adhan_popup_card").fetchSemanticsNodes().isEmpty()
        )
        assertTrue("Playback must continue after Keep listening", AdhanPlaybackService.isRealPrayerPlaying())
        assertTrue("Session must record card dismissed", AdhanPlaybackService.activePlayback.value?.isCardDismissed == true)
        assertEquals(initialSession!!.sessionId, AdhanPlaybackService.activePlayback.value?.sessionId)

        // Explicitly reopen via notification tap -> card reopens WITHOUT restarting MediaPlayer
        AdhanPlaybackService.reopenCardForCurrentSession()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("active_adhan_popup_card").assertIsDisplayed()
        assertEquals(
            "Reopening active Adhan card must NEVER create a second MediaPlayer or restart audio",
            1,
            mediaPlayerCreateCount.get()
        )
        assertEquals(initialSession.sessionId, AdhanPlaybackService.activePlayback.value?.sessionId)

        // Tap "Stop Adhan" -> stops audio immediately, clears notification, closes pop-up
        composeTestRule.onNodeWithTag("active_adhan_stop_button").performClick()
        composeTestRule.waitForIdle()
        assertFalse("Playback must end immediately on Stop Adhan", AdhanPlaybackService.isRealPrayerPlaying())
        assertNull(AdhanPlaybackService.activePlayback.value)
        assertTrue(
            "Pop-up must close when Stop Adhan is tapped",
            composeTestRule.onAllNodesWithTag("active_adhan_popup_card").fetchSemanticsNodes().isEmpty()
        )
        assertTrue(shadowOf(service).isStoppedBySelf)
    }

    @Test
    fun `home-screen and lock-screen heads-up notification has high importance, silent channel sound, public visibility, open-card intent, and direct Stop Adhan action`() {
        val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = notifManager.getNotificationChannel(AdhanSoundHelper.CHANNEL_ADHAN_PLAYBACK)
        assertNotNull("Playback notification channel must exist", channel)
        assertEquals(
            "Playback channel must use IMPORTANCE_HIGH so heads-up banners can appear",
            NotificationManager.IMPORTANCE_HIGH,
            channel!!.importance
        )
        assertNull(
            "Playback channel sound must be null so MediaPlayer is the single audio stream",
            channel.sound
        )
        assertEquals(
            "Playback channel must allow lock-screen controls according to system lock-screen settings",
            Notification.VISIBILITY_PUBLIC,
            channel.lockscreenVisibility
        )

        val serviceController = Robolectric.buildService(AdhanPlaybackService::class.java).create()
        val service = serviceController.get()
        val startIntent = Intent(app, AdhanPlaybackService::class.java).apply {
            action = AdhanPlaybackService.ACTION_PLAY_ADHAN
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Fajr")
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.FAJR.name)
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "5:08 AM")
            putExtra(PrayerNotificationReceiver.EXTRA_CITY_LABEL, kochi.formattedLabel)
            putExtra(PrayerNotificationReceiver.EXTRA_ADHAN_SOUND_ID, AdhanSound.MISHARY_AL_AFASY.id)
            putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, PrayerAlertMode.SHORT_ADHAN.name)
            putExtra(PrayerNotificationReceiver.EXTRA_IS_TEST, false)
        }
        service.onStartCommand(startIntent, 0, 1)

        val fgNotification = shadowOf(service).lastForegroundNotification
        assertNotNull("Service must post foreground notification", fgNotification)
        assertEquals(AdhanSoundHelper.CHANNEL_ADHAN_PLAYBACK, fgNotification.channelId)
        assertEquals(Notification.VISIBILITY_PUBLIC, fgNotification.visibility)
        assertEquals(Notification.CATEGORY_ALARM, fgNotification.category)
        assertNull("Must NOT force full-screen activity launches", fgNotification.fullScreenIntent)

        val title = fgNotification.extras.getString(Notification.EXTRA_TITLE).orEmpty()
        assertTrue("Notification title must include prayer name", title.contains("Fajr"))
        assertTrue("Notification title must include scheduled local time", title.contains("5:08 AM"))

        // Tapping notification banner launches MainActivity with EXTRA_OPEN_ADHAN_CARD = true
        val contentIntent = shadowOf(fgNotification.contentIntent).savedIntent
        assertEquals(MainActivity::class.java.name, contentIntent.component?.className)
        assertTrue(contentIntent.getBooleanExtra(AdhanPlaybackService.EXTRA_OPEN_ADHAN_CARD, false))

        // Direct Stop Adhan action points straight to AdhanPlaybackService ACTION_STOP_ADHAN
        val stopAction = fgNotification.actions?.firstOrNull()
        assertNotNull("Notification must expose a direct Stop Adhan action", stopAction)
        assertEquals("Stop Adhan", stopAction!!.title.toString())
        val stopSavedIntent = shadowOf(stopAction.actionIntent).savedIntent
        assertEquals(AdhanPlaybackService.ACTION_STOP_ADHAN, stopSavedIntent.action)

        // Wake lock held for locked-phone playback and released when stopped via notification action
        val wakeLock = ShadowPowerManager.getLatestWakeLock()
        assertNotNull(wakeLock)
        assertTrue(wakeLock!!.isHeld)

        service.onStartCommand(stopSavedIntent, 0, 2)
        assertNull(AdhanPlaybackService.activePlayback.value)
        assertFalse(wakeLock.isHeld)
        assertTrue(shadowOf(service).isStoppedBySelf)
    }

    @Test
    fun `all five prayers route both Full and Short Adhan through AdhanPlaybackService preserving each prayer's selected reciter with one audio stream`() {
        val now = ZonedDateTime.of(2026, 12, 5, 4, 0, 0, 0, kochi.zoneId).toInstant()
        val perPrayerModes = mapOf(
            PrayerName.FAJR to PrayerAlertMode.FULL_ADHAN,
            PrayerName.DHUHR to PrayerAlertMode.SHORT_ADHAN,
            PrayerName.ASR to PrayerAlertMode.FULL_ADHAN,
            PrayerName.MAGHRIB to PrayerAlertMode.SHORT_ADHAN,
            PrayerName.ISHA to PrayerAlertMode.FULL_ADHAN
        )
        val perPrayerSounds = mapOf(
            PrayerName.FAJR to AdhanSound.MISHARY_AL_AFASY,
            PrayerName.DHUHR to AdhanSound.NASSER_AL_QATAMI,
            PrayerName.ASR to AdhanSound.AHMED_AL_IMADI,
            PrayerName.MAGHRIB to AdhanSound.MAJED_AL_HAMATHANI,
            PrayerName.ISHA to AdhanSound.NASSER_AL_QATAMI
        )
        val prefs = UserPreferences(
            location = kochi,
            calculationMethod = CalculationMethod.KARACHI,
            asrSchool = AsrSchool.SHAFI,
            notificationsEnabled = true,
            prayerAlertModes = perPrayerModes,
            prayerAdhanSounds = perPrayerSounds
        )
        scheduler.syncSchedule(prefs, reason = "all_five_test", forceReschedule = true, now = now)
        val version = NotificationStateStore.currentScheduleVersion(app)

        val receiver = PrayerNotificationReceiver()
        val service = Robolectric.buildService(AdhanPlaybackService::class.java).create().get()
        val prayerTimes = mapOf(
            PrayerName.FAJR to "5:08 AM",
            PrayerName.DHUHR to "12:18 PM",
            PrayerName.ASR to "3:36 PM",
            PrayerName.MAGHRIB to "6:14 PM",
            PrayerName.ISHA to "7:29 PM"
        )

        PrayerName.entries.forEachIndexed { idx, prayer ->
            val broadcast = Intent(app, PrayerNotificationReceiver::class.java).apply {
                action = PrayerNotificationReceiver.ACTION_PRAYER_ALERT
                putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, prayer.displayName)
                putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, prayer.name)
                putExtra(PrayerNotificationReceiver.EXTRA_CITY_LABEL, kochi.formattedLabel)
                putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, prayerTimes.getValue(prayer))
                putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, perPrayerModes.getValue(prayer).name)
                putExtra(PrayerNotificationReceiver.EXTRA_ADHAN_SOUND_ID, perPrayerSounds.getValue(prayer).id)
                putExtra(PrayerNotificationReceiver.EXTRA_SCHEDULE_VERSION, version)
                putExtra(PrayerNotificationReceiver.EXTRA_EVENT_KEY, "all_five_${prayer.name}")
                putExtra(PrayerNotificationReceiver.EXTRA_TRIGGER_EPOCH_MS, Instant.now().toEpochMilli())
                putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_EPOCH_MS, Instant.now().toEpochMilli())
                putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, 5100 + idx)
            }
            receiver.onReceive(app, broadcast)

            val startedServiceIntent = shadowOf(app).nextStartedService
            assertNotNull("${prayer.displayName} must route to AdhanPlaybackService", startedServiceIntent)
            assertEquals(AdhanPlaybackService::class.java.name, startedServiceIntent.component?.className)
            assertEquals(perPrayerSounds.getValue(prayer).id, startedServiceIntent.getStringExtra(PrayerNotificationReceiver.EXTRA_ADHAN_SOUND_ID))
            assertEquals(perPrayerModes.getValue(prayer).name, startedServiceIntent.getStringExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE))

            service.onStartCommand(startedServiceIntent, 0, idx + 1)
            val active = AdhanPlaybackService.activePlayback.value
            assertNotNull(active)
            assertEquals(prayer, active!!.prayer)
            assertEquals(perPrayerSounds.getValue(prayer), active.sound)
            assertEquals(perPrayerModes.getValue(prayer), active.alertMode)
            assertEquals(prayerTimes.getValue(prayer), active.scheduledTimeText)
        }

        // Duplicate delivery of same eventKey while active must NOT start a second stream
        val countBeforeDup = mediaPlayerCreateCount.get()
        val dupIntent = Intent(app, AdhanPlaybackService::class.java).apply {
            action = AdhanPlaybackService.ACTION_PLAY_ADHAN
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Isha")
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.ISHA.name)
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "7:29 PM")
            putExtra(PrayerNotificationReceiver.EXTRA_ADHAN_SOUND_ID, AdhanSound.NASSER_AL_QATAMI.id)
            putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, PrayerAlertMode.FULL_ADHAN.name)
            putExtra(PrayerNotificationReceiver.EXTRA_EVENT_KEY, "all_five_ISHA")
        }
        service.onStartCommand(dupIntent, 0, 99)
        assertEquals("Duplicate eventKey must not start another MediaPlayer", countBeforeDup, mediaPlayerCreateCount.get())

        service.onStartCommand(
            Intent(app, AdhanPlaybackService::class.java).apply { action = AdhanPlaybackService.ACTION_STOP_ADHAN },
            0,
            100
        )
    }

    @Test
    fun `respects DND and disabled playback channel and keeps silent, advance, and disabled reminders isolated`() {
        val now = ZonedDateTime.of(2026, 12, 5, 4, 0, 0, 0, kochi.zoneId).toInstant()
        val prefs = UserPreferences(
            location = kochi,
            calculationMethod = CalculationMethod.KARACHI,
            asrSchool = AsrSchool.SHAFI,
            notificationsEnabled = true,
            respectDndAndSilentMode = true,
            prepReminderEnabled = true,
            prayerAlertModes = mapOf(
                PrayerName.FAJR to PrayerAlertMode.FULL_ADHAN,
                PrayerName.DHUHR to PrayerAlertMode.SILENT,
                PrayerName.ASR to PrayerAlertMode.OFF,
                PrayerName.MAGHRIB to PrayerAlertMode.SHORT_ADHAN,
                PrayerName.ISHA to PrayerAlertMode.FULL_ADHAN
            )
        )
        scheduler.syncSchedule(prefs, reason = "isolation_test", forceReschedule = true, now = now)
        val version = NotificationStateStore.currentScheduleVersion(app)
        val receiver = PrayerNotificationReceiver()

        // 1. Silent prayer stays on CHANNEL_SILENT and never starts AdhanPlaybackService
        receiver.onReceive(
            app,
            Intent(app, PrayerNotificationReceiver::class.java).apply {
                action = PrayerNotificationReceiver.ACTION_PRAYER_ALERT
                putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Dhuhr")
                putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.DHUHR.name)
                putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "12:18 PM")
                putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, PrayerAlertMode.SILENT.name)
                putExtra(PrayerNotificationReceiver.EXTRA_SCHEDULE_VERSION, version)
                putExtra(PrayerNotificationReceiver.EXTRA_EVENT_KEY, "iso_dhuhr_silent")
                putExtra(PrayerNotificationReceiver.EXTRA_TRIGGER_EPOCH_MS, Instant.now().toEpochMilli())
                putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_EPOCH_MS, Instant.now().toEpochMilli())
                putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, 6001)
            }
        )
        assertNull("Silent reminder must not start AdhanPlaybackService", shadowOf(app).nextStartedService)

        // 2. Advance / Wudu preparation reminder keeps existing behavior and never starts AdhanPlaybackService
        receiver.onReceive(
            app,
            Intent(app, PrayerNotificationReceiver::class.java).apply {
                action = PrayerNotificationReceiver.ACTION_PRAYER_ALERT
                putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Fajr")
                putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.FAJR.name)
                putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "5:08 AM")
                putExtra(PrayerNotificationReceiver.EXTRA_IS_WUDU_PREP, true)
                putExtra(PrayerNotificationReceiver.EXTRA_SCHEDULE_VERSION, version)
                putExtra(PrayerNotificationReceiver.EXTRA_EVENT_KEY, "iso_fajr_prep")
                putExtra(PrayerNotificationReceiver.EXTRA_TRIGGER_EPOCH_MS, Instant.now().toEpochMilli())
                putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_EPOCH_MS, Instant.now().plusSeconds(600).toEpochMilli())
                putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, 6002)
            }
        )
        assertNull("Advance preparation reminder must not start AdhanPlaybackService", shadowOf(app).nextStartedService)

        // 3. Disabled (OFF) prayer produces neither service nor notification
        receiver.onReceive(
            app,
            Intent(app, PrayerNotificationReceiver::class.java).apply {
                action = PrayerNotificationReceiver.ACTION_PRAYER_ALERT
                putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Asr")
                putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.ASR.name)
                putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "3:36 PM")
                putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, PrayerAlertMode.OFF.name)
                putExtra(PrayerNotificationReceiver.EXTRA_SCHEDULE_VERSION, version)
                putExtra(PrayerNotificationReceiver.EXTRA_EVENT_KEY, "iso_asr_off")
                putExtra(PrayerNotificationReceiver.EXTRA_TRIGGER_EPOCH_MS, Instant.now().toEpochMilli())
                putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_EPOCH_MS, Instant.now().toEpochMilli())
                putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, 6003)
            }
        )
        assertNull("OFF prayer must not start AdhanPlaybackService", shadowOf(app).nextStartedService)

        // 4. Do Not Disturb active -> Adhan audio is suppressed and active card never opens
        val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notifManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        val dndService = Robolectric.buildService(AdhanPlaybackService::class.java).create().get()
        dndService.onStartCommand(
            Intent(app, AdhanPlaybackService::class.java).apply {
                action = AdhanPlaybackService.ACTION_PLAY_ADHAN
                putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Isha")
                putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.ISHA.name)
                putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "7:29 PM")
                putExtra(PrayerNotificationReceiver.EXTRA_ADHAN_SOUND_ID, AdhanSound.MISHARY_AL_AFASY.id)
                putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, PrayerAlertMode.FULL_ADHAN.name)
            },
            0,
            1
        )
        assertNull("DND must suppress active Adhan playback and card", AdhanPlaybackService.activePlayback.value)
        assertEquals(0, mediaPlayerCreateCount.get())

        // 5. Disabled playback notification channel -> respects channel preference and skips playback
        notifManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        notifManager.getNotificationChannel(AdhanSoundHelper.CHANNEL_ADHAN_PLAYBACK)?.importance =
            NotificationManager.IMPORTANCE_NONE
        receiver.onReceive(
            app,
            Intent(app, PrayerNotificationReceiver::class.java).apply {
                action = PrayerNotificationReceiver.ACTION_PRAYER_ALERT
                putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Maghrib")
                putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.MAGHRIB.name)
                putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "6:14 PM")
                putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, PrayerAlertMode.SHORT_ADHAN.name)
                putExtra(PrayerNotificationReceiver.EXTRA_SCHEDULE_VERSION, version)
                putExtra(PrayerNotificationReceiver.EXTRA_EVENT_KEY, "iso_maghrib_muted_channel")
                putExtra(PrayerNotificationReceiver.EXTRA_TRIGGER_EPOCH_MS, Instant.now().toEpochMilli())
                putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_EPOCH_MS, Instant.now().toEpochMilli())
                putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, 6004)
            }
        )
        assertNull("Muted playback channel must not start AdhanPlaybackService", shadowOf(app).nextStartedService)
    }

    @Test
    fun `pop-up card and playback notification localize all labels using the selected app interface language`() {
        AppLocaleManager.saveLanguageSync(app, AppLanguage.MALAYALAM)
        val service = Robolectric.buildService(AdhanPlaybackService::class.java).create().get()
        service.onStartCommand(
            Intent(app, AdhanPlaybackService::class.java).apply {
                action = AdhanPlaybackService.ACTION_PLAY_ADHAN
                putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Maghrib")
                putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.MAGHRIB.name)
                putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "6:14 PM")
                putExtra(PrayerNotificationReceiver.EXTRA_ADHAN_SOUND_ID, AdhanSound.MISHARY_AL_AFASY.id)
                putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, PrayerAlertMode.SHORT_ADHAN.name)
            },
            0,
            1
        )

        val fgNotif = shadowOf(service).lastForegroundNotification
        assertNotNull(fgNotif)
        assertTrue(fgNotif.extras.getString(Notification.EXTRA_TITLE).orEmpty().contains("മഗ്\u200Cരിബ്"))
        assertEquals("അദാൻ നിർത്തുക", fgNotif.actions?.firstOrNull()?.title?.toString())

        composeTestRule.setContent {
            val activePlayback by AdhanPlaybackService.activePlayback.collectAsState()
            ProvideAppLanguage(AppLanguage.MALAYALAM) {
                VelichamTheme {
                    ActiveAdhanPopupOverlay(
                        activePlayback = activePlayback,
                        onStopAdhan = {},
                        onKeepListening = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("active_adhan_prayer_name").assertTextEquals("മഗ്\u200Cരിബ്")
        composeTestRule.onNodeWithTag("active_adhan_status_label").assertTextEquals("അദാൻ പ്ലേ ചെയ്യുന്നു")
        composeTestRule.onNodeWithTag("active_adhan_stop_button").assertTextContains("അദാൻ നിർത്തുക", substring = true)
        composeTestRule.onNodeWithTag("active_adhan_keep_listening_button").assertTextContains("തുടർന്ന് കേൾക്കുക", substring = true)

        service.onStartCommand(
            Intent(app, AdhanPlaybackService::class.java).apply { action = AdhanPlaybackService.ACTION_STOP_ADHAN },
            0,
            2
        )
    }

    @Test
    fun `home top bar shows subtle tap-to-reopen Adhan playing pill only after Keep listening across light and dark themes without restarting audio`() {
        val service = Robolectric.buildService(AdhanPlaybackService::class.java).create().get()
        var darkMode by mutableStateOf(false)

        composeTestRule.setContent {
            val activePlayback by AdhanPlaybackService.activePlayback.collectAsState()
            ProvideAppLanguage(AppLanguage.ENGLISH) {
                VelichamTheme(darkTheme = darkMode) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        HomeScreen(
                            uiState = VelichamUiState(
                                isReady = true,
                                preferences = UserPreferences(location = kochi),
                                activeAdhanPlayback = activePlayback
                            ),
                            onOpenLocationPicker = {},
                            onRequestGps = {},
                            onDismissError = {},
                            onOpenAppSettings = {},
                            onShiftDate = {},
                            onResetToToday = {},
                            onOpenSettings = {},
                            onReopenActiveAdhan = {
                                AdhanPlaybackService.reopenCardForCurrentSession()
                            }
                        )
                        ActiveAdhanPopupOverlay(
                            activePlayback = activePlayback,
                            onStopAdhan = {
                                service.onStartCommand(
                                    Intent(app, AdhanPlaybackService::class.java).apply {
                                        action = AdhanPlaybackService.ACTION_STOP_ADHAN
                                    },
                                    0,
                                    99
                                )
                            },
                            onKeepListening = {
                                AdhanPlaybackService.dismissCardForCurrentSession()
                            }
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        // No pill when idle
        assertTrue(
            composeTestRule.onAllNodesWithTag("home_active_adhan_pill").fetchSemanticsNodes().isEmpty()
        )

        // Start Asr Short Adhan -> pop-up opens, Home pill stays hidden while pop-up is open
        service.onStartCommand(
            Intent(app, AdhanPlaybackService::class.java).apply {
                action = AdhanPlaybackService.ACTION_PLAY_ADHAN
                putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Asr")
                putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.ASR.name)
                putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "3:36 PM")
                putExtra(PrayerNotificationReceiver.EXTRA_ADHAN_SOUND_ID, AdhanSound.AHMED_AL_IMADI.id)
                putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, PrayerAlertMode.SHORT_ADHAN.name)
                putExtra(PrayerNotificationReceiver.EXTRA_EVENT_KEY, "home_pill_asr")
            },
            0,
            1
        )
        composeTestRule.waitForIdle()
        assertEquals(1, mediaPlayerCreateCount.get())
        composeTestRule.onNodeWithTag("active_adhan_popup_card").assertIsDisplayed()
        assertTrue(
            "Home pill must remain hidden while active Adhan card is visible",
            composeTestRule.onAllNodesWithTag("home_active_adhan_pill").fetchSemanticsNodes().isEmpty()
        )

        // Tap Keep listening -> pop-up closes and Home top-bar pill appears in light theme
        composeTestRule.onNodeWithTag("active_adhan_keep_listening_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_active_adhan_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_active_adhan_pill_text", useUnmergedTree = true)
            .assertTextContains("Asr", substring = true)
        composeTestRule.onNodeWithTag("home_active_adhan_pill_text", useUnmergedTree = true)
            .assertTextContains("3:36 PM", substring = true)

        // Switch to dark theme -> pill remains visible and cleanly themed without interrupting audio
        darkMode = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_active_adhan_pill").assertIsDisplayed()
        assertTrue(AdhanPlaybackService.isRealPrayerPlaying())

        // Tap Home pill -> reopens active Adhan pop-up card without creating a second MediaPlayer
        composeTestRule.onNodeWithTag("home_active_adhan_pill").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("active_adhan_popup_card").assertIsDisplayed()
        assertEquals(
            "Reopening from Home top-bar pill must never restart audio",
            1,
            mediaPlayerCreateCount.get()
        )
        assertTrue(
            "Home pill should hide while card is reopened",
            composeTestRule.onAllNodesWithTag("home_active_adhan_pill").fetchSemanticsNodes().isEmpty()
        )

        // Stop Adhan from reopened card -> ends playback and clears both card and pill
        composeTestRule.onNodeWithTag("active_adhan_stop_button").performClick()
        composeTestRule.waitForIdle()
        assertFalse(AdhanPlaybackService.isRealPrayerPlaying())
        assertTrue(
            composeTestRule.onAllNodesWithTag("active_adhan_popup_card").fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            composeTestRule.onAllNodesWithTag("home_active_adhan_pill").fetchSemanticsNodes().isEmpty()
        )
    }

    @Test
    fun `secondary tabs Qibla, Calendar, Quran, and Settings surface tap-to-reopen Adhan playing pill after Keep listening and stop cleanly without restarting audio`() {
        val service = Robolectric.buildService(AdhanPlaybackService::class.java).create().get()
        var activeTab by mutableStateOf("qibla")

        composeTestRule.setContent {
            val activePlayback by AdhanPlaybackService.activePlayback.collectAsState()
            val state = VelichamUiState(
                isReady = true,
                preferences = UserPreferences(location = kochi),
                activeAdhanPlayback = activePlayback
            )
            ProvideAppLanguage(AppLanguage.ENGLISH) {
                VelichamTheme {
                    Box(modifier = Modifier.fillMaxSize()) {
                        when (activeTab) {
                            "qibla" -> QiblaScreen(
                                uiState = state,
                                onOpenLocationPicker = {},
                                onReopenActiveAdhan = {
                                    AdhanPlaybackService.reopenCardForCurrentSession()
                                }
                            )
                            "calendar" -> HijriCalendarScreen(
                                uiState = state,
                                onReopenActiveAdhan = {
                                    AdhanPlaybackService.reopenCardForCurrentSession()
                                }
                            )
                            "quran" -> QuranScreen(
                                activeAdhanPlayback = activePlayback,
                                onReopenActiveAdhan = {
                                    AdhanPlaybackService.reopenCardForCurrentSession()
                                }
                            )
                            else -> SettingsScreen(
                                uiState = state,
                                onRequestGps = {},
                                onOpenLocationPicker = {},
                                onSelectCalculationMethod = {},
                                onToggleAutoMethod = {},
                                onSelectAsrSchool = {},
                                onToggle24HourFormat = {},
                                onToggleNotifications = {},
                                onSelectLeadMinutes = {},
                                onTogglePrayerNotification = { _, _ -> },
                                onOpenPrayerNotifications = {},
                                onReopenActiveAdhan = {
                                    AdhanPlaybackService.reopenCardForCurrentSession()
                                }
                            )
                        }

                        ActiveAdhanPopupOverlay(
                            activePlayback = activePlayback,
                            onStopAdhan = {
                                service.onStartCommand(
                                    Intent(app, AdhanPlaybackService::class.java).apply {
                                        action = AdhanPlaybackService.ACTION_STOP_ADHAN
                                    },
                                    0,
                                    99
                                )
                            },
                            onKeepListening = {
                                AdhanPlaybackService.dismissCardForCurrentSession()
                            }
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        // Start Isha Full Adhan and dismiss via Keep listening
        service.onStartCommand(
            Intent(app, AdhanPlaybackService::class.java).apply {
                action = AdhanPlaybackService.ACTION_PLAY_ADHAN
                putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Isha")
                putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.ISHA.name)
                putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, "7:29 PM")
                putExtra(PrayerNotificationReceiver.EXTRA_ADHAN_SOUND_ID, AdhanSound.NASSER_AL_QATAMI.id)
                putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, PrayerAlertMode.FULL_ADHAN.name)
                putExtra(PrayerNotificationReceiver.EXTRA_EVENT_KEY, "secondary_tabs_isha")
            },
            0,
            1
        )
        composeTestRule.waitForIdle()
        assertEquals(1, mediaPlayerCreateCount.get())
        composeTestRule.onNodeWithTag("active_adhan_keep_listening_button").performClick()
        composeTestRule.waitForIdle()

        // Verify Qibla pill appears and reopens without restarting audio
        composeTestRule.onNodeWithTag("qibla_active_adhan_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("qibla_active_adhan_pill").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("active_adhan_popup_card").assertIsDisplayed()
        assertEquals(1, mediaPlayerCreateCount.get())
        composeTestRule.onNodeWithTag("active_adhan_keep_listening_button").performClick()
        composeTestRule.waitForIdle()

        // Switch to Calendar -> pill is visible
        activeTab = "calendar"
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("calendar_active_adhan_pill").assertIsDisplayed()

        // Switch to Quran -> pill is visible and reopens without restarting audio
        activeTab = "quran"
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quran_active_adhan_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quran_active_adhan_pill").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("active_adhan_popup_card").assertIsDisplayed()
        assertEquals(1, mediaPlayerCreateCount.get())
        composeTestRule.onNodeWithTag("active_adhan_keep_listening_button").performClick()
        composeTestRule.waitForIdle()

        // Switch to Settings -> pill is visible, reopens card, and Stop Adhan ends session cleanly
        activeTab = "settings"
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_active_adhan_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_active_adhan_pill_text", useUnmergedTree = true)
            .assertTextContains("Isha", substring = true)
        composeTestRule.onNodeWithTag("settings_active_adhan_pill").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("active_adhan_popup_card").assertIsDisplayed()
        assertEquals(1, mediaPlayerCreateCount.get())

        composeTestRule.onNodeWithTag("active_adhan_stop_button").performClick()
        composeTestRule.waitForIdle()
        assertFalse(AdhanPlaybackService.isRealPrayerPlaying())
        assertTrue(
            composeTestRule.onAllNodesWithTag("settings_active_adhan_pill").fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            composeTestRule.onAllNodesWithTag("active_adhan_popup_card").fetchSemanticsNodes().isEmpty()
        )
    }
}
