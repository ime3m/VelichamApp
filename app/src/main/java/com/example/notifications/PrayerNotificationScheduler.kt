package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.domain.model.PrayerAlertMode
import com.example.domain.model.PrayerName
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.PrayerTimeCalculator
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class PrayerNotificationScheduler(private val context: Context) {

    fun canScheduleExactAlarms(): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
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
        val fingerprint = computeFingerprint(preferences, systemZoneId)
        val previousFingerprint = NotificationStateStore.currentFingerprint(context)
        val existingAlerts = NotificationStateStore.loadSnapshot(context).scheduledAlerts

        // Skip redundant churn if nothing relevant changed and alarms are still ahead
        val anyAlertsEnabled = preferences.notificationsEnabled || preferences.prepReminderEnabled
        val hasFutureAlert = existingAlerts.any { it.triggerEpochMs > now.toEpochMilli() }
        if (!forceReschedule &&
            fingerprint == previousFingerprint &&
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
                asrSchool = preferences.asrSchool
            )
        }

        val useExact = canScheduleExactAlarms()
        val scheduledRequestCodes = mutableSetOf<Int>()
        val scheduledSummaries = mutableListOf<ScheduledAlertSummary>()
        val leadMinutes = preferences.notificationMinutesBefore.takeIf { it in setOf(5, 10, 15) } ?: 0

        for (dayIndex in 0..2) {
            val dailyTimes = daysToCompute[dayIndex]
            val nextDayTimes = daysToCompute[dayIndex + 1]
            val dateKey = dailyTimes.date.toString()

            PrayerName.entries.forEach { prayer ->
                val prayerZdt = dailyTimes.timeFor(prayer)
                val prayerInstant = prayerZdt.toInstant()
                val formattedPrayerTime = prayerZdt.format(timeFormatter)

                val (nextLabel, nextZdt) = nextEventFor(prayer, dailyTimes, nextDayTimes)
                val nextEpochMs = nextZdt.toInstant().toEpochMilli()

                // 0. Independent Wudu / Prayer Preparation reminder per prayer
                if (preferences.isPrepEnabledFor(prayer)) {
                    val prepMins = preferences.prepMinutesFor(prayer)
                    val prepTrigger = prayerInstant.minusSeconds(prepMins * 60L)
                    if (prepTrigger.isAfter(now.plusSeconds(2))) {
                        val requestCode = requestCodeForPrep(dayIndex, prayer)
                        val eventKey = "${dateKey}_${prayer.name}_WUDU_PREP_${prepMins}"
                        val pendingIntent = buildAlertPendingIntent(
                            requestCode = requestCode,
                            prayer = prayer,
                            cityLabel = location.formattedLabel,
                            formattedPrayerTime = formattedPrayerTime,
                            prayerEpochMs = prayerInstant.toEpochMilli(),
                            triggerEpochMs = prepTrigger.toEpochMilli(),
                            nextPrayerName = nextLabel,
                            nextPrayerEpochMs = nextEpochMs,
                            isPrePrayer = true,
                            isWuduPrep = true,
                            leadMinutes = prepMins,
                            alertMode = PrayerAlertMode.SHORT_ADHAN,
                            soundId = preferences.selectedAdhanSound.id,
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
                                leadMinutes = prepMins,
                                alertMode = PrayerAlertMode.SHORT_ADHAN,
                                formattedPrayerTime = formattedPrayerTime,
                                isWuduPrep = true
                            )
                        )
                    }
                }

                val alertMode = preferences.alertModeFor(prayer)
                if (alertMode == PrayerAlertMode.OFF) return@forEach

                // 1. Pre-prayer reminder (5, 10, or 15 min before)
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
                            isPrePrayer = true,
                            isWuduPrep = false,
                            leadMinutes = leadMinutes,
                            alertMode = alertMode,
                            soundId = preferences.selectedAdhanSound.id,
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
                        isPrePrayer = false,
                        isWuduPrep = false,
                        leadMinutes = 0,
                        alertMode = alertMode,
                        soundId = preferences.selectedAdhanSound.id,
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

    fun triggerTestNotification(preferences: UserPreferences, modeOverride: PrayerAlertMode? = null) {
        AdhanSoundHelper.ensureAllChannels(context)
        NotificationStateStore.savePreferencesSnapshot(context, preferences)

        val now = Instant.now()
        val location = preferences.location
        val nextPrayer = location?.let {
            PrayerTimeCalculator.computeNextPrayer(
                now = now,
                location = it,
                method = preferences.calculationMethod,
                asrSchool = preferences.asrSchool
            )
        }

        val prayer = nextPrayer?.prayer ?: PrayerName.DHUHR
        val prayerZdt = nextPrayer?.time ?: now.plusSeconds(300).atZone(ZoneId.systemDefault())
        val formatter = DateTimeFormatter.ofPattern(
            if (preferences.use24HourFormat) "HH:mm" else "h:mm a",
            Locale.ENGLISH
        )
        val effectiveMode = modeOverride ?: preferences.alertModeFor(prayer).let {
            if (it == PrayerAlertMode.OFF) PrayerAlertMode.SHORT_ADHAN else it
        }

        val testIntent = Intent(context, PrayerNotificationReceiver::class.java).apply {
            action = PrayerNotificationReceiver.ACTION_PRAYER_ALERT
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_NAME, prayer.displayName)
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_ENUM, prayer.name)
            putExtra(
                PrayerNotificationReceiver.EXTRA_CITY_LABEL,
                location?.formattedLabel ?: "Test Location"
            )
            putExtra(PrayerNotificationReceiver.EXTRA_TIME_TEXT, prayerZdt.format(formatter))
            putExtra(PrayerNotificationReceiver.EXTRA_PRAYER_EPOCH_MS, prayerZdt.toInstant().toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_TRIGGER_EPOCH_MS, now.toEpochMilli())
            putExtra(PrayerNotificationReceiver.EXTRA_IS_PRE_PRAYER, true)
            putExtra(PrayerNotificationReceiver.EXTRA_IS_TEST, true)
            putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, REQUEST_CODE_TEST)
            putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, effectiveMode.name)
            putExtra(PrayerNotificationReceiver.EXTRA_ADHAN_SOUND_ID, preferences.selectedAdhanSound.id)
        }
        context.sendBroadcast(testIntent)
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
                asrSchool = preferences.asrSchool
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
            putExtra(PrayerNotificationReceiver.EXTRA_LEAD_MINUTES, leadMins)
            putExtra(PrayerNotificationReceiver.EXTRA_IS_TEST, true)
            putExtra(PrayerNotificationReceiver.EXTRA_NOTIFICATION_ID, REQUEST_CODE_TEST_PREP)
            putExtra(PrayerNotificationReceiver.EXTRA_ALERT_MODE, PrayerAlertMode.SHORT_ADHAN.name)
            putExtra(PrayerNotificationReceiver.EXTRA_ADHAN_SOUND_ID, preferences.selectedAdhanSound.id)
        }
        context.sendBroadcast(testIntent)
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
        isPrePrayer: Boolean,
        isWuduPrep: Boolean,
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
            putExtra(PrayerNotificationReceiver.EXTRA_IS_PRE_PRAYER, isPrePrayer)
            putExtra(PrayerNotificationReceiver.EXTRA_IS_WUDU_PREP, isWuduPrep)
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
    ): Pair<String, ZonedDateTime> = when (prayer) {
        PrayerName.FAJR -> "Sunrise" to today.sunrise
        PrayerName.DHUHR -> PrayerName.ASR.displayName to today.asr
        PrayerName.ASR -> PrayerName.MAGHRIB.displayName to today.maghrib
        PrayerName.MAGHRIB -> PrayerName.ISHA.displayName to today.isha
        PrayerName.ISHA -> PrayerName.FAJR.displayName to tomorrow.fajr
    }

    private fun computeFingerprint(prefs: UserPreferences, systemZoneId: String): String {
        val loc = prefs.location
        val locPart = if (loc == null) {
            "none"
        } else {
            "${loc.city}|${loc.latitude}|${loc.longitude}|${loc.timeZoneId}"
        }
        val modesPart = PrayerName.entries.joinToString(",") {
            "${it.name}=${prefs.alertModeFor(it).name}"
        }
        val prepPart = PrayerName.entries.joinToString(",") {
            "${it.name}=${prefs.isPrepEnabledFor(it)}:${prefs.prepMinutesFor(it)}"
        }
        return listOf(
            locPart,
            prefs.calculationMethod.name,
            prefs.asrSchool.name,
            prefs.use24HourFormat.toString(),
            prefs.notificationsEnabled.toString(),
            prefs.notificationMinutesBefore.toString(),
            prefs.selectedAdhanSound.id,
            prefs.respectDndAndSilentMode.toString(),
            modesPart,
            prefs.prepReminderEnabled.toString(),
            prepPart,
            systemZoneId,
            LocalDate.now().toString()
        ).joinToString("#")
    }

    companion object {
        private const val REQUEST_CODE_MIDNIGHT_ROLLOVER = 2990
        private const val REQUEST_CODE_TEST = 2995
        private const val REQUEST_CODE_TEST_PREP = 2996

        fun requestCodeFor(dayIndex: Int, prayer: PrayerName, isPrePrayer: Boolean): Int {
            val phaseOffset = if (isPrePrayer) 100 else 0
            return 2000 + phaseOffset + dayIndex * 10 + prayer.ordinal
        }

        fun requestCodeForPrep(dayIndex: Int, prayer: PrayerName): Int {
            return 3000 + dayIndex * 10 + prayer.ordinal
        }
    }
}
