package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.domain.model.DailyReminderPreferences
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class DailyReminderScheduler(private val context: Context) {

    fun canScheduleExactAlarms(): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun syncDailySchedule(
        preferences: DailyReminderPreferences,
        reason: String = "daily_prefs_updated",
        forceReschedule: Boolean = false,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ) {
        AdhanSoundHelper.ensureAllChannels(context)
        DailyReminderStateStore.savePreferencesSnapshot(context, preferences)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        if (!preferences.enabled) {
            cancelExisting(alarmManager)
            DailyReminderStateStore.nextScheduleVersion(context)
            DailyReminderStateStore.saveScheduledMetadata(
                context = context,
                triggerEpochMs = 0L,
                usedExact = canScheduleExactAlarms(),
                reason = reason
            )
            return
        }

        val triggerZdt = computeNextTriggerZonedDateTime(preferences, now, zone, context)
        val triggerMs = triggerZdt.toInstant().toEpochMilli()
        val existingMs = DailyReminderStateStore.scheduledTriggerEpochMs(context)
        val useExact = canScheduleExactAlarms()
        val prevUsedExact = DailyReminderStateStore.usedExactAlarms(context)
        val currentPending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_DAILY_REMINDER,
            Intent(context, DailyReminderReceiver::class.java).apply {
                action = DailyReminderReceiver.ACTION_DAILY_REMINDER
            },
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )

        if (!forceReschedule && existingMs == triggerMs && prevUsedExact == useExact && currentPending != null) {
            return
        }

        cancelExisting(alarmManager)
        val version = DailyReminderStateStore.nextScheduleVersion(context)

        val intent = Intent(context, DailyReminderReceiver::class.java).apply {
            action = DailyReminderReceiver.ACTION_DAILY_REMINDER
            putExtra(DailyReminderReceiver.EXTRA_SCHEDULE_VERSION, version)
            putExtra(DailyReminderReceiver.EXTRA_TARGET_DATE_KEY, triggerZdt.toLocalDate().toString())
            putExtra(DailyReminderReceiver.EXTRA_SHOW_ENGLISH, preferences.showEnglishMeaning)
            putExtra(DailyReminderReceiver.EXTRA_SHOW_MALAYALAM, preferences.showMalayalamMeaning)
            putExtra(DailyReminderReceiver.EXTRA_IS_TEST, false)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_DAILY_REMINDER,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        scheduleAlarmCompat(alarmManager, triggerMs, pendingIntent, useExact)
        DailyReminderStateStore.saveScheduledMetadata(
            context = context,
            triggerEpochMs = triggerMs,
            usedExact = useExact,
            reason = reason
        )
    }

    fun triggerTestReminder(preferences: DailyReminderPreferences) {
        AdhanSoundHelper.ensureAllChannels(context)
        DailyReminderStateStore.savePreferencesSnapshot(context, preferences)
        val intent = Intent(context, DailyReminderReceiver::class.java).apply {
            action = DailyReminderReceiver.ACTION_DAILY_REMINDER
            putExtra(
                DailyReminderReceiver.EXTRA_TARGET_DATE_KEY,
                Instant.now().atZone(ZoneId.systemDefault()).toLocalDate().toString()
            )
            putExtra(DailyReminderReceiver.EXTRA_SHOW_ENGLISH, preferences.showEnglishMeaning)
            putExtra(DailyReminderReceiver.EXTRA_SHOW_MALAYALAM, preferences.showMalayalamMeaning)
            putExtra(DailyReminderReceiver.EXTRA_IS_TEST, true)
        }
        context.sendBroadcast(intent)
    }

    private fun computeNextTriggerZonedDateTime(
        preferences: DailyReminderPreferences,
        now: Instant,
        zone: ZoneId,
        context: Context
    ): ZonedDateTime {
        val localNow = now.atZone(zone)
        val localToday = localNow.toLocalDate()
        val chosenTime = LocalTime.of(
            preferences.hour.coerceIn(0, 23),
            preferences.minute.coerceIn(0, 59)
        )
        val todayTrigger = ZonedDateTime.of(localToday, chosenTime, zone)
        val alreadyDeliveredToday = DailyReminderStateStore.wasDeliveredForDate(context, localToday.toString())

        return if (todayTrigger.toInstant().isAfter(now.plusSeconds(2)) && !alreadyDeliveredToday) {
            todayTrigger
        } else {
            ZonedDateTime.of(localToday.plusDays(1), chosenTime, zone)
        }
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

    private fun cancelExisting(alarmManager: AlarmManager) {
        val intent = Intent(context, DailyReminderReceiver::class.java).apply {
            action = DailyReminderReceiver.ACTION_DAILY_REMINDER
        }
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_DAILY_REMINDER,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pending != null) {
            alarmManager.cancel(pending)
            pending.cancel()
        }
    }

    companion object {
        const val REQUEST_CODE_DAILY_REMINDER = 3201
    }
}
