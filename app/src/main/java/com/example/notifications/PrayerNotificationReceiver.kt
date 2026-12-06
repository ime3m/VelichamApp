package com.example.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.model.AdhanSound
import com.example.domain.model.PrayerAlertMode
import com.example.domain.model.PrayerName
import com.example.domain.model.PrepReminderStyle
import com.example.localization.AppLocaleManager
import com.example.widgets.WidgetUpdateCoordinator
import java.time.Duration
import java.time.Instant

import android.graphics.Bitmap

data class PrayerNotificationCopy(
    val title: String,
    val body: String,
    val remainingSummary: String,
    val showCountdownChronometer: Boolean,
    val subText: String? = null,
    val expandedSummary: String = body
)

object PrayerNotificationCopyBuilder {

    fun localizedPrayerName(context: Context, prayer: PrayerName): String = when (prayer) {
        PrayerName.FAJR -> context.getString(R.string.prayer_fajr)
        PrayerName.DHUHR -> context.getString(R.string.prayer_dhuhr)
        PrayerName.ASR -> context.getString(R.string.prayer_asr)
        PrayerName.MAGHRIB -> context.getString(R.string.prayer_maghrib)
        PrayerName.ISHA -> context.getString(R.string.prayer_isha)
    }

    fun localizePrayerLabelIfKnown(context: Context, rawName: String?): String? {
        if (rawName.isNullOrBlank()) return rawName
        val match = PrayerName.entries.firstOrNull {
            it.displayName.equals(rawName.trim(), ignoreCase = true) ||
                it.name.equals(rawName.trim(), ignoreCase = true)
        }
        return if (match != null) localizedPrayerName(context, match) else rawName
    }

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
        isWuduPrep: Boolean = false,
        prepStyle: PrepReminderStyle = PrepReminderStyle.WUDU,
        nextPrayerTimeText: String? = null,
        localizedContext: Context? = null
    ): PrayerNotificationCopy {
        val untilPrayer = Duration.ofMillis((prayerEpochMs - nowEpochMs).coerceAtLeast(0L))
        val untilPrayerCompact = AdhanSoundHelper.formatCompactCountdown(untilPrayer)
        val untilPrayerFull = AdhanSoundHelper.formatRemainingTime(untilPrayer)
        val cleanLocation = cityLabel.trim().takeIf { it.isNotBlank() }

        if (isWuduPrep) {
            val isWudu = prepStyle == PrepReminderStyle.WUDU
            val wuduVerb = if (isWudu) {
                localizedContext?.getString(R.string.notif_perform_wudu) ?: "Perform Wudu"
            } else {
                localizedContext?.getString(R.string.notif_prepare) ?: "Prepare"
            }
            val wuduTitle = when {
                untilPrayer.seconds > 15L -> "$prayerName · $wuduVerb ($untilPrayerCompact)"
                else -> "$prayerName · $wuduVerb"
            }
            val wuduBody = buildString {
                if (localizedContext == null) {
                    if (isWudu) {
                        append("Perform Wudu and prepare for $prayerName ($formattedPrayerTime")
                    } else {
                        append("Get ready for $prayerName prayer ($formattedPrayerTime")
                    }
                } else {
                    append("$wuduVerb · $prayerName ($formattedPrayerTime")
                }
                if (untilPrayer.seconds > 15L) {
                    append(" · $untilPrayerFull")
                }
                append(")")
                if (cleanLocation != null) {
                    append(" · $cleanLocation")
                }
                if (!silencedNote.isNullOrBlank()) {
                    append(" · $silencedNote")
                }
            }
            return PrayerNotificationCopy(
                title = wuduTitle,
                body = wuduBody,
                remainingSummary = if (untilPrayer.seconds > 15L) untilPrayerFull else "Starts soon",
                showCountdownChronometer = prayerEpochMs > nowEpochMs,
                subText = cleanLocation,
                expandedSummary = wuduBody
            )
        }

        if (isPrePrayer && untilPrayer.seconds > 15L) {
            val title = "$prayerName in $untilPrayerCompact · $formattedPrayerTime"
            val body = buildString {
                append("$prayerName: $formattedPrayerTime · $untilPrayerFull")
                if (cleanLocation != null) {
                    append(" · $cleanLocation")
                }
                if (!silencedNote.isNullOrBlank()) {
                    append(" · $silencedNote")
                }
            }
            return PrayerNotificationCopy(
                title = title,
                body = body,
                remainingSummary = untilPrayerFull,
                showCountdownChronometer = prayerEpochMs > nowEpochMs,
                subText = cleanLocation,
                expandedSummary = body
            )
        }

        // Main prayer time notification: prominent prayer name & accurate time,
        // exact next prayer clock time (no outdated countdowns), and selected location.
        val nextPrayerSegment = when {
            !nextPrayerName.isNullOrBlank() && !nextPrayerTimeText.isNullOrBlank() ->
                localizedContext?.getString(R.string.notif_next_prayer_at, nextPrayerName, nextPrayerTimeText)
                    ?: "Next: $nextPrayerName at $nextPrayerTimeText"
            !nextPrayerName.isNullOrBlank() ->
                localizedContext?.getString(R.string.notif_next_prayer, nextPrayerName)
                    ?: "Next: $nextPrayerName"
            else -> null
        }

        val title = "$prayerName · $formattedPrayerTime"
        val body = buildString {
            append("$prayerName: $formattedPrayerTime")
            if (nextPrayerSegment != null) {
                append(" · ")
                append(nextPrayerSegment)
            }
            if (cleanLocation != null) {
                append(" · ")
                append(cleanLocation)
            }
            if (!silencedNote.isNullOrBlank()) {
                append(" · ")
                append(silencedNote)
            }
        }
        val expandedSummary = buildString {
            if (nextPrayerSegment != null) {
                append(nextPrayerSegment)
            } else {
                append("$prayerName · $formattedPrayerTime")
            }
            if (cleanLocation != null) {
                append(" · ")
                append(cleanLocation)
            }
            if (!silencedNote.isNullOrBlank()) {
                append(" · ")
                append(silencedNote)
            }
        }

        return PrayerNotificationCopy(
            title = title,
            body = body,
            remainingSummary = nextPrayerSegment ?: (localizedContext?.getString(R.string.notif_prayer_time) ?: "Prayer time"),
            showCountdownChronometer = false,
            subText = cleanLocation,
            expandedSummary = expandedSummary
        )
    }

    fun buildJumuahCopy(
        formattedKhutbahTime: String,
        minutesBefore: Int,
        khutbahEpochMs: Long,
        nowEpochMs: Long,
        cityLabel: String,
        silencedNote: String? = null,
        localizedContext: Context? = null
    ): PrayerNotificationCopy {
        val cleanLocation = cityLabel.trim().takeIf { it.isNotBlank() }
        val untilKhutbah = Duration.ofMillis((khutbahEpochMs - nowEpochMs).coerceAtLeast(0L))
        val leadSegment = if (untilKhutbah.seconds > 15L) {
            AdhanSoundHelper.formatRemainingTime(untilKhutbah)
        } else {
            "$minutesBefore min before Khutbah"
        }
        val jumuahLabel = localizedContext?.getString(R.string.notif_jumuah_reminder) ?: "Jumu'ah Reminder"
        val title = "$jumuahLabel · Khutbah $formattedKhutbahTime"
        val body = buildString {
            append("Friday Khutbah at $formattedKhutbahTime · $leadSegment")
            if (cleanLocation != null) append(" · $cleanLocation")
            if (!silencedNote.isNullOrBlank()) append(" · $silencedNote")
        }
        return PrayerNotificationCopy(
            title = title,
            body = body,
            remainingSummary = leadSegment,
            showCountdownChronometer = khutbahEpochMs > nowEpochMs,
            subText = cleanLocation,
            expandedSummary = body
        )
    }
}

class PrayerNotificationReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        AdhanSoundHelper.ensureAllChannels(context)

        if (intent.action == ACTION_DISMISS_TEST_NOTIFICATION) {
            cancelAllTestNotifications(context)
            AdhanPlaybackService.stopTestIfRunning(context)
            return
        }

        if (intent.action == ACTION_MIDNIGHT_ROLLOVER) {
            val savedPrefs = NotificationStateStore.loadPreferencesSnapshot(context)
            if (savedPrefs != null) {
                PrayerNotificationScheduler(context).syncSchedule(
                    preferences = savedPrefs,
                    reason = "midnight_rollover",
                    forceReschedule = true
                )
                WorshipReminderScheduler(context).syncAll(
                    preferences = savedPrefs,
                    reason = "midnight_rollover",
                    forceReschedule = true
                )
            }
            WidgetUpdateCoordinator.refreshAllWidgets(context)
            return
        }

        val prayerName = intent.getStringExtra(EXTRA_PRAYER_NAME) ?: return
        val prayerEnumName = intent.getStringExtra(EXTRA_PRAYER_ENUM)
        val prayer = prayerEnumName?.let { runCatching { PrayerName.valueOf(it) }.getOrNull() }
        val cityLabel = intent.getStringExtra(EXTRA_CITY_LABEL).orEmpty()
        val timeText = intent.getStringExtra(EXTRA_TIME_TEXT).orEmpty()
        val isPrePrayer = intent.getBooleanExtra(EXTRA_IS_PRE_PRAYER, false)
        val isWuduPrep = intent.getBooleanExtra(EXTRA_IS_WUDU_PREP, false)
        val isJumuahReminder = intent.getBooleanExtra(EXTRA_IS_JUMUAH_REMINDER, false)
        val leadMinutes = intent.getIntExtra(EXTRA_LEAD_MINUTES, 0)
        val rawPrepStyle = intent.getStringExtra(EXTRA_PREP_STYLE)
        val isTestNotification = intent.getBooleanExtra(EXTRA_IS_TEST, false)
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 1001)
        val triggerEpochMs = intent.getLongExtra(EXTRA_TRIGGER_EPOCH_MS, 0L)
        val prayerEpochMs = intent.getLongExtra(EXTRA_PRAYER_EPOCH_MS, 0L)
        val nextPrayerName = intent.getStringExtra(EXTRA_NEXT_PRAYER_NAME)
        val nextPrayerEpochMs = intent.getLongExtra(EXTRA_NEXT_PRAYER_EPOCH_MS, 0L)
        val nextPrayerTimeText = intent.getStringExtra(EXTRA_NEXT_PRAYER_TIME_TEXT)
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

            // 2. Verify live saved preferences still allow this prayer, Wudu prep, or Jumu'ah reminder
            val currentPrefs = NotificationStateStore.loadPreferencesSnapshot(context) ?: return
            if (isJumuahReminder) {
                if (!currentPrefs.jumuahReminder.enabled) return
            } else if (isWuduPrep) {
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

            // 3. Reject premature or overly stale triggers (>20 minutes late or past prayer/khutbah)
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
                    if (isJumuahReminder) {
                        PrayerNotificationScheduler(context).syncSchedule(
                            preferences = currentPrefs,
                            reason = "jumuah_stale_rollover",
                            forceReschedule = true
                        )
                    }
                    return
                }
            }
            if ((isPrePrayer || isWuduPrep || isJumuahReminder) && prayerEpochMs > 0L && nowMs >= prayerEpochMs) {
                if (isJumuahReminder) {
                    PrayerNotificationScheduler(context).syncSchedule(
                        preferences = currentPrefs,
                        reason = "jumuah_past_khutbah_rollover",
                        forceReschedule = true
                    )
                }
                return
            }

            // 4. Prevent duplicate deliveries for the same occurrence
            if (eventKey.isNotBlank() && !NotificationStateStore.markEventDeliveredIfNew(context, eventKey, nowMs)) {
                return
            }

            // 5. Real prayer alerts always take priority over any active test notification or test audio
            cancelAllTestNotifications(context)
            AdhanPlaybackService.stopTestIfRunning(context)
        } else {
            // Never interrupt a live real prayer Adhan with a test notification
            if (AdhanPlaybackService.isRealPrayerPlaying()) {
                return
            }
            // Stop any active test Adhan service so repeated test taps never overlap
            AdhanPlaybackService.stopTestIfRunning(context)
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
        val resolvedPrayer = prayer ?: PrayerNotificationVisuals.resolvePrayer(prayerEnumName, prayerName)
        val sound = when {
            isTestNotification && !soundId.isNullOrBlank() -> AdhanSound.fromId(soundId)
            prayer != null && currentPrefs != null -> currentPrefs.adhanSoundFor(prayer)
            !soundId.isNullOrBlank() -> AdhanSound.fromId(soundId)
            else -> currentPrefs?.adhanSoundFor(resolvedPrayer) ?: AdhanSound.MISHARY_AL_AFASY
        }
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
            alertMode == PrayerAlertMode.SILENT || isPrePrayer || isWuduPrep || isJumuahReminder -> null
            allowance.reason == AudioAllowanceReason.DND_ACTIVE -> "Quiet in Do Not Disturb"
            allowance.reason == AudioAllowanceReason.RINGER_SILENT -> "Quiet in Silent mode"
            allowance.reason == AudioAllowanceReason.RINGER_VIBRATE -> "Quiet in Vibrate mode"
            else -> null
        }

        val prepStyle = runCatching {
            PrepReminderStyle.valueOf(rawPrepStyle ?: currentPrefs?.prepReminderStyle?.name.orEmpty())
        }.getOrDefault(currentPrefs?.prepReminderStyle ?: PrepReminderStyle.WUDU)

        val localizedCtx = AppLocaleManager.localizedContextFromSaved(context)
        val displayPrayerName = prayer?.let {
            PrayerNotificationCopyBuilder.localizedPrayerName(localizedCtx, it)
        } ?: (PrayerNotificationCopyBuilder.localizePrayerLabelIfKnown(localizedCtx, prayerName) ?: prayerName)
        val displayNextPrayerName = PrayerNotificationCopyBuilder.localizePrayerLabelIfKnown(
            localizedCtx,
            nextPrayerName
        )

        val rawCopy = if (isJumuahReminder) {
            PrayerNotificationCopyBuilder.buildJumuahCopy(
                formattedKhutbahTime = timeText.ifBlank { "12:30 PM" },
                minutesBefore = leadMinutes.takeIf { it > 0 } ?: (currentPrefs?.jumuahReminder?.minutesBefore ?: 30),
                khutbahEpochMs = if (prayerEpochMs > 0L) prayerEpochMs else nowMs,
                nowEpochMs = nowMs,
                cityLabel = cityLabel,
                silencedNote = silencedNote,
                localizedContext = localizedCtx
            )
        } else {
            PrayerNotificationCopyBuilder.buildCopy(
                prayerName = displayPrayerName,
                formattedPrayerTime = timeText.ifBlank { "Now" },
                prayerEpochMs = if (prayerEpochMs > 0L) prayerEpochMs else nowMs,
                nowEpochMs = nowMs,
                isPrePrayer = isPrePrayer,
                nextPrayerName = displayNextPrayerName,
                nextPrayerEpochMs = nextPrayerEpochMs,
                cityLabel = cityLabel,
                silencedNote = silencedNote,
                isWuduPrep = isWuduPrep,
                prepStyle = prepStyle,
                nextPrayerTimeText = nextPrayerTimeText,
                localizedContext = localizedCtx
            )
        }

        val copy = if (isTestNotification) {
            rawCopy.copy(
                title = "Test · ${rawCopy.title}",
                body = "Test notification · ${rawCopy.body}",
                subText = rawCopy.subText?.let { "Test · $it" } ?: "Test notification",
                expandedSummary = "Test notification · ${rawCopy.expandedSummary}"
            )
        } else {
            rawCopy
        }

        // Route both Full Adhan and Short Adhan main prayer alerts through AdhanPlaybackService
        // as the single source of truth (strictly one audio stream, heads-up Stop action, and in-app card).
        val isAdhanAudioMode = alertMode == PrayerAlertMode.FULL_ADHAN || alertMode == PrayerAlertMode.SHORT_ADHAN
        val canStartAdhanAudio = when (alertMode) {
            PrayerAlertMode.FULL_ADHAN -> allowance.canPlayFullAdhan
            PrayerAlertMode.SHORT_ADHAN -> allowance.canPlayShortSound
            else -> false
        }
        val playbackChannelEnabled = AdhanSoundHelper.isPlaybackChannelEnabled(context)

        if (!isPrePrayer && !isWuduPrep && !isJumuahReminder && isAdhanAudioMode && canStartAdhanAudio && playbackChannelEnabled) {
            val serviceIntent = Intent(context, AdhanPlaybackService::class.java).apply {
                action = AdhanPlaybackService.ACTION_PLAY_ADHAN
                putExtra(EXTRA_PRAYER_NAME, prayerName)
                putExtra(EXTRA_PRAYER_ENUM, resolvedPrayer.name)
                putExtra(EXTRA_CITY_LABEL, cityLabel)
                putExtra(EXTRA_TIME_TEXT, timeText)
                putExtra(EXTRA_NEXT_PRAYER_NAME, nextPrayerName)
                putExtra(EXTRA_NEXT_PRAYER_TIME_TEXT, nextPrayerTimeText)
                putExtra(EXTRA_ADHAN_SOUND_ID, sound.id)
                putExtra(EXTRA_ALERT_MODE, alertMode.name)
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(EXTRA_IS_TEST, isTestNotification)
                putExtra(EXTRA_EVENT_KEY, eventKey)
                putExtra(AdhanPlaybackService.EXTRA_REMAINING_TEXT, copy.remainingSummary)
            }
            // Brief bounded wake lock bridges CPU wakefulness until AdhanPlaybackService.onStartCommand takes over
            runCatching {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "velicham:adhan_handoff")?.apply {
                    setReferenceCounted(false)
                    acquire(5_000L)
                }
            }
            val startedService = runCatching {
                ContextCompat.startForegroundService(context, serviceIntent)
                true
            }.getOrDefault(false)
            if (startedService) {
                if (!isTestNotification) {
                    WidgetUpdateCoordinator.refreshAllWidgets(context)
                }
                return
            }
            // Fallback below to Short Adhan / silent notification if background FGS blocked
        }

        // If user muted the playback channel completely for an Adhan mode, respect channel preference
        if (!isPrePrayer && !isWuduPrep && !isJumuahReminder && isAdhanAudioMode && !playbackChannelEnabled) {
            return
        }

        val effectiveMode = if (alertMode == PrayerAlertMode.FULL_ADHAN) {
            PrayerAlertMode.SHORT_ADHAN
        } else {
            alertMode
        }
        val channelId = if (isJumuahReminder) {
            if (allowance.canPlayShortSound) AdhanSoundHelper.CHANNEL_JUMUAH_REMINDER else AdhanSoundHelper.CHANNEL_SILENT
        } else {
            AdhanSoundHelper.channelIdFor(
                mode = effectiveMode,
                sound = sound,
                isPrePrayer = isPrePrayer,
                allowance = allowance,
                isWuduPrep = isWuduPrep
            )
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val visualPrayer = if (isJumuahReminder) PrayerName.DHUHR else resolvedPrayer
        val theme = PrayerNotificationVisuals.themeFor(visualPrayer)
        val largeIconBitmap = PrayerNotificationVisuals.renderLargeIconBitmap(context, visualPrayer)
        val expandedBanner = if (!isPrePrayer && !isWuduPrep && !isJumuahReminder) {
            PrayerNotificationVisuals.renderExpandedBannerBitmap(
                context = context,
                prayer = visualPrayer,
                prayerTimeText = timeText.ifBlank { visualPrayer.displayName }
            )
        } else {
            null
        }

        val style: NotificationCompat.Style = if (expandedBanner != null) {
            NotificationCompat.BigPictureStyle()
                .bigPicture(expandedBanner)
                .bigLargeIcon(null as Bitmap?)
                .setBigContentTitle(copy.title)
                .setSummaryText(copy.expandedSummary)
        } else {
            NotificationCompat.BigTextStyle().bigText(copy.body)
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(PrayerNotificationVisuals.SMALL_ICON_RES_ID)
            .setColor(theme.accentColorInt)
            .setContentTitle(copy.title)
            .setContentText(copy.body)
            .setTicker(copy.title)
            .setStyle(style)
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

        if (largeIconBitmap != null) {
            builder.setLargeIcon(largeIconBitmap)
        }
        copy.subText?.let { builder.setSubText(it) }

        if (isTestNotification) {
            val dismissIntent = Intent(context, PrayerNotificationReceiver::class.java).apply {
                action = ACTION_DISMISS_TEST_NOTIFICATION
            }
            val dismissPending = PendingIntent.getBroadcast(
                context,
                DISMISS_TEST_REQUEST_CODE,
                dismissIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                0,
                localizedCtx.getString(
                    if (effectiveMode == PrayerAlertMode.SHORT_ADHAN) {
                        R.string.action_stop_test_adhan
                    } else {
                        R.string.action_dismiss_test
                    }
                ),
                dismissPending
            )
        }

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
        if (!isTestNotification) {
            if (isJumuahReminder && currentPrefs != null && currentPrefs.jumuahReminder.enabled) {
                PrayerNotificationScheduler(context).syncSchedule(
                    preferences = currentPrefs,
                    reason = "jumuah_rollover",
                    forceReschedule = true
                )
            }
            WidgetUpdateCoordinator.refreshAllWidgets(context)
        }
    }

    companion object {
        const val ACTION_PRAYER_ALERT = "com.example.notifications.ACTION_PRAYER_ALERT"
        const val ACTION_MIDNIGHT_ROLLOVER = "com.example.notifications.ACTION_MIDNIGHT_ROLLOVER"
        const val ACTION_DISMISS_TEST_NOTIFICATION = "com.example.notifications.ACTION_DISMISS_TEST_NOTIFICATION"
        const val EXTRA_PRAYER_NAME = "extra_prayer_name"
        const val EXTRA_PRAYER_ENUM = "extra_prayer_enum"
        const val EXTRA_CITY_LABEL = "extra_city_label"
        const val EXTRA_TIME_TEXT = "extra_time_text"
        const val EXTRA_LEAD_MINUTES = "extra_lead_minutes"
        const val EXTRA_IS_PRE_PRAYER = "extra_is_pre_prayer"
        const val EXTRA_IS_WUDU_PREP = "extra_is_wudu_prep"
        const val EXTRA_IS_JUMUAH_REMINDER = "extra_is_jumuah_reminder"
        const val EXTRA_PREP_STYLE = "extra_prep_style"
        const val EXTRA_IS_TEST = "extra_is_test"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_SCHEDULE_VERSION = "extra_schedule_version"
        const val EXTRA_EVENT_KEY = "extra_event_key"
        const val EXTRA_TRIGGER_EPOCH_MS = "extra_trigger_epoch_ms"
        const val EXTRA_PRAYER_EPOCH_MS = "extra_prayer_epoch_ms"
        const val EXTRA_NEXT_PRAYER_NAME = "extra_next_prayer_name"
        const val EXTRA_NEXT_PRAYER_EPOCH_MS = "extra_next_prayer_epoch_ms"
        const val EXTRA_NEXT_PRAYER_TIME_TEXT = "extra_next_prayer_time_text"
        const val EXTRA_ALERT_MODE = "extra_alert_mode"
        const val EXTRA_ADHAN_SOUND_ID = "extra_adhan_sound_id"

        private const val DISMISS_TEST_REQUEST_CODE = 2999
        private const val STALE_TRIGGER_TOLERANCE_MS = 20L * 60L * 1000L

        fun cancelAllTestNotifications(context: Context) {
            val nm = NotificationManagerCompat.from(context)
            PrayerName.entries.forEach { prayer ->
                runCatching { nm.cancel(PrayerNotificationScheduler.TEST_NOTIFICATION_ID_BASE + prayer.ordinal) }
            }
            runCatching { nm.cancel(PrayerNotificationScheduler.TEST_PREP_NOTIFICATION_ID) }
            runCatching { nm.cancel(PrayerNotificationScheduler.TEST_JUMUAH_NOTIFICATION_ID) }
        }

        fun ensureChannel(context: Context) {
            AdhanSoundHelper.ensureAllChannels(context)
        }
    }
}
