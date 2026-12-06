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
    const val CHANNEL_ADHAN_PLAYBACK = "velicham_adhan_playback_v4"
    private const val LEGACY_CHANNEL_ADHAN_PLAYBACK_V3 = "velicham_adhan_playback_v3"
    const val CHANNEL_DAILY_REMINDER = "velicham_daily_reminder_v1"
    const val CHANNEL_ADHKAR_REMINDER = "velicham_adhkar_reminder_v1"
    const val CHANNEL_RAMADAN_REMINDER = "velicham_ramadan_reminder_v1"
    const val CHANNEL_JUMUAH_REMINDER = "velicham_jumuah_reminder_v1"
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
        val loc = com.example.localization.AppLocaleManager.localizedContextFromSaved(context)

        fun upsertChannel(
            id: String,
            name: String,
            desc: String,
            create: () -> NotificationChannel
        ) {
            val existing = manager.getNotificationChannel(id)
            if (existing == null) {
                manager.createNotificationChannel(create())
            } else if (existing.name?.toString() != name || existing.description != desc) {
                existing.name = name
                existing.description = desc
                manager.createNotificationChannel(existing)
            }
        }

        // 1. Short Adhan channels (one per Adhan sound because channel sound URI is immutable once created)
        val notifAudioAttrs = AudioAttributes.Builder()
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .build()

        AdhanSound.entries.forEach { sound ->
            val id = shortChannelId(sound)
            val name = "${loc.getString(R.string.notification_channel_short_adhan_name)} · ${sound.displayName}"
            val desc = loc.getString(R.string.notification_channel_short_adhan_desc)
            upsertChannel(id, name, desc) {
                NotificationChannel(id, name, NotificationManager.IMPORTANCE_HIGH).apply {
                    description = desc
                    setSound(rawUri(context, shortRawResId(sound)), notifAudioAttrs)
                    enableVibration(true)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
            }
        }

        // 2. Full Adhan alert channel (sound handled cleanly by AdhanPlaybackService MediaPlayer)
        run {
            val name = loc.getString(R.string.notification_channel_full_adhan_name)
            val desc = loc.getString(R.string.notification_channel_full_adhan_desc)
            upsertChannel(CHANNEL_FULL_ADHAN, name, desc) {
                NotificationChannel(CHANNEL_FULL_ADHAN, name, NotificationManager.IMPORTANCE_HIGH).apply {
                    description = desc
                    setSound(null, null)
                    enableVibration(true)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
            }
        }

        // 3. Adhan active playback foreground service channel (IMPORTANCE_HIGH for heads-up banner;
        // silent channel audio because AdhanPlaybackService MediaPlayer is the single audio stream)
        run {
            runCatching { manager.deleteNotificationChannel(LEGACY_CHANNEL_ADHAN_PLAYBACK_V3) }
            val name = loc.getString(R.string.notification_channel_adhan_playback_name)
            val desc = loc.getString(R.string.notification_channel_adhan_playback_desc)
            upsertChannel(CHANNEL_ADHAN_PLAYBACK, name, desc) {
                NotificationChannel(CHANNEL_ADHAN_PLAYBACK, name, NotificationManager.IMPORTANCE_HIGH).apply {
                    description = desc
                    setSound(null, null)
                    enableVibration(true)
                    setShowBadge(false)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
            }
        }

        // 4. Pre-prayer reminder channel
        run {
            val name = loc.getString(R.string.notification_channel_pre_prayer_name)
            val desc = loc.getString(R.string.notification_channel_pre_prayer_desc)
            upsertChannel(CHANNEL_PRE_PRAYER, name, desc) {
                NotificationChannel(CHANNEL_PRE_PRAYER, name, NotificationManager.IMPORTANCE_HIGH).apply {
                    description = desc
                    enableVibration(true)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
            }
        }

        // 4b. Wudu & Prayer Preparation channel
        run {
            val name = loc.getString(R.string.notification_channel_prep_wudu_name)
            val desc = loc.getString(R.string.notification_channel_prep_wudu_desc)
            upsertChannel(CHANNEL_PREP_WUDU, name, desc) {
                NotificationChannel(CHANNEL_PREP_WUDU, name, NotificationManager.IMPORTANCE_HIGH).apply {
                    description = desc
                    enableVibration(true)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
            }
        }

        // 5. Silent prayer alert channel
        run {
            val name = loc.getString(R.string.notification_channel_silent_name)
            val desc = loc.getString(R.string.notification_channel_silent_desc)
            upsertChannel(CHANNEL_SILENT, name, desc) {
                NotificationChannel(CHANNEL_SILENT, name, NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = desc
                    setSound(null, null)
                    enableVibration(false)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
            }
        }

        // 6. Daily Islamic reminder channel
        run {
            val name = loc.getString(R.string.notification_channel_daily_reminder_name)
            val desc = loc.getString(R.string.notification_channel_daily_reminder_desc)
            upsertChannel(CHANNEL_DAILY_REMINDER, name, desc) {
                NotificationChannel(CHANNEL_DAILY_REMINDER, name, NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = desc
                    enableVibration(true)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
            }
        }

        // 7. Adhkar Morning & Evening reminder channel
        run {
            val name = loc.getString(R.string.notification_channel_adhkar_name)
            val desc = loc.getString(R.string.notification_channel_adhkar_desc)
            upsertChannel(CHANNEL_ADHKAR_REMINDER, name, desc) {
                NotificationChannel(CHANNEL_ADHKAR_REMINDER, name, NotificationManager.IMPORTANCE_HIGH).apply {
                    description = desc
                    enableVibration(true)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
            }
        }

        // 8. Ramadan Suhoor, Iftar & Last 10 Nights channel
        run {
            val name = loc.getString(R.string.notification_channel_ramadan_name)
            val desc = loc.getString(R.string.notification_channel_ramadan_desc)
            upsertChannel(CHANNEL_RAMADAN_REMINDER, name, desc) {
                NotificationChannel(CHANNEL_RAMADAN_REMINDER, name, NotificationManager.IMPORTANCE_HIGH).apply {
                    description = desc
                    enableVibration(true)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
            }
        }

        // 8b. Optional Friday Jumu'ah Khutbah reminder channel
        run {
            val name = loc.getString(R.string.notification_channel_jumuah_name)
            val desc = loc.getString(R.string.notification_channel_jumuah_desc)
            upsertChannel(CHANNEL_JUMUAH_REMINDER, name, desc) {
                NotificationChannel(CHANNEL_JUMUAH_REMINDER, name, NotificationManager.IMPORTANCE_HIGH).apply {
                    description = desc
                    enableVibration(true)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
            }
        }

        // 9. Quran recitation media playback channel
        run {
            val name = loc.getString(R.string.notification_channel_quran_media_name)
            val desc = loc.getString(R.string.notification_channel_quran_media_desc)
            upsertChannel(CHANNEL_QURAN_MEDIA, name, desc) {
                NotificationChannel(CHANNEL_QURAN_MEDIA, name, NotificationManager.IMPORTANCE_LOW).apply {
                    description = desc
                    setSound(null, null)
                    enableVibration(false)
                    setShowBadge(false)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
            }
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

    fun inspectChannel(context: Context, channelId: String): NotificationChannelDiagnostic {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            val appEnabled = androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
            return NotificationChannelDiagnostic(
                channelId = channelId,
                channelName = "Prayer Notifications",
                isEnabled = appEnabled,
                importance = if (appEnabled) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_NONE,
                isMutedBySystem = !appEnabled
            )
        }
        ensureAllChannels(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return NotificationChannelDiagnostic(
                channelId = channelId,
                channelName = channelId,
                isEnabled = true,
                importance = NotificationManager.IMPORTANCE_HIGH,
                isMutedBySystem = false
            )
        val channel = manager.getNotificationChannel(channelId)
            ?: return NotificationChannelDiagnostic(
                channelId = channelId,
                channelName = channelId,
                isEnabled = true,
                importance = NotificationManager.IMPORTANCE_HIGH,
                isMutedBySystem = false
            )
        val enabled = channel.importance != NotificationManager.IMPORTANCE_NONE
        return NotificationChannelDiagnostic(
            channelId = channel.id,
            channelName = channel.name?.toString().orEmpty().ifBlank { channel.id },
            isEnabled = enabled,
            importance = channel.importance,
            isMutedBySystem = !enabled
        )
    }

    fun isPlaybackChannelEnabled(context: Context): Boolean {
        val appEnabled = androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (!appEnabled) return false
        return inspectChannel(context, CHANNEL_ADHAN_PLAYBACK).isEnabled
    }

    fun channelIdForPrayerConfig(
        mode: PrayerAlertMode,
        sound: AdhanSound
    ): String = when (mode) {
        PrayerAlertMode.FULL_ADHAN, PrayerAlertMode.SHORT_ADHAN -> CHANNEL_ADHAN_PLAYBACK
        PrayerAlertMode.SILENT, PrayerAlertMode.OFF -> CHANNEL_SILENT
    }

    fun inspectPrayerChannelsHealth(
        context: Context,
        preferences: com.example.domain.model.UserPreferences
    ): PrayerChannelsHealth {
        val appNotificationsEnabled = androidx.core.app.NotificationManagerCompat.from(context)
            .areNotificationsEnabled()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return PrayerChannelsHealth(
                areAppNotificationsEnabled = appNotificationsEnabled,
                allActiveChannelsEnabled = appNotificationsEnabled,
                blockedChannelIds = emptyList(),
                blockedChannelNames = emptyList(),
                primaryBlockedChannelId = null
            )
        }
        ensureAllChannels(context)
        val checkedIds = linkedSetOf<String>()
        com.example.domain.model.PrayerName.entries.forEach { prayer ->
            val mode = preferences.alertModeFor(prayer)
            if (mode != PrayerAlertMode.OFF) {
                val sound = preferences.adhanSoundFor(prayer)
                checkedIds.add(channelIdForPrayerConfig(mode, sound))
                if (mode == PrayerAlertMode.FULL_ADHAN) {
                    checkedIds.add(CHANNEL_FULL_ADHAN)
                }
            }
        }
        if (checkedIds.isEmpty()) {
            checkedIds.add(shortChannelId(preferences.selectedAdhanSound))
        }
        if (preferences.jumuahReminder.enabled) {
            checkedIds.add(CHANNEL_JUMUAH_REMINDER)
        }
        if (preferences.prepReminderEnabled) {
            checkedIds.add(CHANNEL_PREP_WUDU)
        }

        val diagnostics = checkedIds.map { inspectChannel(context, it) }
        val blocked = diagnostics.filter { !it.isEnabled }
        return PrayerChannelsHealth(
            areAppNotificationsEnabled = appNotificationsEnabled,
            allActiveChannelsEnabled = appNotificationsEnabled && blocked.isEmpty(),
            blockedChannelIds = blocked.map { it.channelId },
            blockedChannelNames = blocked.map { it.channelName },
            primaryBlockedChannelId = blocked.firstOrNull()?.channelId
        )
    }
}

data class NotificationChannelDiagnostic(
    val channelId: String,
    val channelName: String,
    val isEnabled: Boolean,
    val importance: Int,
    val isMutedBySystem: Boolean
)

data class PrayerChannelsHealth(
    val areAppNotificationsEnabled: Boolean = true,
    val allActiveChannelsEnabled: Boolean = true,
    val blockedChannelIds: List<String> = emptyList(),
    val blockedChannelNames: List<String> = emptyList(),
    val primaryBlockedChannelId: String? = null
)

