package com.example.notifications

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.reminders.DailyReminderRepository
import com.example.domain.model.DailyIslamicReminder
import com.example.ui.navigation.VelichamRoutes
import java.time.LocalDate

class DailyReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_DAILY_REMINDER) return
        val pendingResult = runCatching { goAsync() }.getOrNull()
        try {
            val isTest = intent.getBooleanExtra(EXTRA_IS_TEST, false)
            val expectedVersion = intent.getLongExtra(EXTRA_SCHEDULE_VERSION, -1L)
            val currentVersion = DailyReminderStateStore.currentScheduleVersion(context)
            if (!isTest && expectedVersion > 0L && currentVersion > 0L && expectedVersion != currentVersion) {
                return
            }

            val snapshot = DailyReminderStateStore.loadPreferencesSnapshot(context)
            if (!isTest && snapshot?.enabled == false) {
                return
            }

            val dateKey = intent.getStringExtra(EXTRA_TARGET_DATE_KEY) ?: LocalDate.now().toString()
            if (!isTest && DailyReminderStateStore.wasDeliveredForDate(context, dateKey)) {
                return
            }

            val targetDate = runCatching { LocalDate.parse(dateKey) }.getOrDefault(LocalDate.now())
            val repo = DailyReminderRepository(context.applicationContext)
            val reminder = repo.getReminderForDateBlocking(targetDate) ?: return

            val showEnglish = intent.getBooleanExtra(
                EXTRA_SHOW_ENGLISH,
                snapshot?.showEnglishMeaning ?: true
            )
            val showMalayalam = intent.getBooleanExtra(
                EXTRA_SHOW_MALAYALAM,
                snapshot?.showMalayalamMeaning ?: true
            )

            postDailyReminderNotification(
                context = context,
                reminder = reminder,
                showEnglish = showEnglish,
                showMalayalam = showMalayalam,
                isTest = isTest
            )

            if (!isTest) {
                DailyReminderStateStore.markDeliveredForDate(context, dateKey)
                val prefs = snapshot ?: return
                if (prefs.enabled) {
                    DailyReminderScheduler(context).syncDailySchedule(
                        preferences = prefs,
                        reason = "daily_rollover",
                        forceReschedule = true
                    )
                }
            }
        } finally {
            pendingResult?.finish()
        }
    }

    private fun postDailyReminderNotification(
        context: Context,
        reminder: DailyIslamicReminder,
        showEnglish: Boolean,
        showMalayalam: Boolean,
        isTest: Boolean
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        AdhanSoundHelper.ensureAllChannels(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_NAVIGATE_ROUTE, VelichamRoutes.DAILY_REMINDERS)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN_APP,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val titlePrefix = if (isTest) "Preview · " else ""
        val title = "$titlePrefix${reminder.category.displayName} · ${reminder.title}"

        val bigTextBuilder = StringBuilder()
        bigTextBuilder.append(reminder.arabicText)
        if (showEnglish && reminder.englishMeaning.isNotBlank()) {
            bigTextBuilder.append("\n\n").append(reminder.englishMeaning)
        }
        if (showMalayalam && reminder.malayalamMeaning.isNotBlank()) {
            bigTextBuilder.append("\n\n").append(reminder.malayalamMeaning)
        }
        bigTextBuilder.append("\n\n— ").append(reminder.sourceReference)

        val compactSummary = when {
            showEnglish && reminder.englishMeaning.isNotBlank() ->
                "${reminder.englishMeaning} — ${reminder.sourceReference}"
            showMalayalam && reminder.malayalamMeaning.isNotBlank() ->
                "${reminder.malayalamMeaning} — ${reminder.sourceReference}"
            else ->
                "${reminder.arabicText} — ${reminder.sourceReference}"
        }

        val notification = NotificationCompat.Builder(context, AdhanSoundHelper.CHANNEL_DAILY_REMINDER)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(compactSummary)
            .setSubText(reminder.sourceReference)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(bigTextBuilder.toString())
            )
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        manager.notify(NOTIFICATION_ID_DAILY_REMINDER, notification)
    }

    companion object {
        const val ACTION_DAILY_REMINDER = "com.example.velicham.ACTION_DAILY_REMINDER"
        const val EXTRA_SCHEDULE_VERSION = "extra_daily_schedule_version"
        const val EXTRA_TARGET_DATE_KEY = "extra_daily_target_date_key"
        const val EXTRA_SHOW_ENGLISH = "extra_daily_show_english"
        const val EXTRA_SHOW_MALAYALAM = "extra_daily_show_malayalam"
        const val EXTRA_IS_TEST = "extra_daily_is_test"
        const val EXTRA_NAVIGATE_ROUTE = "extra_velicham_navigate_route"
        private const val REQUEST_CODE_OPEN_APP = 3205
        private const val NOTIFICATION_ID_DAILY_REMINDER = 3202
    }
}
