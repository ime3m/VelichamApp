package com.example.notifications

import android.Manifest
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.model.AdhanSound
import com.example.domain.model.PrayerAlertMode
import com.example.domain.model.PrayerName
import com.example.localization.AppLocaleManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

data class ActiveAdhanPlayback(
    val sessionId: Long = 0L,
    val prayer: PrayerName,
    val scheduledTimeText: String = "",
    val sound: AdhanSound,
    val alertMode: PrayerAlertMode = PrayerAlertMode.FULL_ADHAN,
    val isTest: Boolean = false,
    val isCardDismissed: Boolean = false,
    val startedAtEpochMs: Long = System.currentTimeMillis()
)

class AdhanPlaybackService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var activeNotificationId: Int = DEFAULT_NOTIFICATION_ID
    private var activeForegroundId: Int = SERVICE_NOTIFICATION_ID
    private var activeIsTest: Boolean = false
    private var activeEventKey: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        AdhanSoundHelper.ensureAllChannels(this)

        when (intent?.action) {
            ACTION_STOP_ADHAN -> {
                stopPlaybackAndSelf()
                return START_NOT_STICKY
            }
            ACTION_STOP_TEST_ADHAN -> {
                if (activeIsTest || _activePlayback.value?.isTest == true) {
                    stopPlaybackAndSelf()
                }
                return START_NOT_STICKY
            }
        }

        val isTest = intent?.getBooleanExtra(PrayerNotificationReceiver.EXTRA_IS_TEST, false) ?: false

        // Real prayer alerts always take strict priority over test playback:
        // ignore any incoming test request while a live real prayer Adhan is playing.
        if (isTest && _activePlayback.value?.let { !it.isTest } == true) {
            return START_NOT_STICKY
        }

        // Guard against duplicate start commands for the exact same live event key
        val incomingEventKey = intent?.getStringExtra(PrayerNotificationReceiver.EXTRA_EVENT_KEY)
            ?.takeIf { it.isNotBlank() }
        if (!isTest && incomingEventKey != null && incomingEventKey == activeEventKey && _activePlayback.value != null) {
            return START_NOT_STICKY
        }

        // If a real prayer arrives while a test Adhan is playing, preempt the test immediately
        // and remove the test foreground notification before starting the real prayer Adhan.
        if (!isTest && (activeIsTest || _activePlayback.value?.isTest == true)) {
            releasePlayer()
            runCatching { NotificationManagerCompat.from(this).cancel(SERVICE_TEST_NOTIFICATION_ID) }
            PrayerNotificationReceiver.cancelAllTestNotifications(this)
        }

        val prayerName = intent?.getStringExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME) ?: "Prayer"
        val prayerEnumName = intent?.getStringExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM)
        val resolvedPrayer = PrayerNotificationVisuals.resolvePrayer(prayerEnumName, prayerName)
        val timeText = intent?.getStringExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT).orEmpty()
        val cityLabel = intent?.getStringExtra(PrayerNotificationReceiver.EXTRA_CITY_LABEL).orEmpty()
        val nextPrayerName = intent?.getStringExtra(PrayerNotificationReceiver.EXTRA_NEXT_PRAYER_NAME)
        val nextPrayerTimeText = intent?.getStringExtra(PrayerNotificationReceiver.EXTRA_NEXT_PRAYER_TIME_TEXT)
        val remainingText = intent?.getStringExtra(EXTRA_REMAINING_TEXT).orEmpty()
        val soundId = intent?.getStringExtra(PrayerNotificationReceiver.EXTRA_ADHAN_SOUND_ID)
        val sound = AdhanSound.fromId(soundId)
        val rawAlertMode = intent?.getStringExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE)
        val alertMode = when (
            runCatching { PrayerAlertMode.valueOf(rawAlertMode.orEmpty()) }.getOrNull()
        ) {
            PrayerAlertMode.SHORT_ADHAN -> PrayerAlertMode.SHORT_ADHAN
            else -> PrayerAlertMode.FULL_ADHAN
        }
        val notificationId = intent?.getIntExtra(
            PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID,
            if (isTest) PrayerNotificationScheduler.TEST_NOTIFICATION_ID_BASE + resolvedPrayer.ordinal else DEFAULT_NOTIFICATION_ID
        ) ?: if (isTest) PrayerNotificationScheduler.TEST_NOTIFICATION_ID_BASE + resolvedPrayer.ordinal else DEFAULT_NOTIFICATION_ID

        val sessionId = sessionIdGenerator.getAndIncrement()
        activeNotificationId = notificationId
        activeIsTest = isTest
        activeForegroundId = if (isTest) SERVICE_TEST_NOTIFICATION_ID else SERVICE_NOTIFICATION_ID
        activeEventKey = incomingEventKey

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_ADHAN_CARD, true)
            putExtra(EXTRA_SESSION_ID, sessionId)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            if (isTest) OPEN_TEST_CARD_REQUEST_CODE else OPEN_CARD_REQUEST_CODE,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val summaryLaunchIntent = Intent(this, MainActivity::class.java).apply {
            this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val summaryPendingIntent = PendingIntent.getActivity(
            this,
            notificationId,
            summaryLaunchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, AdhanPlaybackService::class.java).apply {
            action = if (isTest) ACTION_STOP_TEST_ADHAN else ACTION_STOP_ADHAN
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            if (isTest) STOP_TEST_REQUEST_CODE else STOP_REQUEST_CODE,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val loc = AppLocaleManager.localizedContextFromSaved(this)
        val displayPrayerName = PrayerNotificationCopyBuilder.localizedPrayerName(loc, resolvedPrayer)
        val displayNextPrayerName = PrayerNotificationCopyBuilder.localizePrayerLabelIfKnown(loc, nextPrayerName)
        val theme = PrayerNotificationVisuals.themeFor(resolvedPrayer)
        val largeIconBitmap = PrayerNotificationVisuals.renderLargeIconBitmap(this, resolvedPrayer)
        val nextSegment = when {
            !displayNextPrayerName.isNullOrBlank() && !nextPrayerTimeText.isNullOrBlank() ->
                loc.getString(R.string.notif_next_prayer_at, displayNextPrayerName, nextPrayerTimeText)
            remainingText.isNotBlank() -> remainingText
            else -> null
        }

        val baseTitle = if (timeText.isNotBlank()) {
            "$displayPrayerName · $timeText"
        } else {
            displayPrayerName
        }
        val title = if (isTest) "Test · $baseTitle" else baseTitle
        val adhanLabel = loc.getString(R.string.adhan_notif_body_playing, sound.displayName)
        val body = buildString {
            if (isTest) append("Test notification · ")
            append(adhanLabel)
            if (nextSegment != null) append(" · $nextSegment")
            if (cityLabel.isNotBlank()) append(" · $cityLabel")
        }
        val stopActionLabel = loc.getString(
            if (isTest) R.string.action_stop_test_adhan else R.string.action_stop_adhan
        )

        val foregroundBuilder = NotificationCompat.Builder(this, AdhanSoundHelper.CHANNEL_ADHAN_PLAYBACK)
            .setSmallIcon(PrayerNotificationVisuals.SMALL_ICON_RES_ID)
            .setColor(theme.accentColorInt)
            .setContentTitle(title)
            .setContentText(body)
            .setTicker(title)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(false)
            .setContentIntent(contentPendingIntent)
            .addAction(0, stopActionLabel, stopPendingIntent)

        if (largeIconBitmap != null) {
            foregroundBuilder.setLargeIcon(largeIconBitmap)
        }
        val subText = if (isTest) {
            if (cityLabel.isNotBlank()) "Test · $cityLabel" else "Test notification"
        } else {
            cityLabel.trim().takeIf { it.isNotBlank() }
        }
        subText?.let { foregroundBuilder.setSubText(it) }

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        ServiceCompat.startForeground(this, activeForegroundId, foregroundBuilder.build(), fgsType)

        // Cancel duplicate static alert if present while Adhan notification is active
        runCatching { NotificationManagerCompat.from(this).cancel(notificationId) }

        // Respect Android notification channel preferences before playing audio
        if (!AdhanSoundHelper.isPlaybackChannelEnabled(this)) {
            stopPlaybackAndSelf()
            return START_NOT_STICKY
        }

        // Respect Do Not Disturb and ringer mode preferences
        val respectDnd = NotificationStateStore.loadPreferencesSnapshot(this)?.respectDndAndSilentMode ?: true
        val allowance = AdhanSoundHelper.evaluateAudioAllowance(this, respectDndAndSilent = respectDnd)
        val audioAllowed = if (alertMode == PrayerAlertMode.SHORT_ADHAN) {
            allowance.canPlayShortSound
        } else {
            allowance.canPlayFullAdhan
        }
        if (!audioAllowed) {
            postCompletedPrayerSummary(
                prayer = resolvedPrayer,
                prayerName = displayPrayerName,
                timeText = timeText,
                nextSegment = nextSegment,
                cityLabel = cityLabel,
                contentPendingIntent = summaryPendingIntent,
                isTest = isTest
            )
            stopPlaybackAndSelf()
            return START_NOT_STICKY
        }

        startAdhanAudio(
            sessionId = sessionId,
            sound = sound,
            alertMode = alertMode,
            prayer = resolvedPrayer,
            prayerName = displayPrayerName,
            timeText = timeText,
            nextSegment = nextSegment,
            cityLabel = cityLabel,
            contentPendingIntent = summaryPendingIntent,
            isTest = isTest
        )
        return START_NOT_STICKY
    }

    private fun startAdhanAudio(
        sessionId: Long,
        sound: AdhanSound,
        alertMode: PrayerAlertMode,
        prayer: PrayerName,
        prayerName: String,
        timeText: String,
        nextSegment: String?,
        cityLabel: String,
        contentPendingIntent: PendingIntent,
        isTest: Boolean
    ) {
        releasePlayer()
        acquireWakeLock()
        requestAudioFocus()

        val resId = if (alertMode == PrayerAlertMode.SHORT_ADHAN) {
            AdhanSoundHelper.shortRawResId(sound)
        } else {
            AdhanSoundHelper.fullRawResId(sound)
        }
        val started = runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                val uri = Uri.parse("android.resource://$packageName/$resId")
                val usedUri = runCatching {
                    setDataSource(applicationContext, uri)
                    true
                }.getOrDefault(false)
                if (!usedUri) {
                    val afd = resources.openRawResourceFd(resId)
                        ?: throw IllegalStateException("Adhan audio asset missing")
                    afd.use {
                        setDataSource(it.fileDescriptor, it.startOffset, it.length)
                    }
                }
                setOnCompletionListener {
                    postCompletedPrayerSummary(
                        prayer = prayer,
                        prayerName = prayerName,
                        timeText = timeText,
                        nextSegment = nextSegment,
                        cityLabel = cityLabel,
                        contentPendingIntent = contentPendingIntent,
                        isTest = isTest
                    )
                    stopPlaybackAndSelf()
                }
                setOnErrorListener { _, _, _ ->
                    postCompletedPrayerSummary(
                        prayer = prayer,
                        prayerName = prayerName,
                        timeText = timeText,
                        nextSegment = nextSegment,
                        cityLabel = cityLabel,
                        contentPendingIntent = contentPendingIntent,
                        isTest = isTest
                    )
                    stopPlaybackAndSelf()
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = player
            _activePlayback.value = ActiveAdhanPlayback(
                sessionId = sessionId,
                prayer = prayer,
                scheduledTimeText = timeText,
                sound = sound,
                alertMode = alertMode,
                isTest = isTest,
                isCardDismissed = false
            )
            true
        }.getOrDefault(false)

        if (!started) {
            postCompletedPrayerSummary(
                prayer = prayer,
                prayerName = prayerName,
                timeText = timeText,
                nextSegment = nextSegment,
                cityLabel = cityLabel,
                contentPendingIntent = contentPendingIntent,
                isTest = isTest
            )
            stopPlaybackAndSelf()
        }
    }

    private fun postCompletedPrayerSummary(
        prayer: PrayerName,
        prayerName: String,
        timeText: String,
        nextSegment: String?,
        cityLabel: String,
        contentPendingIntent: PendingIntent,
        isTest: Boolean
    ) {
        val theme = PrayerNotificationVisuals.themeFor(prayer)
        val largeIconBitmap = PrayerNotificationVisuals.renderLargeIconBitmap(this, prayer)
        val expandedBanner = PrayerNotificationVisuals.renderExpandedBannerBitmap(
            context = this,
            prayer = prayer,
            prayerTimeText = timeText.ifBlank { prayer.displayName }
        )
        val baseTitle = if (timeText.isNotBlank()) {
            "$prayerName · $timeText"
        } else {
            "$prayerName Prayer"
        }
        val title = if (isTest) "Test · $baseTitle" else baseTitle
        val body = buildString {
            if (isTest) append("Test notification · ")
            append("$prayerName: ${timeText.ifBlank { "Now" }}")
            if (!nextSegment.isNullOrBlank()) append(" · $nextSegment")
            if (cityLabel.isNotBlank()) append(" · $cityLabel")
        }
        val summaryText = buildString {
            if (isTest) append("Test notification · ")
            if (!nextSegment.isNullOrBlank()) append(nextSegment) else append("$prayerName at $timeText")
            if (cityLabel.isNotBlank()) append(" · $cityLabel")
        }
        val style: NotificationCompat.Style = if (expandedBanner != null) {
            NotificationCompat.BigPictureStyle()
                .bigPicture(expandedBanner)
                .bigLargeIcon(null as Bitmap?)
                .setBigContentTitle(title)
                .setSummaryText(summaryText)
        } else {
            NotificationCompat.BigTextStyle().bigText(body)
        }

        val summaryBuilder = NotificationCompat.Builder(this, AdhanSoundHelper.CHANNEL_SILENT)
            .setSmallIcon(PrayerNotificationVisuals.SMALL_ICON_RES_ID)
            .setColor(theme.accentColorInt)
            .setContentTitle(title)
            .setContentText(body)
            .setTicker(title)
            .setStyle(style)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)

        if (largeIconBitmap != null) {
            summaryBuilder.setLargeIcon(largeIconBitmap)
        }
        val subText = if (isTest) {
            if (cityLabel.isNotBlank()) "Test · $cityLabel" else "Test notification"
        } else {
            cityLabel.trim().takeIf { it.isNotBlank() }
        }
        subText?.let { summaryBuilder.setSubText(it) }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        runCatching {
            NotificationManagerCompat.from(this).notify(activeNotificationId, summaryBuilder.build())
        }
    }

    private fun requestAudioFocus() {
        val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        audioManager = am
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attrs)
                .setOnAudioFocusChangeListener { focusChange ->
                    if (focusChange == AudioManager.AUDIOFOCUS_LOSS) {
                        stopPlaybackAndSelf()
                    }
                }
                .build()
            focusRequest = req
            am.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(
                null,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            )
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { am.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(null)
        }
        focusRequest = null
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        runCatching {
            val lock = wakeLock ?: pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                WAKE_LOCK_TAG
            ).apply {
                setReferenceCounted(false)
            }.also { wakeLock = it }
            if (!lock.isHeld) {
                lock.acquire(ADHAN_WAKE_LOCK_TIMEOUT_MS)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            wakeLock?.let { lock ->
                if (lock.isHeld) lock.release()
            }
        }
        wakeLock = null
    }

    private fun releasePlayer() {
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        abandonAudioFocus()
        releaseWakeLock()
    }

    private fun stopPlaybackAndSelf() {
        releasePlayer()
        activeIsTest = false
        activeEventKey = null
        _activePlayback.value = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        runCatching { NotificationManagerCompat.from(this).cancel(activeForegroundId) }
        stopSelf()
    }

    override fun onDestroy() {
        releasePlayer()
        activeIsTest = false
        activeEventKey = null
        _activePlayback.value = null
        runCatching { NotificationManagerCompat.from(this).cancel(activeForegroundId) }
        super.onDestroy()
    }

    companion object {
        const val ACTION_PLAY_ADHAN = "com.example.notifications.ACTION_PLAY_ADHAN"
        const val ACTION_STOP_ADHAN = "com.example.notifications.ACTION_STOP_ADHAN"
        const val ACTION_STOP_TEST_ADHAN = "com.example.notifications.ACTION_STOP_TEST_ADHAN"
        const val EXTRA_REMAINING_TEXT = "extra_remaining_text"
        const val EXTRA_OPEN_ADHAN_CARD = "extra_open_adhan_card"
        const val EXTRA_SESSION_ID = "extra_adhan_session_id"
        const val SERVICE_NOTIFICATION_ID = 9401
        const val SERVICE_TEST_NOTIFICATION_ID = 9405
        private const val DEFAULT_NOTIFICATION_ID = 2001
        private const val STOP_REQUEST_CODE = 9402
        private const val STOP_TEST_REQUEST_CODE = 9406
        private const val OPEN_CARD_REQUEST_CODE = 9407
        private const val OPEN_TEST_CARD_REQUEST_CODE = 9408
        private const val WAKE_LOCK_TAG = "velicham:adhan_playback"
        private const val ADHAN_WAKE_LOCK_TIMEOUT_MS = 4L * 60L * 1000L

        private val sessionIdGenerator = AtomicLong(1L)
        private val _activePlayback = MutableStateFlow<ActiveAdhanPlayback?>(null)
        val activePlayback: StateFlow<ActiveAdhanPlayback?> = _activePlayback.asStateFlow()

        fun isRealPrayerPlaying(): Boolean = _activePlayback.value?.let { !it.isTest } == true

        fun isTestPlaying(): Boolean = _activePlayback.value?.isTest == true

        /**
         * Dismisses the in-app active Adhan pop-up for the current session ("Keep listening")
         * while letting audio playback and the notification continue uninterrupted.
         */
        fun dismissCardForCurrentSession() {
            _activePlayback.update { current ->
                current?.copy(isCardDismissed = true)
            }
        }

        /**
         * Explicitly reopens the active Adhan card when the user taps the playback notification,
         * strictly without restarting or altering the running audio stream.
         */
        fun reopenCardForCurrentSession() {
            _activePlayback.update { current ->
                current?.copy(isCardDismissed = false)
            }
        }

        /**
         * Immediately stops the active Adhan playback session (from the in-app card or UI)
         * and clears the active playback notification.
         */
        fun stopPlayback(context: Context) {
            val isTest = _activePlayback.value?.isTest == true
            val stopIntent = Intent(context, AdhanPlaybackService::class.java).apply {
                action = if (isTest) ACTION_STOP_TEST_ADHAN else ACTION_STOP_ADHAN
            }
            val delivered = runCatching {
                context.startService(stopIntent) != null
            }.getOrDefault(false)
            if (!delivered) {
                runCatching {
                    context.stopService(Intent(context, AdhanPlaybackService::class.java))
                }
            }
            _activePlayback.value = null
            runCatching {
                val nm = NotificationManagerCompat.from(context)
                nm.cancel(if (isTest) SERVICE_TEST_NOTIFICATION_ID else SERVICE_NOTIFICATION_ID)
            }
        }

        fun stopIfRunning(context: Context) {
            _activePlayback.value = null
            runCatching {
                context.stopService(Intent(context, AdhanPlaybackService::class.java))
            }
            runCatching {
                val nm = NotificationManagerCompat.from(context)
                nm.cancel(SERVICE_NOTIFICATION_ID)
                nm.cancel(SERVICE_TEST_NOTIFICATION_ID)
            }
        }

        fun stopTestIfRunning(context: Context) {
            if (_activePlayback.value?.isTest == true) {
                _activePlayback.value = null
                runCatching {
                    context.stopService(Intent(context, AdhanPlaybackService::class.java))
                }
                runCatching {
                    NotificationManagerCompat.from(context).cancel(SERVICE_TEST_NOTIFICATION_ID)
                }
            }
        }

        internal fun seedActivePlaybackForTesting(playback: ActiveAdhanPlayback?) {
            _activePlayback.value = playback
        }

        internal fun resetStateForTesting() {
            _activePlayback.value = null
            sessionIdGenerator.set(1L)
        }
    }
}
