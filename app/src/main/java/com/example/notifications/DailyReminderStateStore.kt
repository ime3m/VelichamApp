package com.example.notifications

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import com.example.domain.model.DailyReminderPreferences

object DailyReminderStateStore {

    private const val PREFS_NAME = "velicham_daily_reminder_state"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_HOUR = "hour"
    private const val KEY_MINUTE = "minute"
    private const val KEY_SHOW_ENGLISH = "show_english"
    private const val KEY_SHOW_MALAYALAM = "show_malayalam"
    private const val KEY_HAS_SNAPSHOT = "has_snapshot"
    private const val KEY_SCHEDULE_VERSION = "schedule_version"
    private const val KEY_TRIGGER_EPOCH_MS = "trigger_epoch_ms"
    private const val KEY_LAST_DELIVERED_DATE = "last_delivered_date"
    private const val KEY_USED_EXACT = "used_exact"
    private const val KEY_LAST_SYNC_REASON = "last_sync_reason"

    @Volatile
    private var migratedToDeviceProtected = false

    private fun prefs(context: Context): SharedPreferences {
        val appContext = context.applicationContext ?: context
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val deContext = appContext.createDeviceProtectedStorageContext()
            if (!migratedToDeviceProtected && NotificationStateStore.isUserUnlocked(appContext)) {
                val dePrefs = deContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                if (!dePrefs.getBoolean(KEY_HAS_SNAPSHOT, false)) {
                    runCatching { deContext.moveSharedPreferencesFrom(appContext, PREFS_NAME) }
                }
                migratedToDeviceProtected = true
            }
            return deContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }
        return appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun savePreferencesSnapshot(context: Context, prefs: DailyReminderPreferences) {
        prefs(context)
            .edit()
            .putBoolean(KEY_HAS_SNAPSHOT, true)
            .putBoolean(KEY_ENABLED, prefs.enabled)
            .putInt(KEY_HOUR, prefs.hour.coerceIn(0, 23))
            .putInt(KEY_MINUTE, prefs.minute.coerceIn(0, 59))
            .putBoolean(KEY_SHOW_ENGLISH, prefs.showEnglishMeaning)
            .putBoolean(KEY_SHOW_MALAYALAM, prefs.showMalayalamMeaning)
            .apply()
    }

    fun loadPreferencesSnapshot(context: Context): DailyReminderPreferences? {
        val sp = prefs(context)
        if (!sp.getBoolean(KEY_HAS_SNAPSHOT, false)) return null
        return DailyReminderPreferences(
            enabled = sp.getBoolean(KEY_ENABLED, false),
            hour = sp.getInt(KEY_HOUR, 7).coerceIn(0, 23),
            minute = sp.getInt(KEY_MINUTE, 30).coerceIn(0, 59),
            showEnglishMeaning = sp.getBoolean(KEY_SHOW_ENGLISH, true),
            showMalayalamMeaning = sp.getBoolean(KEY_SHOW_MALAYALAM, true)
        )
    }

    fun nextScheduleVersion(context: Context): Long {
        val sp = prefs(context)
        val next = sp.getLong(KEY_SCHEDULE_VERSION, 0L) + 1L
        sp.edit().putLong(KEY_SCHEDULE_VERSION, next).apply()
        return next
    }

    fun currentScheduleVersion(context: Context): Long =
        prefs(context).getLong(KEY_SCHEDULE_VERSION, 0L)

    fun saveScheduledMetadata(
        context: Context,
        triggerEpochMs: Long,
        usedExact: Boolean,
        reason: String
    ) {
        prefs(context)
            .edit()
            .putLong(KEY_TRIGGER_EPOCH_MS, triggerEpochMs)
            .putBoolean(KEY_USED_EXACT, usedExact)
            .putString(KEY_LAST_SYNC_REASON, reason)
            .apply()
    }

    fun scheduledTriggerEpochMs(context: Context): Long =
        prefs(context).getLong(KEY_TRIGGER_EPOCH_MS, 0L)

    fun usedExactAlarms(context: Context): Boolean =
        prefs(context).getBoolean(KEY_USED_EXACT, false)

    fun markDeliveredForDate(context: Context, localDateKey: String) {
        prefs(context)
            .edit()
            .putString(KEY_LAST_DELIVERED_DATE, localDateKey)
            .apply()
    }

    fun wasDeliveredForDate(context: Context, localDateKey: String): Boolean {
        val stored = prefs(context).getString(KEY_LAST_DELIVERED_DATE, null)
        return stored == localDateKey
    }

    fun clearAllForTesting(context: Context) {
        migratedToDeviceProtected = false
        prefs(context)
            .edit()
            .clear()
            .commit()
    }
}
