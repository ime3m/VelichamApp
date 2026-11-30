package com.example.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.model.AdhanSound
import com.example.domain.model.PrayerAlertMode
import com.example.domain.model.PrayerName
import java.time.Duration
import java.time.Instant

data class PrayerNotificationCopy(
    val title: String,
    val body: String,
    val remainingSummary: String,
    val showCountdownChronometer: Boolean
)

object PrayerNotificationCopyBuilder {

    fun buildCopy(
        prayerName: String,
        formattedPrayerTime: String,
        prayerEpochMs: Long,
        nowEpochMs: Long,
        isPrePrayer: Boolean,
        nextPrayerName: String?,
        nextPrayerEpochMs: Long,
        cityLabel: String,
        silencedNote: String? = null,
        isWuduPrep: Boolean = false
    ): PrayerNotificationCopy {
        val untilPrayer = Duration.ofMillis((prayerEpochMs - nowEpochMs).coerceAtLeast(0L))
        val untilPrayerCompact = AdhanSoundHelper.formatCompactCountdown(untilPrayer)
        val untilPrayerFull = AdhanSoundHelper.formatRemainingTime(untilPrayer)

        if (isWuduPrep) {
            val wuduTitle = if (untilPrayer.seconds > 15L) {
                "Perform Wudu · Prepare for $prayerName ($untilPrayerCompact)"
            } else {
                "Perform Wudu · Prepare for $prayerName"
            }
            val wuduBody = buildString {
                append("Perform Wudu and prepare for $prayerName ($formattedPrayerTime")
                if (untilPrayer.seconds > 15L) {
                    append(" · $untilPrayerFull")
                }
                append(")")
                if (cityLabel.isNotBlank()) {
                    append(" · $cityLabel")
                }
                if (!silencedNote.isNullOrBlank()) {
                    append(" ($silencedNote)")
                }
            }
            return PrayerNotificationCopy(
                title = wuduTitle,
                body = wuduBody,
                remainingSummary = if (untilPrayer.seconds > 15L) untilPrayerFull else "Starts soon",
                showCountdownChronometer = prayerEpochMs > nowEpochMs
            )
        }

        val nextRemainingText = if (!nextPrayerName.isNullOrBlank() && nextPrayerEpochMs > nowEpochMs) {
            val untilNext = Duration.ofMillis(nextPrayerEpochMs - nowEpochMs)
            "$nextPrayerName in ${AdhanSoundHelper.formatCompactCountdown(untilNext)}"
        } else {
            null
        }

        val remainingSummary = when {
            isPrePrayer && untilPrayer.seconds > 15L -> untilPrayerFull
            nextRemainingText != null -> "Starts now · Next: $nextRemainingText"
            else -> "Starts now (0m remaining)"
        }

        val title = if (isPrePrayer && untilPrayer.seconds > 15L) {
            "$prayerName in $untilPrayerCompact · $formattedPrayerTime"
        } else {
            "It is time for $prayerName · $formattedPrayerTime"
        }

        val body = buildString {
            append("$prayerName: $formattedPrayerTime")
            append(" · ")
            append(remainingSummary)
            if (cityLabel.isNotBlank()) {
                append(" · ")
                append(cityLabel)
            }
            if (!silencedNote.isNullOrBlank()) {
                append(" ($silencedNote)")
            }
        }

        return PrayerNotificationCopy(
            title = title,
            body = body,
            remainingSummary = remainingSummary,
            showCountdownChronometer = isPrePrayer && prayerEpochMs > nowEpochMs
        )
    }
}

class PrayerNotificationReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        AdhanSoundHelper.ensureAllChannels(context)

        if (intent.action == ACTION_MIDNIGHT_ROLLOVER) {
            val savedPrefs = NotificationStateStore.loadPreferencesSnapshot(context)
            if (savedPrefs != null) {
                PrayerNotificationScheduler(context).syncSchedule(
                    preferences = savedPrefs,
                    reason = "midnight_rollover",
                    forceReschedule = true
                )
            }
            return
        }

        val prayerName = intent.getStringExtra(EXTRA_PRAYER_NAME) ?: return
        val prayerEnumName = intent.getStringExtra(EXTRA_PRAYER_ENUM)
        val prayer = prayerEnumName?.let { runCatching { PrayerName.valueOf(it) }.getOrNull() }
        val cityLabel = intent.getStringExtra(EXTRA_CITY_LABEL).orEmpty()
        val timeText = intent.getStringExtra(EXTRA_TIME_TEXT).orEmpty()
        val isPrePrayer = intent.getBooleanExtra(EXTRA_IS_PRE_PRAYER, false)
        val isWuduPrep = intent.getBooleanExtra(EXTRA_IS_WUDU_PREP, false)
        val isTestNotification = intent.getBooleanExtra(EXTRA_IS_TEST, false)
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 1001)
        val triggerEpochMs = intent.getLongExtra(EXTRA_TRIGGER_EPOCH_MS, 0L)
        val prayerEpochMs = intent.getLongExtra(EXTRA_PRAYER_EPOCH_MS, 0L)
        val nextPrayerName = intent.getStringExtra(EXTRA_NEXT_PRAYER_NAME)
        val nextPrayerEpochMs = intent.getLongExtra(EXTRA_NEXT_PRAYER_EPOCH_MS, 0L)
        val intentVersion = intent.getLongExtra(EXTRA_SCHEDULE_VERSION, -1L)
        val eventKey = intent.getStringExtra(EXTRA_EVENT_KEY).orEmpty()
        val rawAlertMode = intent.getStringExtra(EXTRA_ALERT_MODE)
        val soundId = intent.getStringExtra(EXTRA_ADHAN_SOUND_ID)

        val nowMs = Instant.now().toEpochMilli()

        if (!isTestNotification) {
            // 1. Reject outdated schedule triggers (e.g., after location/method/timezone change)
            val activeVersion = NotificationStateStore.currentScheduleVersion(context)
            if (intentVersion <= 0L || intentVersion != activeVersion) {
                return
            }

            // 2. Verify live saved preferences still allow this prayer or Wudu preparation reminder
            val currentPrefs = NotificationStateStore.loadPreferencesSnapshot(context) ?: return
            if (isWuduPrep) {
                if (!currentPrefs.prepReminderEnabled) return
                if (prayer != null && !currentPrefs.prepEnabledPrayers.contains(prayer)) return
            } else {
                if (!currentPrefs.notificationsEnabled) return
                val resolvedMode = if (prayer != null) {
                    currentPrefs.alertModeFor(prayer)
                } else {
                    runCatching { PrayerAlertMode.valueOf(rawAlertMode.orEmpty()) }
                        .getOrDefault(PrayerAlertMode.SHORT_ADHAN)
                }
                if (resolvedMode == PrayerAlertMode.OFF) return
            }

            // 3. Reject premature or overly stale triggers (>20 minutes late or past prayer for pre-prayer)
            if (triggerEpochMs > 0L) {
                if (nowMs < triggerEpochMs - 30_000L) {
                    PrayerNotificationScheduler(context).syncSchedule(
                        preferences = currentPrefs,
                        reason = "clock_skew_backwards",
                        forceReschedule = true
                    )
                    return
                }
                if (nowMs - triggerEpochMs > STALE_TRIGGER_TOLERANCE_MS) {
                    return
                }
            }
            if ((isPrePrayer || isWuduPrep) && prayerEpochMs > 0L && nowMs >= prayerEpochMs) {
                return
            }

            // 4. Prevent duplicate deliveries for the same prayer occurrence
            if (eventKey.isNotBlank() && !NotificationStateStore.markEventDeliveredIfNew(context, eventKey, nowMs)) {
                return
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val currentPrefs = NotificationStateStore.loadPreferencesSnapshot(context)
        val respectDnd = currentPrefs?.respectDndAndSilentMode ?: true
        val sound = currentPrefs?.selectedAdhanSound ?: AdhanSound.fromId(soundId)
        val alertMode = if (isTestNotification) {
            runCatching { PrayerAlertMode.valueOf(rawAlertMode.orEmpty()) }
                .getOrDefault(PrayerAlertMode.SHORT_ADHAN)
        } else if (prayer != null && currentPrefs != null) {
            currentPrefs.alertModeFor(prayer)
        } else {
            runCatching { PrayerAlertMode.valueOf(rawAlertMode.orEmpty()) }
                .getOrDefault(PrayerAlertMode.SHORT_ADHAN)
        }

        val allowance = AdhanSoundHelper.evaluateAudioAllowance(context, respectDndAndSilent = respectDnd)
        val silencedNote = when {
            alertMode == PrayerAlertMode.SILENT || isPrePrayer || isWuduPrep -> null
            allowance.reason == AudioAllowanceReason.DND_ACTIVE -> "Quiet in Do Not Disturb"
            allowance.reason == AudioAllowanceReason.RINGER_SILENT -> "Quiet in Silent mode"
            allowance.reason == AudioAllowanceReason.RINGER_VIBRATE -> "Quiet in Vibrate mode"
            else -> null
        }

        val copy = PrayerNotificationCopyBuilder.buildCopy(
            prayerName = prayerName,
            formattedPrayerTime = timeText.ifBlank { "Now" },
            prayerEpochMs = if (prayerEpochMs > 0L) prayerEpochMs else nowMs,
            nowEpochMs = nowMs,
            isPrePrayer = isPrePrayer,
            nextPrayerName = nextPrayerName,
            nextPrayerEpochMs = nextPrayerEpochMs,
            cityLabel = cityLabel,
            silencedNote = silencedNote,
            isWuduPrep = isWuduPrep
        )

        // If Full Adhan audio is selected and allowed by DND/ringer settings, start ForegroundService
        if (!isPrePrayer && !isWuduPrep && alertMode == PrayerAlertMode.FULL_ADHAN && allowance.canPlayFullAdhan) {
            val serviceIntent = Intent(context, AdhanPlaybackService::class.java).apply {
                action = AdhanPlaybackService.ACTION_PLAY_ADHAN
                putExtra(EXTRA_PRAYER_NAME, prayerName)
                putExtra(EXTRA_CITY_LABEL, cityLabel)
                putExtra(EXTRA_TIME_TEXT, timeText)
                putExtra(EXTRA_ADHAN_SOUND_ID, sound.id)
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(AdhanPlaybackService.EXTRA_REMAINING_TEXT, copy.remainingSummary)
            }
            val startedService = runCatching {
                ContextCompat.startForegroundService(context, serviceIntent)
                true
            }.getOrDefault(false)
            if (startedService) {
                return
            }
            // Fallback below to Short Adhan / silent notification if background FGS blocked
        }

        val effectiveMode = if (alertMode == PrayerAlertMode.FULL_ADHAN) {
            PrayerAlertMode.SHORT_ADHAN
        } else {
            alertMode
        }
        val channelId = AdhanSoundHelper.channelIdFor(
            mode = effectiveMode,
            sound = sound,
            isPrePrayer = isPrePrayer,
            allowance = allowance,
            isWuduPrep = isWuduPrep
        )

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(copy.title)
            .setContentText(copy.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(copy.body))
            .setPriority(
                if (effectiveMode == PrayerAlertMode.SILENT) {
                    NotificationCompat.PRIORITY_DEFAULT
                } else {
                    NotificationCompat.PRIORITY_HIGH
                }
            )
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)

        if (copy.showCountdownChronometer) {
            builder
                .setWhen(prayerEpochMs)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        } else if (prayerEpochMs > 0L) {
            builder.setWhen(prayerEpochMs).setShowWhen(true)
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }

    companion object {
        const val ACTION_PRAYER_ALERT = "com.example.notifications.ACTION_PRAYER_ALERT"
        const val ACTION_MIDNIGHT_ROLLOVER = "com.example.notifications.ACTION_MIDNIGHT_ROLLOVER"
        const val EXTRA_PRAYER_NAME = "extra_prayer_name"
        const val EXTRA_PRAYER_ENUM = "extra_prayer_enum"
        const val EXTRA_CITY_LABEL = "extra_city_label"
        const val EXTRA_TIME_TEXT = "extra_time_text"
        const val EXTRA_LEAD_MINUTES = "extra_lead_minutes"
        const val EXTRA_IS_PRE_PRAYER = "extra_is_pre_prayer"
        const val EXTRA_IS_WUDU_PREP = "extra_is_wudu_prep"
        const val EXTRA_IS_TEST = "extra_is_test"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_SCHEDULE_VERSION = "extra_schedule_version"
        const val EXTRA_EVENT_KEY = "extra_event_key"
        const val EXTRA_TRIGGER_EPOCH_MS = "extra_trigger_epoch_ms"
        const val EXTRA_PRAYER_EPOCH_MS = "extra_prayer_epoch_ms"
        const val EXTRA_NEXT_PRAYER_NAME = "extra_next_prayer_name"
        const val EXTRA_NEXT_PRAYER_EPOCH_MS = "extra_next_prayer_epoch_ms"
        const val EXTRA_ALERT_MODE = "extra_alert_mode"
        const val EXTRA_ADHAN_SOUND_ID = "extra_adhan_sound_id"

        private const val STALE_TRIGGER_TOLERANCE_MS = 20L * 60L * 1000L

        fun ensureChannel(context: Context) {
            AdhanSoundHelper.ensureAllChannels(context)
        }
    }
}
