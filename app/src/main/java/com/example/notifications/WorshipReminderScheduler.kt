package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.UserManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.hijri.HijriCalendarEngine
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.PrayerTimeCalculator
import com.example.ui.navigation.VelichamRoutes
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class WorshipAlertKind(val titlePrefix: String, val targetRoute: String) {
    MORNING_ADHKAR("Morning Adhkar", VelichamRoutes.ADHKAR),
    EVENING_ADHKAR("Evening Adhkar", VelichamRoutes.ADHKAR),
    RAMADAN_SUHOOR("Suhoor Reminder", VelichamRoutes.RAMADAN),
    RAMADAN_IFTAR("Iftar Time", VelichamRoutes.RAMADAN),
    RAMADAN_LAYLAT_QADR("Last 10 Nights · Laylat al-Qadr", VelichamRoutes.RAMADAN)
}

data class WorshipScheduledAlert(
    val eventKey: String,
    val kind: WorshipAlertKind,
    val triggerEpochMs: Long,
    val title: String,
    val body: String
)

object WorshipReminderStateStore {
    private const val PREFS_NAME = "velicham_worship_reminders"
    private const val KEY_VERSION = "version"
    private const val KEY_FINGERPRINT = "fingerprint"
    private const val KEY_ALERTS_JSON = "alerts_json"
    private const val KEY_REQUEST_CODES = "request_codes"
    private const val KEY_DELIVERED = "delivered_json"
    private const val RETENTION_MS = 10L * 24L * 60L * 60L * 1000L

    private fun storageContext(context: Context): Context {
        val appContext = context.applicationContext ?: context
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            appContext.createDeviceProtectedStorageContext()
        } else {
            appContext
        }
    }

    private fun prefs(context: Context): SharedPreferences =
        storageContext(context).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun currentVersion(context: Context): Long = prefs(context).getLong(KEY_VERSION, 0L)

    @Synchronized
    fun currentFingerprint(context: Context): String =
        prefs(context).getString(KEY_FINGERPRINT, "").orEmpty()

    @Synchronized
    fun beginCycle(context: Context, fingerprint: String): Long {
        val sp = prefs(context)
        val next = sp.getLong(KEY_VERSION, 0L) + 1L
        sp.edit()
            .putLong(KEY_VERSION, next)
            .putString(KEY_FINGERPRINT, fingerprint)
            .apply()
        return next
    }

    @Synchronized
    fun activeRequestCodes(context: Context): Set<Int> {
        return prefs(context).getStringSet(KEY_REQUEST_CODES, emptySet()).orEmpty()
            .mapNotNull { it.toIntOrNull() }
            .toSet()
    }

    @Synchronized
    fun saveScheduled(
        context: Context,
        requestCodes: Set<Int>,
        alerts: List<WorshipScheduledAlert>
    ) {
        val arr = JSONArray()
        alerts.forEach { a ->
            arr.put(
                JSONObject().apply {
                    put("eventKey", a.eventKey)
                    put("kind", a.kind.name)
                    put("triggerEpochMs", a.triggerEpochMs)
                    put("title", a.title)
                    put("body", a.body)
                }
            )
        }
        prefs(context).edit()
            .putStringSet(KEY_REQUEST_CODES, requestCodes.map { it.toString() }.toSet())
            .putString(KEY_ALERTS_JSON, arr.toString())
            .apply()
    }

    @Synchronized
    fun loadScheduled(context: Context): List<WorshipScheduledAlert> {
        val raw = prefs(context).getString(KEY_ALERTS_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val kind = WorshipAlertKind.valueOf(o.getString("kind"))
                    add(
                        WorshipScheduledAlert(
                            eventKey = o.getString("eventKey"),
                            kind = kind,
                            triggerEpochMs = o.getLong("triggerEpochMs"),
                            title = o.getString("title"),
                            body = o.getString("body")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun markDeliveredIfNew(context: Context, eventKey: String, nowEpochMs: Long): Boolean {
        val sp = prefs(context)
        val raw = sp.getString(KEY_DELIVERED, null)
        val map = runCatching {
            val obj = if (raw.isNullOrBlank()) JSONObject() else JSONObject(raw)
            val result = mutableMapOf<String, Long>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val ts = obj.optLong(k, 0L)
                if (nowEpochMs - ts <= RETENTION_MS) {
                    result[k] = ts
                }
            }
            result
        }.getOrElse { mutableMapOf() }

        if (map.containsKey(eventKey)) return false
        map[eventKey] = nowEpochMs
        val out = JSONObject()
        map.forEach { (k, v) -> out.put(k, v) }
        sp.edit().putString(KEY_DELIVERED, out.toString()).apply()
        return true
    }

    @Synchronized
    fun clearAllForTesting(context: Context) {
        prefs(context).edit().clear().commit()
    }
}

class WorshipReminderScheduler(private val context: Context) {

    fun canScheduleExactAlarms(): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun syncAll(
        preferences: UserPreferences,
        reason: String = "prefs_updated",
        forceReschedule: Boolean = false,
        now: Instant = Instant.now()
    ) {
        AdhanSoundHelper.ensureAllChannels(context)
        val zone = preferences.location?.zoneId ?: ZoneId.systemDefault()
        val fingerprint = computeFingerprint(preferences, zone.id, now.atZone(zone).toLocalDate())
        val existing = WorshipReminderStateStore.loadScheduled(context)
        val anyEnabled = preferences.adhkarReminder.morningEnabled ||
            preferences.adhkarReminder.eveningEnabled ||
            preferences.ramadanReminder.suhoorEnabled ||
            preferences.ramadanReminder.iftarEnabled ||
            preferences.ramadanReminder.laylatAlQadrEnabled
        val hasFuture = existing.any { it.triggerEpochMs > now.toEpochMilli() }

        if (!forceReschedule &&
            fingerprint == WorshipReminderStateStore.currentFingerprint(context) &&
            (!anyEnabled || hasFuture)
        ) {
            return
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancelExisting(alarmManager)

        val version = WorshipReminderStateStore.beginCycle(context, fingerprint)
        if (!anyEnabled) {
            WorshipReminderStateStore.saveScheduled(context, emptySet(), emptyList())
            return
        }

        val useExact = canScheduleExactAlarms()
        val localToday = now.atZone(zone).toLocalDate()
        val formatter = DateTimeFormatter.ofPattern(
            if (preferences.use24HourFormat) "HH:mm" else "h:mm a",
            Locale.ENGLISH
        )

        val scheduledCodes = mutableSetOf<Int>()
        val scheduledAlerts = mutableListOf<WorshipScheduledAlert>()

        // 1. Morning & Evening Adhkar (next 3 days)
        val adhkar = preferences.adhkarReminder
        for (dayIndex in 0..2) {
            val date = localToday.plusDays(dayIndex.toLong())
            if (adhkar.morningEnabled) {
                val zdt = ZonedDateTime.of(
                    date,
                    LocalTime.of(adhkar.morningHour.coerceIn(0, 23), adhkar.morningMinute.coerceIn(0, 59)),
                    zone
                )
                if (zdt.toInstant().isAfter(now.plusSeconds(2))) {
                    val code = REQUEST_BASE_ADHKAR_MORNING + dayIndex
                    val key = "${date}_MORNING_ADHKAR"
                    val title = "Morning Adhkar · Remembrance of Allah"
                    val body = "Begin your morning with authentic Adhkar and protection supplications."
                    scheduleItem(
                        alarmManager = alarmManager,
                        requestCode = code,
                        kind = WorshipAlertKind.MORNING_ADHKAR,
                        triggerEpochMs = zdt.toInstant().toEpochMilli(),
                        title = title,
                        body = body,
                        eventKey = key,
                        version = version,
                        useExact = useExact,
                        codesOut = scheduledCodes,
                        alertsOut = scheduledAlerts
                    )
                }
            }

            if (adhkar.eveningEnabled) {
                val zdt = ZonedDateTime.of(
                    date,
                    LocalTime.of(adhkar.eveningHour.coerceIn(0, 23), adhkar.eveningMinute.coerceIn(0, 59)),
                    zone
                )
                if (zdt.toInstant().isAfter(now.plusSeconds(2))) {
                    val code = REQUEST_BASE_ADHKAR_EVENING + dayIndex
                    val key = "${date}_EVENING_ADHKAR"
                    val title = "Evening Adhkar · Remembrance of Allah"
                    val body = "Pause for your authentic evening Adhkar and Quranic protection."
                    scheduleItem(
                        alarmManager = alarmManager,
                        requestCode = code,
                        kind = WorshipAlertKind.EVENING_ADHKAR,
                        triggerEpochMs = zdt.toInstant().toEpochMilli(),
                        title = title,
                        body = body,
                        eventKey = key,
                        version = version,
                        useExact = useExact,
                        codesOut = scheduledCodes,
                        alertsOut = scheduledAlerts
                    )
                }
            }
        }

        // 2. Ramadan Suhoor, Iftar & Last 10 Nights (next 3 days when inside Ramadan)
        val ramadan = preferences.ramadanReminder
        val location = preferences.location
        if (location != null && (ramadan.suhoorEnabled || ramadan.iftarEnabled || ramadan.laylatAlQadrEnabled)) {
            for (dayIndex in 0..2) {
                val date = localToday.plusDays(dayIndex.toLong())
                val hijri = HijriCalendarEngine.computeAdjustedHijriDate(date, preferences.hijriOffsetDays)
                if (hijri.monthNumber != 9) continue // Month 9 = Ramadan

                val times = PrayerTimeCalculator.calculateDailyTimes(
                    date = date,
                    location = location,
                    method = preferences.calculationMethod,
                    asrSchool = preferences.asrSchool,
                    minuteAdjustments = preferences.manualMinuteOffsets
                )

                if (ramadan.suhoorEnabled) {
                    val leadMins = ramadan.suhoorMinutesBefore.coerceIn(5, 90)
                    val suhoorZdt = times.fajr.minusMinutes(leadMins.toLong())
                    if (suhoorZdt.toInstant().isAfter(now.plusSeconds(2))) {
                        val code = REQUEST_BASE_RAMADAN_SUHOOR + dayIndex
                        val key = "${date}_RAMADAN_SUHOOR_${leadMins}"
                        val title = "Suhoor Ends in $leadMins min · Day ${hijri.day} Ramadan"
                        val body = "Fajr is at ${times.fajr.format(formatter)} in ${location.formattedLabel}."
                        scheduleItem(
                            alarmManager = alarmManager,
                            requestCode = code,
                            kind = WorshipAlertKind.RAMADAN_SUHOOR,
                            triggerEpochMs = suhoorZdt.toInstant().toEpochMilli(),
                            title = title,
                            body = body,
                            eventKey = key,
                            version = version,
                            useExact = useExact,
                            codesOut = scheduledCodes,
                            alertsOut = scheduledAlerts
                        )
                    }
                }

                if (ramadan.iftarEnabled) {
                    val iftarZdt = times.maghrib
                    if (iftarZdt.toInstant().isAfter(now.plusSeconds(2))) {
                        val code = REQUEST_BASE_RAMADAN_IFTAR + dayIndex
                        val key = "${date}_RAMADAN_IFTAR"
                        val title = "Iftar Time (Maghrib) · ${iftarZdt.format(formatter)}"
                        val body = "Ramadan Day ${hijri.day} sunset in ${location.formattedLabel}. Dhahaba az-zama'u wabtallatil-'uruq."
                        scheduleItem(
                            alarmManager = alarmManager,
                            requestCode = code,
                            kind = WorshipAlertKind.RAMADAN_IFTAR,
                            triggerEpochMs = iftarZdt.toInstant().toEpochMilli(),
                            title = title,
                            body = body,
                            eventKey = key,
                            version = version,
                            useExact = useExact,
                            codesOut = scheduledCodes,
                            alertsOut = scheduledAlerts
                        )
                    }
                }

                // Odd nights of the last 10 nights begin after Maghrib on days 20, 22, 24, 26, 28
                // (leading into odd Ramadan nights 21, 23, 25, 27, 29).
                if (ramadan.laylatAlQadrEnabled && hijri.day in setOf(20, 22, 24, 26, 28)) {
                    val oddNightNumber = hijri.day + 1
                    val nightReminderZdt = times.isha
                    if (nightReminderZdt.toInstant().isAfter(now.plusSeconds(2))) {
                        val code = REQUEST_BASE_RAMADAN_QADR + dayIndex
                        val key = "${date}_RAMADAN_QADR_${oddNightNumber}"
                        val title = "Night $oddNightNumber of Ramadan · Seek Laylat al-Qadr"
                        val body = "Odd night of the Last Ten Nights. Recite: Allahumma innaka 'afuwwun tuhibbul-'afwa fa'fu 'anni."
                        scheduleItem(
                            alarmManager = alarmManager,
                            requestCode = code,
                            kind = WorshipAlertKind.RAMADAN_LAYLAT_QADR,
                            triggerEpochMs = nightReminderZdt.toInstant().toEpochMilli(),
                            title = title,
                            body = body,
                            eventKey = key,
                            version = version,
                            useExact = useExact,
                            codesOut = scheduledCodes,
                            alertsOut = scheduledAlerts
                        )
                    }
                }
            }
        }

        WorshipReminderStateStore.saveScheduled(
            context = context,
            requestCodes = scheduledCodes,
            alerts = scheduledAlerts.sortedBy { it.triggerEpochMs }
        )
    }

    fun triggerTestAdhkarReminder(isMorning: Boolean) {
        val kind = if (isMorning) WorshipAlertKind.MORNING_ADHKAR else WorshipAlertKind.EVENING_ADHKAR
        val intent = Intent(context, WorshipReminderReceiver::class.java).apply {
            action = WorshipReminderReceiver.ACTION_WORSHIP_REMINDER
            putExtra(WorshipReminderReceiver.EXTRA_KIND, kind.name)
            putExtra(
                WorshipReminderReceiver.EXTRA_TITLE,
                if (isMorning) "Preview · Morning Adhkar" else "Preview · Evening Adhkar"
            )
            putExtra(
                WorshipReminderReceiver.EXTRA_BODY,
                "Authentic daily Adhkar reminder with Arabic text and verified references."
            )
            putExtra(WorshipReminderReceiver.EXTRA_NOTIFICATION_ID, 4901)
            putExtra(WorshipReminderReceiver.EXTRA_IS_TEST, true)
        }
        context.sendBroadcast(intent)
    }

    private fun scheduleItem(
        alarmManager: AlarmManager,
        requestCode: Int,
        kind: WorshipAlertKind,
        triggerEpochMs: Long,
        title: String,
        body: String,
        eventKey: String,
        version: Long,
        useExact: Boolean,
        codesOut: MutableSet<Int>,
        alertsOut: MutableList<WorshipScheduledAlert>
    ) {
        val intent = Intent(context, WorshipReminderReceiver::class.java).apply {
            action = WorshipReminderReceiver.ACTION_WORSHIP_REMINDER
            putExtra(WorshipReminderReceiver.EXTRA_KIND, kind.name)
            putExtra(WorshipReminderReceiver.EXTRA_TITLE, title)
            putExtra(WorshipReminderReceiver.EXTRA_BODY, body)
            putExtra(WorshipReminderReceiver.EXTRA_EVENT_KEY, eventKey)
            putExtra(WorshipReminderReceiver.EXTRA_SCHEDULE_VERSION, version)
            putExtra(WorshipReminderReceiver.EXTRA_NOTIFICATION_ID, requestCode)
            putExtra(WorshipReminderReceiver.EXTRA_IS_TEST, false)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (useExact) {
            runCatching {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerEpochMs, pi)
            }.onFailure {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerEpochMs, pi)
            }
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerEpochMs, pi)
        }
        codesOut.add(requestCode)
        alertsOut.add(
            WorshipScheduledAlert(
                eventKey = eventKey,
                kind = kind,
                triggerEpochMs = triggerEpochMs,
                title = title,
                body = body
            )
        )
    }

    private fun cancelExisting(alarmManager: AlarmManager) {
        val codes = mutableSetOf<Int>()
        codes.addAll(WorshipReminderStateStore.activeRequestCodes(context))
        for (i in 0..2) {
            codes.add(REQUEST_BASE_ADHKAR_MORNING + i)
            codes.add(REQUEST_BASE_ADHKAR_EVENING + i)
            codes.add(REQUEST_BASE_RAMADAN_SUHOOR + i)
            codes.add(REQUEST_BASE_RAMADAN_IFTAR + i)
            codes.add(REQUEST_BASE_RAMADAN_QADR + i)
        }
        codes.forEach { code ->
            val pi = PendingIntent.getBroadcast(
                context,
                code,
                Intent(context, WorshipReminderReceiver::class.java).apply {
                    action = WorshipReminderReceiver.ACTION_WORSHIP_REMINDER
                },
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                alarmManager.cancel(pi)
                pi.cancel()
            }
        }
    }

    private fun computeFingerprint(prefs: UserPreferences, zoneId: String, localDate: LocalDate): String {
        val loc = prefs.location
        return listOf(
            loc?.city ?: "none",
            loc?.latitude?.toString() ?: "0",
            loc?.longitude?.toString() ?: "0",
            zoneId,
            prefs.calculationMethod.name,
            prefs.asrSchool.name,
            prefs.use24HourFormat.toString(),
            prefs.hijriOffsetDays.toString(),
            prefs.manualMinuteOffsets.entries.sortedBy { it.key.ordinal }.joinToString(",") { "${it.key.name}:${it.value}" },
            prefs.adhkarReminder.toString(),
            prefs.ramadanReminder.toString(),
            canScheduleExactAlarms().toString(),
            localDate.toString()
        ).joinToString("|")
    }

    companion object {
        private const val REQUEST_BASE_ADHKAR_MORNING = 4100
        private const val REQUEST_BASE_ADHKAR_EVENING = 4200
        private const val REQUEST_BASE_RAMADAN_SUHOOR = 4300
        private const val REQUEST_BASE_RAMADAN_IFTAR = 4400
        private const val REQUEST_BASE_RAMADAN_QADR = 4500
    }
}

class WorshipReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_WORSHIP_REMINDER) return
        val kindName = intent.getStringExtra(EXTRA_KIND) ?: return
        val kind = runCatching { WorshipAlertKind.valueOf(kindName) }.getOrNull() ?: return
        val title = intent.getStringExtra(EXTRA_TITLE) ?: kind.titlePrefix
        val body = intent.getStringExtra(EXTRA_BODY).orEmpty()
        val eventKey = intent.getStringExtra(EXTRA_EVENT_KEY).orEmpty()
        val version = intent.getLongExtra(EXTRA_SCHEDULE_VERSION, -1L)
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 4101)
        val isTest = intent.getBooleanExtra(EXTRA_IS_TEST, false)

        if (!isTest) {
            val activeVersion = WorshipReminderStateStore.currentVersion(context)
            if (version <= 0L || version != activeVersion) return
            if (eventKey.isNotBlank() &&
                !WorshipReminderStateStore.markDeliveredIfNew(context, eventKey, System.currentTimeMillis())
            ) {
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

        AdhanSoundHelper.ensureAllChannels(context)
        val channelId = when (kind) {
            WorshipAlertKind.MORNING_ADHKAR,
            WorshipAlertKind.EVENING_ADHKAR -> AdhanSoundHelper.CHANNEL_ADHKAR_REMINDER
            WorshipAlertKind.RAMADAN_SUHOOR,
            WorshipAlertKind.RAMADAN_IFTAR,
            WorshipAlertKind.RAMADAN_LAYLAT_QADR -> AdhanSoundHelper.CHANNEL_RAMADAN_REMINDER
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(DailyReminderReceiver.EXTRA_NAVIGATE_ROUTE, kind.targetRoute)
        }
        val pi = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(PrayerNotificationVisuals.SMALL_ICON_RES_ID)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    companion object {
        const val ACTION_WORSHIP_REMINDER = "com.example.velicham.ACTION_WORSHIP_REMINDER"
        const val EXTRA_KIND = "extra_worship_kind"
        const val EXTRA_TITLE = "extra_worship_title"
        const val EXTRA_BODY = "extra_worship_body"
        const val EXTRA_EVENT_KEY = "extra_worship_event_key"
        const val EXTRA_SCHEDULE_VERSION = "extra_worship_schedule_version"
        const val EXTRA_NOTIFICATION_ID = "extra_worship_notification_id"
        const val EXTRA_IS_TEST = "extra_worship_is_test"
    }
}
