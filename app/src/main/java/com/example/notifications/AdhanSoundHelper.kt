package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentResolver
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import com.example.R
import com.example.domain.model.AdhanSound
import com.example.domain.model.PrayerAlertMode
import java.time.Duration

enum class AudioAllowanceReason {
    ALLOWED,
    DND_ACTIVE,
    RINGER_SILENT,
    RINGER_VIBRATE
}

data class AudioAllowance(
    val canPlayFullAdhan: Boolean,
    val canPlayShortSound: Boolean,
    val reason: AudioAllowanceReason
)

object AdhanSoundHelper {

    const val CHANNEL_FULL_ADHAN = "velicham_full_adhan_v2"
    const val CHANNEL_PRE_PRAYER = "velicham_pre_prayer_v2"
    const val CHANNEL_PREP_WUDU = "velicham_prep_wudu_v1"
    const val CHANNEL_SILENT = "velicham_silent_prayer_v2"
    const val CHANNEL_ADHAN_PLAYBACK = "velicham_adhan_playback_v2"
    const val CHANNEL_DAILY_REMINDER = "velicham_daily_reminder_v1"
    const val CHANNEL_QURAN_MEDIA = "velicham_quran_media_v1"
    private const val CHANNEL_SHORT_ADHAN_PREFIX = "velicham_short_adhan_v2_"

    fun shortChannelId(sound: AdhanSound): String = "$CHANNEL_SHORT_ADHAN_PREFIX${sound.id}"

    fun fullRawResId(sound: AdhanSound): Int = when (sound) {
        AdhanSound.MISHARY_AL_AFASY -> R.raw.adhan_mishary_full
        AdhanSound.NASSER_AL_QATAMI -> R.raw.adhan_qatami_full
        AdhanSound.AHMED_AL_IMADI -> R.raw.adhan_imadi_full
        AdhanSound.MAJED_AL_HAMATHANI -> R.raw.adhan_hamathani_full
    }

    fun shortRawResId(sound: AdhanSound): Int = when (sound) {
        AdhanSound.MISHARY_AL_AFASY -> R.raw.adhan_mishary_short
        AdhanSound.NASSER_AL_QATAMI -> R.raw.adhan_qatami_short
        AdhanSound.AHMED_AL_IMADI -> R.raw.adhan_imadi_short
        AdhanSound.MAJED_AL_HAMATHANI -> R.raw.adhan_hamathani_short
    }

    fun rawUri(context: Context, resId: Int): Uri {
        return Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/$resId")
    }

    fun ensureAllChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        // 1. Short Adhan channels (one per Adhan sound because channel sound URI is immutable once created)
        val notifAudioAttrs = AudioAttributes.Builder()
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .build()

        AdhanSound.entries.forEach { sound ->
            val id = shortChannelId(sound)
            if (manager.getNotificationChannel(id) == null) {
                val channel = NotificationChannel(
                    id,
                    "${context.getString(R.string.notification_channel_short_adhan_name)} · ${sound.displayName}",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.notification_channel_short_adhan_desc)
                    setSound(rawUri(context, shortRawResId(sound)), notifAudioAttrs)
                    enableVibration(true)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
                manager.createNotificationChannel(channel)
            }
        }

        // 2. Full Adhan alert channel (sound handled cleanly by AdhanPlaybackService MediaPlayer)
        if (manager.getNotificationChannel(CHANNEL_FULL_ADHAN) == null) {
            val channel = NotificationChannel(
                CHANNEL_FULL_ADHAN,
                context.getString(R.string.notification_channel_full_adhan_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_full_adhan_desc)
                setSound(null, null)
                enableVibration(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }

        // 3. Adhan active playback foreground service channel
        if (manager.getNotificationChannel(CHANNEL_ADHAN_PLAYBACK) == null) {
            val channel = NotificationChannel(
                CHANNEL_ADHAN_PLAYBACK,
                context.getString(R.string.notification_channel_adhan_playback_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notification_channel_adhan_playback_desc)
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }

        // 4. Pre-prayer reminder channel
        if (manager.getNotificationChannel(CHANNEL_PRE_PRAYER) == null) {
            val channel = NotificationChannel(
                CHANNEL_PRE_PRAYER,
                context.getString(R.string.notification_channel_pre_prayer_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_pre_prayer_desc)
                enableVibration(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }

        // 4b. Wudu & Prayer Preparation channel
        if (manager.getNotificationChannel(CHANNEL_PREP_WUDU) == null) {
            val channel = NotificationChannel(
                CHANNEL_PREP_WUDU,
                context.getString(R.string.notification_channel_prep_wudu_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_prep_wudu_desc)
                enableVibration(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }

        // 5. Silent prayer alert channel
        if (manager.getNotificationChannel(CHANNEL_SILENT) == null) {
            val channel = NotificationChannel(
                CHANNEL_SILENT,
                context.getString(R.string.notification_channel_silent_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_silent_desc)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }

        // 6. Daily Islamic reminder channel
        if (manager.getNotificationChannel(CHANNEL_DAILY_REMINDER) == null) {
            val channel = NotificationChannel(
                CHANNEL_DAILY_REMINDER,
                context.getString(R.string.notification_channel_daily_reminder_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_daily_reminder_desc)
                enableVibration(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }

        // 7. Quran recitation media playback channel
        if (manager.getNotificationChannel(CHANNEL_QURAN_MEDIA) == null) {
            val channel = NotificationChannel(
                CHANNEL_QURAN_MEDIA,
                context.getString(R.string.notification_channel_quran_media_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notification_channel_quran_media_desc)
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun evaluateAudioAllowance(
        context: Context,
        respectDndAndSilent: Boolean = true
    ): AudioAllowance {
        val notifManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

        val dndActive = notifManager != null &&
            notifManager.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        val ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL

        if (respectDndAndSilent) {
            if (dndActive) {
                return AudioAllowance(
                    canPlayFullAdhan = false,
                    canPlayShortSound = false,
                    reason = AudioAllowanceReason.DND_ACTIVE
                )
            }
            if (ringerMode == AudioManager.RINGER_MODE_SILENT) {
                return AudioAllowance(
                    canPlayFullAdhan = false,
                    canPlayShortSound = false,
                    reason = AudioAllowanceReason.RINGER_SILENT
                )
            }
            if (ringerMode == AudioManager.RINGER_MODE_VIBRATE) {
                return AudioAllowance(
                    canPlayFullAdhan = false,
                    canPlayShortSound = false,
                    reason = AudioAllowanceReason.RINGER_VIBRATE
                )
            }
        }

        return AudioAllowance(
            canPlayFullAdhan = true,
            canPlayShortSound = true,
            reason = AudioAllowanceReason.ALLOWED
        )
    }

    fun channelIdFor(
        mode: PrayerAlertMode,
        sound: AdhanSound,
        isPrePrayer: Boolean,
        allowance: AudioAllowance,
        isWuduPrep: Boolean = false
    ): String {
        if (isWuduPrep) {
            return if (allowance.canPlayShortSound) CHANNEL_PREP_WUDU else CHANNEL_SILENT
        }
        if (isPrePrayer) {
            return if (allowance.canPlayShortSound) CHANNEL_PRE_PRAYER else CHANNEL_SILENT
        }
        return when (mode) {
            PrayerAlertMode.FULL_ADHAN -> if (allowance.canPlayFullAdhan) CHANNEL_FULL_ADHAN else CHANNEL_SILENT
            PrayerAlertMode.SHORT_ADHAN -> if (allowance.canPlayShortSound) shortChannelId(sound) else CHANNEL_SILENT
            PrayerAlertMode.SILENT, PrayerAlertMode.OFF -> CHANNEL_SILENT
        }
    }

    fun formatRemainingTime(duration: Duration): String {
        val totalSeconds = duration.seconds.coerceAtLeast(0L)
        if (totalSeconds < 60L) {
            return if (totalSeconds <= 15L) "Starts now" else "${totalSeconds}s remaining"
        }
        val totalMinutes = (totalSeconds + 30L) / 60L
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return when {
            hours > 0L && mins > 0L -> "${hours}h ${mins}m remaining"
            hours > 0L -> "${hours}h remaining"
            else -> "$mins min remaining"
        }
    }

    fun formatCompactCountdown(duration: Duration): String {
        val totalSeconds = duration.seconds.coerceAtLeast(0L)
        if (totalSeconds < 60L) {
            return if (totalSeconds <= 15L) "Now" else "${totalSeconds}s"
        }
        val totalMinutes = (totalSeconds + 30L) / 60L
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return when {
            hours > 0L && mins > 0L -> "${hours}h ${mins}m"
            hours > 0L -> "${hours}h"
            else -> "$mins min"
        }
    }
}
