package com.example.notifications

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.model.AdhanSound

class AdhanPlaybackService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null
    private var activeNotificationId: Int = DEFAULT_NOTIFICATION_ID

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        AdhanSoundHelper.ensureAllChannels(this)

        if (intent?.action == ACTION_STOP_ADHAN) {
            stopPlaybackAndSelf()
            return START_NOT_STICKY
        }

        val prayerName = intent?.getStringExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME) ?: "Prayer"
        val timeText = intent?.getStringExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT).orEmpty()
        val cityLabel = intent?.getStringExtra(PrayerNotificationReceiver.EXTRA_CITY_LABEL).orEmpty()
        val remainingText = intent?.getStringExtra(EXTRA_REMAINING_TEXT).orEmpty().ifBlank { "Starts now" }
        val soundId = intent?.getStringExtra(PrayerNotificationReceiver.EXTRA_ADHAN_SOUND_ID)
        val sound = AdhanSound.fromId(soundId)
        val notificationId = intent?.getIntExtra(
            PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID,
            DEFAULT_NOTIFICATION_ID
        ) ?: DEFAULT_NOTIFICATION_ID
        activeNotificationId = notificationId

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, AdhanPlaybackService::class.java).apply {
            action = ACTION_STOP_ADHAN
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            STOP_REQUEST_CODE,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "$prayerName · $timeText"
        val body = buildString {
            append("Adhan playing (${sound.displayName}) · $remainingText")
            if (cityLabel.isNotBlank()) append(" · $cityLabel")
        }

        val foregroundNotification = NotificationCompat.Builder(this, AdhanSoundHelper.CHANNEL_ADHAN_PLAYBACK)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(contentPendingIntent)
            .addAction(0, getString(R.string.action_stop_adhan), stopPendingIntent)
            .build()

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        ServiceCompat.startForeground(this, SERVICE_NOTIFICATION_ID, foregroundNotification, fgsType)

        // Cancel duplicate static alert if present while Adhan notification is active
        runCatching { NotificationManagerCompat.from(this).cancel(notificationId) }

        val allowance = AdhanSoundHelper.evaluateAudioAllowance(this, respectDndAndSilent = true)
        if (!allowance.canPlayFullAdhan) {
            stopPlaybackAndSelf()
            return START_NOT_STICKY
        }

        startAdhanAudio(sound, prayerName, timeText, remainingText, cityLabel, contentPendingIntent)
        return START_NOT_STICKY
    }

    private fun startAdhanAudio(
        sound: AdhanSound,
        prayerName: String,
        timeText: String,
        remainingText: String,
        cityLabel: String,
        contentPendingIntent: PendingIntent
    ) {
        releasePlayer()
        requestAudioFocus()

        val resId = AdhanSoundHelper.fullRawResId(sound)
        val started = runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                val afd = resources.openRawResourceFd(resId)
                    ?: throw IllegalStateException("Adhan audio asset missing")
                afd.use {
                    setDataSource(it.fileDescriptor, it.startOffset, it.length)
                }
                setOnCompletionListener {
                    postCompletedPrayerSummary(
                        prayerName = prayerName,
                        timeText = timeText,
                        remainingText = remainingText,
                        cityLabel = cityLabel,
                        contentPendingIntent = contentPendingIntent
                    )
                    stopPlaybackAndSelf()
                }
                setOnErrorListener { _, _, _ ->
                    stopPlaybackAndSelf()
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = player
            true
        }.getOrDefault(false)

        if (!started) {
            stopPlaybackAndSelf()
        }
    }

    private fun postCompletedPrayerSummary(
        prayerName: String,
        timeText: String,
        remainingText: String,
        cityLabel: String,
        contentPendingIntent: PendingIntent
    ) {
        val body = buildString {
            append("Prayer time: $timeText · $remainingText")
            if (cityLabel.isNotBlank()) append(" · $cityLabel")
        }
        val summary = NotificationCompat.Builder(this, AdhanSoundHelper.CHANNEL_SILENT)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle("$prayerName · $timeText")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()
        runCatching {
            NotificationManagerCompat.from(this).notify(activeNotificationId, summary)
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
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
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
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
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

    private fun releasePlayer() {
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        abandonAudioFocus()
    }

    private fun stopPlaybackAndSelf() {
        releasePlayer()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        releasePlayer()
        super.onDestroy()
    }

    companion object {
        const val ACTION_PLAY_ADHAN = "com.example.notifications.ACTION_PLAY_ADHAN"
        const val ACTION_STOP_ADHAN = "com.example.notifications.ACTION_STOP_ADHAN"
        const val EXTRA_REMAINING_TEXT = "extra_remaining_text"
        private const val SERVICE_NOTIFICATION_ID = 9401
        private const val DEFAULT_NOTIFICATION_ID = 2001
        private const val STOP_REQUEST_CODE = 9402

        fun stopIfRunning(context: Context) {
            runCatching {
                context.stopService(Intent(context, AdhanPlaybackService::class.java))
            }
        }
    }
}
