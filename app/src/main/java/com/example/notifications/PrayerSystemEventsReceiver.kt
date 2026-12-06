package com.example.notifications

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.widgets.WidgetUpdateCoordinator

/**
 * Reschedules prayer alarms reliably on device reboot, Direct Boot, app upgrade,
 * timezone changes, manual clock changes, midnight date change, and exact alarm permission grant.
 */
class PrayerSystemEventsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val supported = action in SUPPORTED_ACTIONS
        if (!supported) return

        val pendingResult = runCatching { goAsync() }.getOrNull()
        try {
            val savedPrefs = NotificationStateStore.loadPreferencesSnapshot(context)
            if (savedPrefs != null) {
                PrayerNotificationScheduler(context).syncSchedule(
                    preferences = savedPrefs,
                    reason = action,
                    forceReschedule = true
                )
                WorshipReminderScheduler(context).syncAll(
                    preferences = savedPrefs,
                    reason = action,
                    forceReschedule = true
                )
            }
            val dailySnapshot = DailyReminderStateStore.loadPreferencesSnapshot(context)
            if (dailySnapshot != null) {
                DailyReminderScheduler(context).syncDailySchedule(
                    preferences = dailySnapshot,
                    reason = action,
                    forceReschedule = true
                )
            }
            WidgetUpdateCoordinator.refreshAllWidgets(context)
        } finally {
            pendingResult?.finish()
        }
    }

    companion object {
        val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON",
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        )
    }
}
