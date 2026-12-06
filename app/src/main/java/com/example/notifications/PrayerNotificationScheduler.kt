package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.domain.model.JumuahReminderPreferences
import com.example.domain.model.PrayerAlertMode
import com.example.domain.model.PrayerName
import com.example.domain.model.PrayerTimeTarget
import com.example.domain.model.PrepReminderStyle
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.PrayerTimeCalculator
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs

class PrayerNotificationScheduler(private val context: Context) {

    fun canScheduleExactAlarms(): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun syncSchedule(
        preferences: UserPreferences,
        reason: String = "preferences_updated",
        forceReschedule: Boolean = false,
        now: Instant = Instant.now()
    ) {
        AdhanSoundHelper.ensureAllChannels(context)
        NotificationStateStore.savePreferencesSnapshot(context, preferences)

        val systemZoneId = ZoneId.systemDefault().id
        val useExact = canScheduleExactAlarms()
        val hasNotifPerm = hasNotificationPermission()
        val fingerprint = computeFingerprint(
            prefs = preferences,
            systemZoneId = systemZoneId,
            now = now,
            canExact = useExact,
            hasNotifPermission = hasNotifPerm
        )
        val previousFingerprint = NotificationStateStore.currentFingerprint(context)
        val existingSnapshot = NotificationStateStore.loadSnapshot(context)
        val existingAlerts = existingSnapshot.scheduledAlerts

        // Skip redundant churn if nothing relevant changed and alarms are still ahead
        val anyAlertsEnabled = preferences.notificationsEnabled ||
            preferences.prepReminderEnabled ||
            preferences.jumuahReminder.enabled
        val hasFutureAlert = existingAlerts.any { it.triggerEpochMs > now.toEpochMilli() }
        if (!forceReschedule &&
            fingerprint == previousFingerprint &&
            existingSnapshot.usedExactAlarms == useExact &&
            (!anyAlertsEnabled || preferences.location == null || hasFutureAlert)
        ) {
            return
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancelAllExisting(alarmManager)

        val scheduleVersion = NotificationStateStore.beginNewScheduleCycle(
            context = context,
            fingerprint = fingerprint,
            systemTimeZoneId = systemZoneId
        )

        val location = preferences.location
        if (location == null || !anyAlertsEnabled) {
            NotificationStateStore.saveScheduledMetadata(
                context = context,
                requestCodes = emptySet(),
                alerts = emptyList(),
                syncedAtEpochMs = now.toEpochMilli(),
                reason = reason,
                usedExactAlarms = canScheduleExactAlarms()
            )
            return
        }

        val zone = location.zoneId
        val localToday = now.atZone(zone).toLocalDate()
        val timeFormatter = DateTimeFormatter.ofPattern(
            if (preferences.use24HourFormat) "HH:mm" else "h:mm a",
            Locale.ENGLISH
        )

        // Pre-compute 4 days (today..today+3) so every prayer on days 0..2 knows the next prayer
        // even across midnight & DST spring-forward/fall-back transitions.
        val daysToCompute = (0..3).map { offset ->
            val date = localToday.plusDays(offset.toLong())
            PrayerTimeCalculator.calculateDailyTimes(
                date = date,
                location = location,
                method = preferences.calculationMethod,
                asrSchool = preferences.asrSchool,
                minuteAdjustments = preferences.manualMinuteOffsets
            )
        }

        val scheduledRequestCodes = mutableSetOf<Int>()
        val scheduledSummaries = mutableListOf<ScheduledAlertSummary>()
        val leadMinutes = preferences.notificationMinutesBefore.takeIf { it in setOf(5, 10, 15, 30) } ?: 0

        for (dayIndex in 0..2) {
            val dailyTimes = daysToCompute[dayIndex]
            val nextDayTimes = daysToCompute[dayIndex + 1]
            val dateKey = dailyTimes.date.toString()

            PrayerName.entries.forEach { prayer ->
                val prayerZdt = dailyTimes.timeFor(prayer)
                val prayerInstant = prayerZdt.toInstant()
                val formattedPrayerTime = prayerZdt.format(timeFormatter)

                val (nextLabel, nextZdt, nextIsTomorrow) = nextEventFor(prayer, dailyTimes, nextDayTimes)
                val nextEpochMs = nextZdt.toInstant().toEpochMilli()
                val nextTimeText = formatNextPrayerTime(nextZdt, nextIsTomorrow, timeFormatter)

                val alertMode = preferences.alertModeFor(prayer)
                val prayerSound = preferences.adhanSoundFor(prayer)

                // 0. Independent Wudu / Prayer Preparation reminder per prayer (conflict-checked against pre-prayer alert)
                if (preferences.isPrepEnabledFor(prayer)) {
                    val requestedPrepMins = preferences.prepMinutesFor(prayer)
                    val hasPrePrayerAlert = alertMode != PrayerAlertMode.OFF && leadMinutes > 0
                    val collidesWithPrePrayer = hasPrePrayerAlert && abs(requestedPrepMins - leadMinutes) <= 2
                    val effectivePrepMins = if (collidesWithPrePrayer) {
                        (leadMinutes + 5).coerceAtMost(90)
                    } else {
                        requestedPrepMins
                    }
                    val prepTrigger = prayerInstant.minusSeconds(effectivePrepMins * 60L)
                    if (prepTrigger.isAfter(now.plusSeconds(2))) {
                        val requestCode = requestCodeForPrep(dayIndex, prayer)
                        val eventKey = "${dateKey}_${prayer.name}_WUDU_PREP_${effectivePrepMins}"
                        val pendingIntent = buildAlertPendingIntent(
                            requestCode = requestCode,
                            prayer = prayer,
                            cityLabel = location.formattedLabel,
                            formattedPrayerTime = formattedPrayerTime,
                            prayerEpochMs = prayerInstant.toEpochMilli(),
                            triggerEpochMs = prepTrigger.toEpochMilli(),
                            nextPrayerName = nextLabel,
                            nextPrayerEpochMs = nextEpochMs,
                            nextPrayerTimeText = nextTimeText,
                            isPrePrayer = true,
                            isWuduPrep = true,
                            prepStyle = preferences.prepReminderStyle,
                            leadMinutes = effectivePrepMins,
                            alertMode = PrayerAlertMode.SHORT_ADHAN,
                            soundId = prayerSound.id,
                            scheduleVersion = scheduleVersion,
                            eventKey = eventKey
                        )
                        scheduleAlarmCompat(alarmManager, prepTrigger.toEpochMilli(), pendingIntent, useExact)
                        scheduledRequestCodes.add(requestCode)
                        scheduledSummaries.add(
                            ScheduledAlertSummary(
                                eventKey = eventKey,
                                prayer = prayer,
                                prayerEpochMs = prayerInstant.toEpochMilli(),
                                triggerEpochMs = prepTrigger.toEpochMilli(),
                                isPrePrayer = true,
                                leadMinutes = effectivePrepMins,
                                alertMode = PrayerAlertMode.SHORT_ADHAN,
                                formattedPrayerTime = formattedPrayerTime,
                                isWuduPrep = true,
                                isPrepConflictAdjusted = collidesWithPrePrayer
                            )
                        )
                    }
                }

                if (alertMode == PrayerAlertMode.OFF) return@forEach

                // 1. Pre-prayer reminder (5, 10, 15, or 30 min before)
                if (leadMinutes > 0) {
                    val preTrigger = prayerInstant.minusSeconds(leadMinutes * 60L)
                    if (preTrigger.isAfter(now.plusSeconds(2))) {
                        val requestCode = requestCodeFor(dayIndex, prayer, isPrePrayer = true)
                        val eventKey = "${dateKey}_${prayer.name}_PRE_${leadMinutes}"
                        val pendingIntent = buildAlertPendingIntent(
                            requestCode = requestCode,
                            prayer = prayer,
                            cityLabel = location.formattedLabel,
                            formattedPrayerTime = formattedPrayerTime,
                            prayerEpochMs = prayerInstant.toEpochMilli(),
                            triggerEpochMs = preTrigger.toEpochMilli(),
                            nextPrayerName = nextLabel,
                            nextPrayerEpochMs = nextEpochMs,
                            nextPrayerTimeText = nextTimeText,
                            isPrePrayer = true,
                            isWuduPrep = false,
                            prepStyle = preferences.prepReminderStyle,
                            leadMinutes = leadMinutes,
                            alertMode = alertMode,
                            soundId = prayerSound.id,
                            scheduleVersion = scheduleVersion,
                            eventKey = eventKey
                        )
                        scheduleAlarmCompat(alarmManager, preTrigger.toEpochMilli(), pendingIntent, useExact)
                        scheduledRequestCodes.add(requestCode)
                        scheduledSummaries.add(
                            ScheduledAlertSummary(
                                eventKey = eventKey,
                                prayer = prayer,
                                prayerEpochMs = prayerInstant.toEpochMilli(),
                                triggerEpochMs = preTrigger.toEpochMilli(),
                                isPrePrayer = true,
                                leadMinutes = leadMinutes,
                                alertMode = alertMode,
                                formattedPrayerTime = formattedPrayerTime,
                                isWuduPrep = false
                            )
                        )
                    }
                }

                // 2. Main prayer alert at exact prayer time
                if (prayerInstant.isAfter(now.plusSeconds(2))) {
                    val requestCode = requestCodeFor(dayIndex, prayer, isPrePrayer = false)
                    val eventKey = "${dateKey}_${prayer.name}_MAIN_${alertMode.name}"
                    val pendingIntent = buildAlertPendingIntent(
                        requestCode = requestCode,
                        prayer = prayer,
                        cityLabel = location.formattedLabel,
                        formattedPrayerTime = formattedPrayerTime,
                        prayerEpochMs = prayerInstant.toEpochMilli(),
                        triggerEpochMs = prayerInstant.toEpochMilli(),
                        nextPrayerName = nextLabel,
                        nextPrayerEpochMs = nextEpochMs,
                        nextPrayerTimeText = nextTimeText,
                        isPrePrayer = false,
                        isWuduPrep = false,
                        prepStyle = preferences.prepReminderStyle,
                        leadMinutes = 0,
                        alertMode = alertMode,
                        soundId = prayerSound.id,
                        scheduleVersion = scheduleVersion,
                        eventKey = eventKey
                    )
                    scheduleAlarmCompat(alarmManager, prayerInstant.toEpochMilli(), pendingIntent, useExact)
                    scheduledRequestCodes.add(requestCode)
                    scheduledSummaries.add(
                        ScheduledAlertSummary(
                            eventKey = eventKey,
                            prayer = prayer,
                            prayerEpochMs = prayerInstant.toEpochMilli(),
                            triggerEpochMs = prayerInstant.toEpochMilli(),
                            isPrePrayer = false,
                            leadMinutes = 0,
                            alertMode = alertMode,
                            formattedPrayerTime = formattedPrayerTime,
                            isWuduPrep = false
                        )
                    )
                }
            }
        }

        // 2b. Optional Friday Jumu'ah Khutbah reminder (uses selected location's timezone; independent of Friday Dhuhr)
        if (preferences.jumuahReminder.enabled) {
            val jumuah = preferences.jumuahReminder
            var (jumuahTriggerZdt, khutbahZdt) = computeNextJumuahTrigger(jumuah, zone, now)
            var jumuahEventKey = "${khutbahZdt.toLocalDate()}_JUMUAH_${jumuah.khutbahHour}_${jumuah.khutbahMinute}_${jumuah.minutesBefore}"
            if (NotificationStateStore.wasEventDelivered(context, jumuahEventKey)) {
                khutbahZdt = khutbahZdt.plusWeeks(1)
                jumuahTriggerZdt = khutbahZdt.minusMinutes(jumuah.minutesBefore.coerceIn(5, 180).toLong())
                jumuahEventKey = "${khutbahZdt.toLocalDate()}_JUMUAH_${jumuah.khutbahHour}_${jumuah.khutbahMinute}_${jumuah.minutesBefore}"
            }
            val formattedKhutbahTime = khutbahZdt.format(timeFormatter)
            val triggerMs = jumuahTriggerZdt.toInstant().toEpochMilli()
            val khutbahMs = khutbahZdt.toInstant().toEpochMilli()
            val jumuahPendingIntent = buildJumuahPendingIntent(
                cityLabel = location.formattedLabel,
                formattedKhutbahTime = formattedKhutbahTime,
                khutbahEpochMs = khutbahMs,
                triggerEpochMs = triggerMs,
                minutesBefore = jumuah.minutesBefore.coerceIn(5, 180),
                scheduleVersion = scheduleVersion,
                eventKey = jumuahEventKey
            )
            scheduleAlarmCompat(alarmManager, triggerMs, jumuahPendingIntent, useExact)
            scheduledRequestCodes.add(REQUEST_CODE_JUMUAH_REMINDER)
            scheduledSummaries.add(
                ScheduledAlertSummary(
                    eventKey = jumuahEventKey,
                    prayer = PrayerName.DHUHR,
                    prayerEpochMs = khutbahMs,
                    triggerEpochMs = triggerMs,
                    isPrePrayer = true,
                    leadMinutes = jumuah.minutesBefore.coerceIn(5, 180),
                    alertMode = PrayerAlertMode.SHORT_ADHAN,
                    formattedPrayerTime = formattedKhutbahTime,
                    isWuduPrep = false,
                    isJumuahReminder = true,
                    customTitle = "Jumu'ah Reminder"
                )
            )
        }

        // 3. Daily midnight rollover watchdog (00:05 local time tomorrow in location's timezone)
        val rolloverZdt = ZonedDateTime.of(localToday.plusDays(1), java.time.LocalTime.of(0, 5), zone)
        val rolloverMs = rolloverZdt.toInstant().toEpochMilli()
        if (rolloverMs > now.toEpochMilli() + 5_000L) {
            val rolloverIntent = Intent(context, PrayerNotificationReceiver::class.java).apply {
                action = PrayerNotificationReceiver.ACTION_MIDNIGHT_ROLLOVER
            }
            val rolloverPendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_MIDNIGHT_ROLLOVER,
                rolloverIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            scheduleAlarmCompat(alarmManager, rolloverMs, rolloverPendingIntent, useExact)
            scheduledRequestCodes.add(REQUEST_CODE_MIDNIGHT_ROLLOVER)
        }

        NotificationStateStore.saveScheduledMetadata(
            context = context,
            requestCodes = scheduledRequestCodes,
            alerts = scheduledSummaries.sortedBy { it.triggerEpochMs },
            syncedAtEpochMs = now.toEpochMilli(),
            reason = reason,
            usedExactAlarms = useExact
        )
    }

    fun triggerTestNotification(
        preferences: UserPreferences,
        prayerOverride: PrayerName? = null,
        modeOverride: PrayerAlertMode? = null
    ): TestNotificationResult {
        AdhanSoundHelper.ensureAllChannels(context)

        val now = Instant.now()
        val location = preferences.location
        val zone = location?.zoneId ?: ZoneId.systemDefault()
        val localToday = now.atZone(zone).toLocalDate()
        val formatter = DateTimeFormatter.ofPattern(
            if (preferences.use24HourFormat) "HH:mm" else "h:mm a",
            Locale.ENGLISH
        )

        val todayTimes = location?.let {
            PrayerTimeCalculator.calculateDailyTimes(
                date = localToday,
                location = it,
                method = preferences.calculationMethod,
                asrSchool = preferences.asrSchool,
                minuteAdjustments = preferences.manualMinuteOffsets
            )
        }
        val tomorrowTimes = location?.let {
            PrayerTimeCalculator.calculateDailyTimes(
                date = localToday.plusDays(1),
                location = it,
                method = preferences.calculationMethod,
                asrSchool = preferences.asrSchool,
                minuteAdjustments = preferences.manualMinuteOffsets
            )
        }
        val nextPrayer = location?.let {
            PrayerTimeCalculator.computeNextPrayer(
                now = now,
                location = it,
                method = preferences.calculationMethod,
                asrSchool = preferences.asrSchool,
                minuteAdjustments = preferences.manualMinuteOffsets
            )
        }

        val prayer = prayerOverride ?: nextPrayer?.prayer ?: PrayerName.DHUHR
        val configuredMode = modeOverride ?: (preferences.prayerAlertModes[prayer] ?: PrayerAlertMode.SHORT_ADHAN)
        val prayerSound = preferences.adhanSoundFor(prayer)

        // 1. Never interrupt a live real prayer Adhan with a test
        if (AdhanPlaybackService.isRealPrayerPlaying()) {
            return TestNotificationResult.Blocked(
                prayer = prayer,
                reason = TestNotificationBlockReason.REAL_PRAYER_PLAYING,
                message = "A live prayer Adhan is currently playing. Wait or stop it before running a test."
            )
        }

        // 2. Check master alerts toggle and per-prayer mode
        if (!preferences.notificationsEnabled && modeOverride == null) {
            return TestNotificationResult.Blocked(
                prayer = prayer,
                reason = TestNotificationBlockReason.MASTER_ALERTS_OFF,
                message = "Prayer notifications are paused. Turn on Daily Prayer Notifications to test ${prayer.displayName}."
            )
        }
        if (configuredMode == PrayerAlertMode.OFF) {
            return TestNotificationResult.Blocked(
                prayer = prayer,
                reason = TestNotificationBlockReason.PRAYER_MODE_OFF,
                message = "${prayer.displayName} alerts are set to Off. Choose Full Adhan, Short Adhan, or Silent to test."
            )
        }

        // 3. Check OS notification permission and global app notification toggle
        val appNotificationsEnabled = androidx.core.app.NotificationManagerCompat.from(context)
            .areNotificationsEnabled()
        if (!hasNotificationPermission() || !appNotificationsEnabled) {
            return TestNotificationResult.Blocked(
                prayer = prayer,
                reason = TestNotificationBlockReason.PERMISSION_DENIED,
                message = "Notifications are blocked for VELICHAM in Android settings. Allow notifications to run a test."
            )
        }

        // 4. Check the target Android notification channel is not muted/disabled
        val targetChannelId = AdhanSoundHelper.channelIdForPrayerConfig(configuredMode, prayerSound)
        val channelDiag = AdhanSoundHelper.inspectChannel(context, targetChannelId)
        if (!channelDiag.isEnabled) {
            return TestNotificationResult.Blocked(
                prayer = prayer,
                reason = TestNotificationBlockReason.CHANNEL_BLOCKED,
                message = "The \"${channelDiag.channelName}\" notification channel is disabled in Android settings.",
                channelId = channelDiag.channelId
            )
        }

        // Stop any running test audio so repeated taps never overlap
        AdhanPlaybackService.stopTestIfRunning(context)

        val prayerZdt = todayTimes?.timeFor(prayer) ?: now.atZone(zone)
        val nextTuple = if (todayTimes != null && tomorrowTimes != null) {
            nextEventFor(prayer, todayTimes, tomorrowTimes)
        } else {
            val fallbackNext = PrayerName.entries[(prayer.ordinal + 1) % PrayerName.entries.size]
            val isTomorrow = prayer == PrayerName.ISHA
            Triple(fallbackNext.displayName, prayerZdt.plusHours(3), isTomorrow)
        }
        val (nextLabel, nextZdt, nextIsTomorrow) = nextTuple
        val nextTimeText = formatNextPrayerTime(nextZdt, nextIsTomorrow, formatter)

        val testIntent = Intent(context, PrayerNotificationReceiver::class.java).apply {
            action = PrayerNotificationReceiver.ACTION_PRAYER_ALERT
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, prayer.displayName)
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, prayer.name)
            putExtra(
                PrayerNotificationReceiver.EXTRA_CITY_LABEL,
                location?.formattedLabel ?: "Local Prayer Schedule"
            )
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, prayerZdt.format(formatter))
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_EPOCH_MS, now.toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_TRIGGER_EPOCH_MS, now.toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_NEXT_PRAYER_NAME, nextLabel)
            putExtra(PrayerNotificationReceiver.EXTRA_NEXT_PRAYER_EPOCH_MS, nextZdt.toInstant().toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_NEXT_PRAYER_TIME_TEXT, nextTimeText)
            putExtra(PrayerNotificationReceiver.EXTRA_IS_PRE_PRAYER, false)
            putExtra(PrayerNotificationReceiver.EXTRA_IS_TEST, true)
            putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, TEST_NOTIFICATION_ID_BASE + prayer.ordinal)
            putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, configuredMode.name)
            putExtra(PrayerNotificationReceiver.EXTRA_ADHAN_SOUND_ID, prayerSound.id)
        }
        context.sendBroadcast(testIntent)

        val allowance = AdhanSoundHelper.evaluateAudioAllowance(
            context = context,
            respectDndAndSilent = preferences.respectDndAndSilentMode
        )
        val statusMsg = when {
            configuredMode == PrayerAlertMode.SILENT ->
                "Sent quiet test notification for ${prayer.displayName}."
            !allowance.canPlayShortSound && configuredMode == PrayerAlertMode.SHORT_ADHAN ->
                "Sent test for ${prayer.displayName} (muted by phone DND/Silent mode)."
            !allowance.canPlayFullAdhan && configuredMode == PrayerAlertMode.FULL_ADHAN ->
                "Sent quiet test for ${prayer.displayName} (Adhan paused by phone DND/Silent mode)."
            configuredMode == PrayerAlertMode.FULL_ADHAN ->
                "Playing test ${prayer.displayName} Full Adhan (${prayerSound.displayName}). Tap Stop anytime."
            else ->
                "Sent test ${prayer.displayName} Short Adhan (${prayerSound.displayName})."
        }
        return TestNotificationResult.Launched(
            prayer = prayer,
            mode = configuredMode,
            sound = prayerSound,
            message = statusMsg
        )
    }

    fun stopAllTestPlaybackAndNotifications() {
        AdhanPlaybackService.stopTestIfRunning(context)
        PrayerNotificationReceiver.cancelAllTestNotifications(context)
    }

    fun triggerTestPrepNotification(preferences: UserPreferences) {
        AdhanSoundHelper.ensureAllChannels(context)
        NotificationStateStore.savePreferencesSnapshot(context, preferences)

        val now = Instant.now()
        val location = preferences.location
        val nextPrayer = location?.let {
            PrayerTimeCalculator.computeNextPrayer(
                now = now,
                location = it,
                method = preferences.calculationMethod,
                asrSchool = preferences.asrSchool,
                minuteAdjustments = preferences.manualMinuteOffsets
            )
        }
        val prayer = nextPrayer?.prayer ?: PrayerName.ASR
        val leadMins = preferences.prepMinutesFor(prayer)
        val prayerZdt = nextPrayer?.time ?: now.plusSeconds(leadMins * 60L).atZone(ZoneId.systemDefault())
        val formatter = DateTimeFormatter.ofPattern(
            if (preferences.use24HourFormat) "HH:mm" else "h:mm a",
            Locale.ENGLISH
        )

        val testIntent = Intent(context, PrayerNotificationReceiver::class.java).apply {
            action = PrayerNotificationReceiver.ACTION_PRAYER_ALERT
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, prayer.displayName)
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, prayer.name)
            putExtra(
                PrayerNotificationReceiver.EXTRA_CITY_LABEL,
                location?.formattedLabel ?: "Local Prayer Schedule"
            )
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, prayerZdt.format(formatter))
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_EPOCH_MS, prayerZdt.toInstant().toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_TRIGGER_EPOCH_MS, now.toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_IS_PRE_PRAYER, true)
            putExtra(PrayerNotificationReceiver.EXTRA_IS_WUDU_PREP, true)
            putExtra(PrayerNotificationReceiver.EXTRA_PREP_STYLE, preferences.prepReminderStyle.name)
            putExtra(PrayerNotificationReceiver.EXTRA_LEAD_MINUTES, leadMins)
            putExtra(PrayerNotificationReceiver.EXTRA_IS_TEST, true)
            putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, TEST_PREP_NOTIFICATION_ID)
            putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, PrayerAlertMode.SHORT_ADHAN.name)
            putExtra(PrayerNotificationReceiver.EXTRA_ADHAN_SOUND_ID, preferences.adhanSoundFor(prayer).id)
        }
        context.sendBroadcast(testIntent)
    }

    fun triggerTestJumuahNotification(preferences: UserPreferences) {
        AdhanSoundHelper.ensureAllChannels(context)
        NotificationStateStore.savePreferencesSnapshot(context, preferences)

        val now = Instant.now()
        val location = preferences.location
        val zone = location?.zoneId ?: ZoneId.systemDefault()
        val jumuah = preferences.jumuahReminder
        val leadMins = jumuah.minutesBefore.coerceIn(5, 180)
        val (_, khutbahZdt) = computeNextJumuahTrigger(jumuah, zone, now)
        val formatter = DateTimeFormatter.ofPattern(
            if (preferences.use24HourFormat) "HH:mm" else "h:mm a",
            Locale.ENGLISH
        )

        val testIntent = Intent(context, PrayerNotificationReceiver::class.java).apply {
            action = PrayerNotificationReceiver.ACTION_PRAYER_ALERT
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Jumu'ah")
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.DHUHR.name)
            putExtra(
                PrayerNotificationReceiver.EXTRA_CITY_LABEL,
                location?.formattedLabel ?: "Local Prayer Schedule"
            )
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, khutbahZdt.format(formatter))
            putExtra(
                PrayerNotificationReceiver.EXTRA_PRAYER_EPOCH_MS,
                now.plusSeconds(leadMins * 60L).toEpochMilli()
            )
            putExtra(PrayerNotificationReceiver.EXTRA_TRIGGER_EPOCH_MS, now.toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_IS_PRE_PRAYER, true)
            putExtra(PrayerNotificationReceiver.EXTRA_IS_WUDU_PREP, false)
            putExtra(PrayerNotificationReceiver.EXTRA_IS_JUMUAH_REMINDER, true)
            putExtra(PrayerNotificationReceiver.EXTRA_LEAD_MINUTES, leadMins)
            putExtra(PrayerNotificationReceiver.EXTRA_IS_TEST, true)
            putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, TEST_JUMUAH_NOTIFICATION_ID)
            putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, PrayerAlertMode.SHORT_ADHAN.name)
        }
        context.sendBroadcast(testIntent)
    }

    private fun buildJumuahPendingIntent(
        cityLabel: String,
        formattedKhutbahTime: String,
        khutbahEpochMs: Long,
        triggerEpochMs: Long,
        minutesBefore: Int,
        scheduleVersion: Long,
        eventKey: String
    ): PendingIntent {
        val intent = Intent(context, PrayerNotificationReceiver::class.java).apply {
            action = PrayerNotificationReceiver.ACTION_PRAYER_ALERT
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, "Jumu'ah")
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, PrayerName.DHUHR.name)
            putExtra(PrayerNotificationReceiver.EXTRA_CITY_LABEL, cityLabel)
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, formattedKhutbahTime)
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_EPOCH_MS, khutbahEpochMs)
            putExtra(PrayerNotificationReceiver.EXTRA_TRIGGER_EPOCH_MS, triggerEpochMs)
            putExtra(PrayerNotificationReceiver.EXTRA_IS_PRE_PRAYER, true)
            putExtra(PrayerNotificationReceiver.EXTRA_IS_WUDU_PREP, false)
            putExtra(PrayerNotificationReceiver.EXTRA_IS_JUMUAH_REMINDER, true)
            putExtra(PrayerNotificationReceiver.EXTRA_LEAD_MINUTES, minutesBefore)
            putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, PrayerAlertMode.SHORT_ADHAN.name)
            putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, REQUEST_CODE_JUMUAH_REMINDER)
            putExtra(PrayerNotificationReceiver.EXTRA_SCHEDULE_VERSION, scheduleVersion)
            putExtra(PrayerNotificationReceiver.EXTRA_EVENT_KEY, eventKey)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_JUMUAH_REMINDER,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildAlertPendingIntent(
        requestCode: Int,
        prayer: PrayerName,
        cityLabel: String,
        formattedPrayerTime: String,
        prayerEpochMs: Long,
        triggerEpochMs: Long,
        nextPrayerName: String,
        nextPrayerEpochMs: Long,
        nextPrayerTimeText: String,
        isPrePrayer: Boolean,
        isWuduPrep: Boolean,
        prepStyle: PrepReminderStyle,
        leadMinutes: Int,
        alertMode: PrayerAlertMode,
        soundId: String,
        scheduleVersion: Long,
        eventKey: String
    ): PendingIntent {
        val intent = Intent(context, PrayerNotificationReceiver::class.java).apply {
            action = PrayerNotificationReceiver.ACTION_PRAYER_ALERT
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, prayer.displayName)
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, prayer.name)
            putExtra(PrayerNotificationReceiver.EXTRA_CITY_LABEL, cityLabel)
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, formattedPrayerTime)
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_EPOCH_MS, prayerEpochMs)
            putExtra(PrayerNotificationReceiver.EXTRA_TRIGGER_EPOCH_MS, triggerEpochMs)
            putExtra(PrayerNotificationReceiver.EXTRA_NEXT_PRAYER_NAME, nextPrayerName)
            putExtra(PrayerNotificationReceiver.EXTRA_NEXT_PRAYER_EPOCH_MS, nextPrayerEpochMs)
            putExtra(PrayerNotificationReceiver.EXTRA_NEXT_PRAYER_TIME_TEXT, nextPrayerTimeText)
            putExtra(PrayerNotificationReceiver.EXTRA_IS_PRE_PRAYER, isPrePrayer)
            putExtra(PrayerNotificationReceiver.EXTRA_IS_WUDU_PREP, isWuduPrep)
            putExtra(PrayerNotificationReceiver.EXTRA_PREP_STYLE, prepStyle.name)
            putExtra(PrayerNotificationReceiver.EXTRA_LEAD_MINUTES, leadMinutes)
            putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, alertMode.name)
            putExtra(PrayerNotificationReceiver.EXTRA_ADHAN_SOUND_ID, soundId)
            putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, requestCode)
            putExtra(PrayerNotificationReceiver.EXTRA_SCHEDULE_VERSION, scheduleVersion)
            putExtra(PrayerNotificationReceiver.EXTRA_EVENT_KEY, eventKey)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun scheduleAlarmCompat(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent,
        useExact: Boolean
    ) {
        if (useExact) {
            runCatching {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }.onFailure {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    private fun cancelAllExisting(alarmManager: AlarmManager) {
        val codesToCancel = mutableSetOf<Int>()
        codesToCancel.addAll(NotificationStateStore.getActiveRequestCodes(context))
        for (dayIndex in 0..2) {
            PrayerName.entries.forEach { prayer ->
                codesToCancel.add(requestCodeFor(dayIndex, prayer, isPrePrayer = false))
                codesToCancel.add(requestCodeFor(dayIndex, prayer, isPrePrayer = true))
                codesToCancel.add(requestCodeForPrep(dayIndex, prayer))
            }
        }
        codesToCancel.add(REQUEST_CODE_MIDNIGHT_ROLLOVER)
        codesToCancel.add(REQUEST_CODE_JUMUAH_REMINDER)

        codesToCancel.forEach { requestCode ->
            val action = if (requestCode == REQUEST_CODE_MIDNIGHT_ROLLOVER) {
                PrayerNotificationReceiver.ACTION_MIDNIGHT_ROLLOVER
            } else {
                PrayerNotificationReceiver.ACTION_PRAYER_ALERT
            }
            val intent = Intent(context, PrayerNotificationReceiver::class.java).apply {
                this.action = action
            }
            val pending = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pending != null) {
                alarmManager.cancel(pending)
                pending.cancel()
            }
        }
    }

    private fun nextEventFor(
        prayer: PrayerName,
        today: com.example.domain.model.DailyPrayerTimes,
        tomorrow: com.example.domain.model.DailyPrayerTimes
    ): Triple<String, ZonedDateTime, Boolean> = when (prayer) {
        PrayerName.FAJR -> Triple(PrayerName.DHUHR.displayName, today.dhuhr, false)
        PrayerName.DHUHR -> Triple(PrayerName.ASR.displayName, today.asr, false)
        PrayerName.ASR -> Triple(PrayerName.MAGHRIB.displayName, today.maghrib, false)
        PrayerName.MAGHRIB -> Triple(PrayerName.ISHA.displayName, today.isha, false)
        PrayerName.ISHA -> Triple(PrayerName.FAJR.displayName, tomorrow.fajr, true)
    }

    private fun formatNextPrayerTime(
        nextZdt: ZonedDateTime,
        isTomorrow: Boolean,
        formatter: DateTimeFormatter
    ): String {
        val clockText = nextZdt.format(formatter)
        return if (isTomorrow) "$clockText (Tomorrow)" else clockText
    }

    private fun computeFingerprint(
        prefs: UserPreferences,
        systemZoneId: String,
        now: Instant,
        canExact: Boolean,
        hasNotifPermission: Boolean
    ): String {
        val loc = prefs.location
        val zone = loc?.zoneId ?: ZoneId.systemDefault()
        val localDate = now.atZone(zone).toLocalDate()
        val locPart = if (loc == null) {
            "none"
        } else {
            "${loc.city}|${loc.latitude}|${loc.longitude}|${loc.timeZoneId}"
        }
        val modesPart = PrayerName.entries.joinToString(",") {
            "${it.name}=${prefs.alertModeFor(it).name}"
        }
        val soundsPart = PrayerName.entries.joinToString(",") {
            "${it.name}=${prefs.adhanSoundFor(it).id}"
        }
        val prepPart = PrayerName.entries.joinToString(",") {
            "${it.name}=${prefs.isPrepEnabledFor(it)}:${prefs.prepMinutesFor(it)}"
        }
        val offsetPart = PrayerTimeTarget.entries.joinToString(",") {
            "${it.name}=${prefs.offsetMinutesFor(it)}"
        }
        val jumuahPart = "${prefs.jumuahReminder.enabled}:${prefs.jumuahReminder.khutbahHour}:${prefs.jumuahReminder.khutbahMinute}:${prefs.jumuahReminder.minutesBefore}"
        return listOf(
            locPart,
            prefs.calculationMethod.name,
            prefs.asrSchool.name,
            prefs.use24HourFormat.toString(),
            offsetPart,
            prefs.notificationsEnabled.toString(),
            prefs.notificationMinutesBefore.toString(),
            prefs.selectedAdhanSound.id,
            soundsPart,
            prefs.respectDndAndSilentMode.toString(),
            modesPart,
            prefs.prepReminderEnabled.toString(),
            prefs.prepReminderStyle.name,
            prepPart,
            jumuahPart,
            canExact.toString(),
            hasNotifPermission.toString(),
            systemZoneId,
            localDate.toString()
        ).joinToString("#")
    }

    companion object {
        private const val REQUEST_CODE_MIDNIGHT_ROLLOVER = 2990
        const val TEST_NOTIFICATION_ID_BASE = 2980
        const val TEST_PREP_NOTIFICATION_ID = 2996
        const val TEST_JUMUAH_NOTIFICATION_ID = 2997
        const val REQUEST_CODE_JUMUAH_REMINDER = 3100

        fun requestCodeFor(dayIndex: Int, prayer: PrayerName, isPrePrayer: Boolean): Int {
            val phaseOffset = if (isPrePrayer) 100 else 0
            return 2000 + phaseOffset + dayIndex * 10 + prayer.ordinal
        }

        fun requestCodeForPrep(dayIndex: Int, prayer: PrayerName): Int {
            return 3000 + dayIndex * 10 + prayer.ordinal
        }

        /**
         * Computes the next Friday Jumu'ah reminder trigger and Khutbah time in [zone].
         * Returns `triggerZdt to khutbahZdt`.
         */
        fun computeNextJumuahTrigger(
            jumuah: JumuahReminderPreferences,
            zone: ZoneId,
            now: Instant = Instant.now()
        ): Pair<ZonedDateTime, ZonedDateTime> {
            val localNow = now.atZone(zone)
            val khutbahTime = LocalTime.of(
                jumuah.khutbahHour.coerceIn(0, 23),
                jumuah.khutbahMinute.coerceIn(0, 59)
            )
            val leadMins = jumuah.minutesBefore.coerceIn(5, 180).toLong()
            var candidateFriday = localNow.toLocalDate()
                .with(TemporalAdjusters.nextOrSame(DayOfWeek.FRIDAY))
            var khutbahZdt = ZonedDateTime.of(candidateFriday, khutbahTime, zone)
            var triggerZdt = khutbahZdt.minusMinutes(leadMins)
            if (!triggerZdt.toInstant().isAfter(now.plusSeconds(2))) {
                candidateFriday = candidateFriday.plusWeeks(1)
                khutbahZdt = ZonedDateTime.of(candidateFriday, khutbahTime, zone)
                triggerZdt = khutbahZdt.minusMinutes(leadMins)
            }
            return triggerZdt to khutbahZdt
        }
    }
}

enum class TestNotificationBlockReason {
    MASTER_ALERTS_OFF,
    PRAYER_MODE_OFF,
    PERMISSION_DENIED,
    CHANNEL_BLOCKED,
    REAL_PRAYER_PLAYING
}

sealed interface TestNotificationResult {
    data class Launched(
        val prayer: PrayerName,
        val mode: PrayerAlertMode,
        val sound: com.example.domain.model.AdhanSound,
        val message: String
    ) : TestNotificationResult

    data class Blocked(
        val prayer: PrayerName,
        val reason: TestNotificationBlockReason,
        val message: String,
        val channelId: String? = null
    ) : TestNotificationResult
}
