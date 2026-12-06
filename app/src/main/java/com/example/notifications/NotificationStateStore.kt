package com.example.notifications

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.UserManager
import com.example.domain.model.AdhanSound
import com.example.domain.model.AdhkarReminderPreferences
import com.example.domain.model.AsrSchool
import com.example.domain.model.CalculationMethod
import com.example.domain.model.JumuahReminderPreferences
import com.example.domain.model.LocationSource
import com.example.domain.model.PrayerAlertMode
import com.example.domain.model.PrayerName
import com.example.domain.model.PrayerTimeTarget
import com.example.domain.model.PrepReminderStyle
import com.example.domain.model.RamadanReminderPreferences
import com.example.domain.model.UserLocation
import com.example.domain.model.UserPreferences
import org.json.JSONArray
import org.json.JSONObject

data class ScheduledAlertSummary(
    val eventKey: String,
    val prayer: PrayerName,
    val prayerEpochMs: Long,
    val triggerEpochMs: Long,
    val isPrePrayer: Boolean,
    val leadMinutes: Int,
    val alertMode: PrayerAlertMode,
    val formattedPrayerTime: String,
    val isWuduPrep: Boolean = false,
    val isPrepConflictAdjusted: Boolean = false,
    val isJumuahReminder: Boolean = false,
    val customTitle: String = ""
)

data class OfflineScheduleSnapshot(
    val scheduleVersion: Long = 0L,
    val lastSyncedEpochMs: Long = 0L,
    val lastSyncReason: String = "",
    val usedExactAlarms: Boolean = false,
    val scheduledAlerts: List<ScheduledAlertSummary> = emptyList()
)

object NotificationStateStore {

    private const val PREFS_NAME = "velicham_notification_state"
    private const val KEY_PREFS_JSON = "prefs_json"
    private const val KEY_SCHEDULE_VERSION = "schedule_version"
    private const val KEY_FINGERPRINT = "schedule_fingerprint"
    private const val KEY_REQUEST_CODES = "active_request_codes"
    private const val KEY_DELIVERED_JSON = "delivered_events_json"
    private const val KEY_ALERTS_JSON = "scheduled_alerts_json"
    private const val KEY_LAST_SYNCED_MS = "last_synced_ms"
    private const val KEY_LAST_SYNC_REASON = "last_sync_reason"
    private const val KEY_USED_EXACT_ALARMS = "used_exact_alarms"
    private const val KEY_LAST_TIMEZONE_ID = "last_timezone_id"
    private const val RETENTION_MS = 7L * 24L * 60L * 60L * 1000L

    private fun storageContext(context: Context): Context {
        val appContext = context.applicationContext ?: context
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            appContext.createDeviceProtectedStorageContext()
        } else {
            appContext
        }
    }

    private fun prefs(context: Context): SharedPreferences {
        val sc = storageContext(context)
        return sc.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun isUserUnlocked(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return true
        val um = context.getSystemService(Context.USER_SERVICE) as? UserManager
        return um?.isUserUnlocked ?: true
    }

    @Synchronized
    fun savePreferencesSnapshot(context: Context, preferences: UserPreferences) {
        val json = serializePreferences(preferences)
        prefs(context).edit().putString(KEY_PREFS_JSON, json.toString()).apply()
    }

    @Synchronized
    fun loadPreferencesSnapshot(context: Context): UserPreferences? {
        val raw = prefs(context).getString(KEY_PREFS_JSON, null) ?: return null
        return runCatching { deserializePreferences(JSONObject(raw)) }.getOrNull()
    }

    @Synchronized
    fun currentScheduleVersion(context: Context): Long {
        return prefs(context).getLong(KEY_SCHEDULE_VERSION, 0L)
    }

    @Synchronized
    fun currentFingerprint(context: Context): String {
        return prefs(context).getString(KEY_FINGERPRINT, "").orEmpty()
    }

    @Synchronized
    fun lastSystemTimezoneId(context: Context): String {
        return prefs(context).getString(KEY_LAST_TIMEZONE_ID, "").orEmpty()
    }

    @Synchronized
    fun beginNewScheduleCycle(
        context: Context,
        fingerprint: String,
        systemTimeZoneId: String
    ): Long {
        val sp = prefs(context)
        val nextVersion = sp.getLong(KEY_SCHEDULE_VERSION, 0L) + 1L
        sp.edit()
            .putLong(KEY_SCHEDULE_VERSION, nextVersion)
            .putString(KEY_FINGERPRINT, fingerprint)
            .putString(KEY_LAST_TIMEZONE_ID, systemTimeZoneId)
            .apply()
        return nextVersion
    }

    @Synchronized
    fun getActiveRequestCodes(context: Context): Set<Int> {
        val stored = prefs(context).getStringSet(KEY_REQUEST_CODES, emptySet()).orEmpty()
        return stored.mapNotNull { it.toIntOrNull() }.toSet()
    }

    @Synchronized
    fun saveScheduledMetadata(
        context: Context,
        requestCodes: Set<Int>,
        alerts: List<ScheduledAlertSummary>,
        syncedAtEpochMs: Long,
        reason: String,
        usedExactAlarms: Boolean
    ) {
        val alertsArray = JSONArray()
        alerts.forEach { alert ->
            alertsArray.put(
                JSONObject().apply {
                    put("eventKey", alert.eventKey)
                    put("prayer", alert.prayer.name)
                    put("prayerEpochMs", alert.prayerEpochMs)
                    put("triggerEpochMs", alert.triggerEpochMs)
                    put("isPrePrayer", alert.isPrePrayer)
                    put("leadMinutes", alert.leadMinutes)
                    put("alertMode", alert.alertMode.name)
                    put("formattedPrayerTime", alert.formattedPrayerTime)
                    put("isWuduPrep", alert.isWuduPrep)
                    put("isPrepConflictAdjusted", alert.isPrepConflictAdjusted)
                    put("isJumuahReminder", alert.isJumuahReminder)
                    put("customTitle", alert.customTitle)
                }
            )
        }
        prefs(context).edit()
            .putStringSet(KEY_REQUEST_CODES, requestCodes.map { it.toString() }.toSet())
            .putString(KEY_ALERTS_JSON, alertsArray.toString())
            .putLong(KEY_LAST_SYNCED_MS, syncedAtEpochMs)
            .putString(KEY_LAST_SYNC_REASON, reason)
            .putBoolean(KEY_USED_EXACT_ALARMS, usedExactAlarms)
            .apply()
    }

    @Synchronized
    fun loadSnapshot(context: Context): OfflineScheduleSnapshot {
        val sp = prefs(context)
        val version = sp.getLong(KEY_SCHEDULE_VERSION, 0L)
        val lastSynced = sp.getLong(KEY_LAST_SYNCED_MS, 0L)
        val reason = sp.getString(KEY_LAST_SYNC_REASON, "").orEmpty()
        val usedExact = sp.getBoolean(KEY_USED_EXACT_ALARMS, false)
        val rawAlerts = sp.getString(KEY_ALERTS_JSON, null)
        val list = if (rawAlerts.isNullOrBlank()) {
            emptyList()
        } else {
            runCatching {
                val arr = JSONArray(rawAlerts)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val prayer = PrayerName.valueOf(obj.getString("prayer"))
                        val mode = PrayerAlertMode.valueOf(obj.getString("alertMode"))
                        add(
                            ScheduledAlertSummary(
                                eventKey = obj.getString("eventKey"),
                                prayer = prayer,
                                prayerEpochMs = obj.getLong("prayerEpochMs"),
                                triggerEpochMs = obj.getLong("triggerEpochMs"),
                                isPrePrayer = obj.getBoolean("isPrePrayer"),
                                leadMinutes = obj.getInt("leadMinutes"),
                                alertMode = mode,
                                formattedPrayerTime = obj.getString("formattedPrayerTime"),
                                isWuduPrep = obj.optBoolean("isWuduPrep", false),
                                isPrepConflictAdjusted = obj.optBoolean("isPrepConflictAdjusted", false),
                                isJumuahReminder = obj.optBoolean("isJumuahReminder", false),
                                customTitle = obj.optString("customTitle", "")
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
        return OfflineScheduleSnapshot(
            scheduleVersion = version,
            lastSyncedEpochMs = lastSynced,
            lastSyncReason = reason,
            usedExactAlarms = usedExact,
            scheduledAlerts = list
        )
    }

    /**
     * Atomically checks whether [eventKey] has already been delivered; if not, records it
     * and returns true. Prevents duplicate notifications for the same prayer occurrence.
     */
    @Synchronized
    fun markEventDeliveredIfNew(
        context: Context,
        eventKey: String,
        nowEpochMs: Long
    ): Boolean {
        val sp = prefs(context)
        val raw = sp.getString(KEY_DELIVERED_JSON, null)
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

        if (map.containsKey(eventKey)) {
            return false
        }

        map[eventKey] = nowEpochMs
        val out = JSONObject()
        map.forEach { (k, v) -> out.put(k, v) }
        sp.edit().putString(KEY_DELIVERED_JSON, out.toString()).apply()
        return true
    }

    @Synchronized
    fun getDeliveredEventKeys(context: Context): Set<String> {
        val raw = prefs(context).getString(KEY_DELIVERED_JSON, null) ?: return emptySet()
        return runCatching {
            val obj = JSONObject(raw)
            buildSet {
                val keys = obj.keys()
                while (keys.hasNext()) add(keys.next())
            }
        }.getOrDefault(emptySet())
    }

    @Synchronized
    fun wasEventDelivered(context: Context, eventKey: String): Boolean {
        val raw = prefs(context).getString(KEY_DELIVERED_JSON, null) ?: return false
        return runCatching { JSONObject(raw).has(eventKey) }.getOrDefault(false)
    }

    @Synchronized
    fun clearAllForTesting(context: Context) {
        prefs(context).edit().clear().commit()
    }

    private fun serializePreferences(p: UserPreferences): JSONObject {
        val root = JSONObject()
        p.location?.let { loc ->
            root.put(
                "location",
                JSONObject().apply {
                    put("city", loc.city)
                    put("country", loc.country)
                    put("countryCode", loc.countryCode)
                    put("latitude", loc.latitude)
                    put("longitude", loc.longitude)
                    put("timeZoneId", loc.timeZoneId)
                    put("source", loc.source.name)
                }
            )
        }
        root.put("calculationMethod", p.calculationMethod.name)
        root.put("autoSelectMethodByCountry", p.autoSelectMethodByCountry)
        root.put("asrSchool", p.asrSchool.name)
        root.put("use24HourFormat", p.use24HourFormat)
        root.put("notificationsEnabled", p.notificationsEnabled)
        root.put("notificationMinutesBefore", p.notificationMinutesBefore)
        root.put("selectedAdhanSound", p.selectedAdhanSound.id)
        val perPrayerSoundsObj = JSONObject()
        PrayerName.entries.forEach { prayer ->
            p.prayerAdhanSounds[prayer]?.let { sound ->
                perPrayerSoundsObj.put(prayer.name, sound.id)
            }
        }
        root.put("prayerAdhanSounds", perPrayerSoundsObj)
        root.put("respectDndAndSilentMode", p.respectDndAndSilentMode)
        val modes = JSONObject()
        PrayerName.entries.forEach { prayer ->
            modes.put(prayer.name, (p.prayerAlertModes[prayer] ?: PrayerAlertMode.SHORT_ADHAN).name)
        }
        root.put("prayerAlertModes", modes)
        root.put("prepReminderEnabled", p.prepReminderEnabled)
        root.put("prepReminderStyle", p.prepReminderStyle.name)
        val prepPrayers = JSONArray()
        p.prepEnabledPrayers.forEach { prepPrayers.put(it.name) }
        root.put("prepEnabledPrayers", prepPrayers)
        val prepMins = JSONObject()
        PrayerName.entries.forEach { prayer ->
            prepMins.put(prayer.name, p.prepMinutesFor(prayer))
        }
        root.put("prepMinutesPerPrayer", prepMins)
        val offsetsObj = JSONObject()
        PrayerTimeTarget.entries.forEach { target ->
            offsetsObj.put(target.name, p.offsetMinutesFor(target))
        }
        root.put("manualMinuteOffsets", offsetsObj)
        root.put("hijriOffsetDays", p.hijriOffsetDays)
        root.put(
            "adhkarReminder",
            JSONObject().apply {
                put("morningEnabled", p.adhkarReminder.morningEnabled)
                put("morningHour", p.adhkarReminder.morningHour)
                put("morningMinute", p.adhkarReminder.morningMinute)
                put("eveningEnabled", p.adhkarReminder.eveningEnabled)
                put("eveningHour", p.adhkarReminder.eveningHour)
                put("eveningMinute", p.adhkarReminder.eveningMinute)
            }
        )
        root.put(
            "ramadanReminder",
            JSONObject().apply {
                put("suhoorEnabled", p.ramadanReminder.suhoorEnabled)
                put("suhoorMinutesBefore", p.ramadanReminder.suhoorMinutesBefore)
                put("iftarEnabled", p.ramadanReminder.iftarEnabled)
                put("laylatAlQadrEnabled", p.ramadanReminder.laylatAlQadrEnabled)
            }
        )
        root.put(
            "jumuahReminder",
            JSONObject().apply {
                put("enabled", p.jumuahReminder.enabled)
                put("khutbahHour", p.jumuahReminder.khutbahHour)
                put("khutbahMinute", p.jumuahReminder.khutbahMinute)
                put("minutesBefore", p.jumuahReminder.minutesBefore)
            }
        )
        return root
    }

    private fun deserializePreferences(root: JSONObject): UserPreferences {
        val locObj = root.optJSONObject("location")
        val location = locObj?.let {
            UserLocation(
                city = it.getString("city"),
                country = it.optString("country", ""),
                countryCode = it.optString("countryCode", ""),
                latitude = it.getDouble("latitude"),
                longitude = it.getDouble("longitude"),
                timeZoneId = it.getString("timeZoneId"),
                source = runCatching {
                    LocationSource.valueOf(it.optString("source", LocationSource.MANUAL.name))
                }.getOrDefault(LocationSource.MANUAL)
            )
        }
        val method = runCatching {
            CalculationMethod.valueOf(root.optString("calculationMethod"))
        }.getOrDefault(CalculationMethod.MUSLIM_WORLD_LEAGUE)
        val asrSchool = runCatching {
            AsrSchool.valueOf(root.optString("asrSchool"))
        }.getOrDefault(AsrSchool.SHAFI)
        val modesObj = root.optJSONObject("prayerAlertModes")
        val modes = PrayerName.entries.associateWith { prayer ->
            runCatching {
                PrayerAlertMode.valueOf(modesObj?.optString(prayer.name).orEmpty())
            }.getOrDefault(PrayerAlertMode.SHORT_ADHAN)
        }
        val prepPrayersArr = root.optJSONArray("prepEnabledPrayers")
        val prepEnabledPrayers = if (prepPrayersArr != null) {
            buildSet {
                for (i in 0 until prepPrayersArr.length()) {
                    runCatching { PrayerName.valueOf(prepPrayersArr.getString(i)) }.getOrNull()?.let { add(it) }
                }
            }
        } else {
            PrayerName.entries.toSet()
        }
        val prepMinsObj = root.optJSONObject("prepMinutesPerPrayer")
        val prepMinutesMap = PrayerName.entries.associateWith { prayer ->
            (prepMinsObj?.optInt(prayer.name, 15) ?: 15).coerceIn(1, 90)
        }
        val offsetsObj = root.optJSONObject("manualMinuteOffsets")
        val manualOffsets = PrayerTimeTarget.entries.associateWith { target ->
            (offsetsObj?.optInt(target.name, 0) ?: 0).coerceIn(-30, 30)
        }
        val prepStyle = runCatching {
            PrepReminderStyle.valueOf(root.optString("prepReminderStyle", PrepReminderStyle.WUDU.name))
        }.getOrDefault(PrepReminderStyle.WUDU)
        val adhkarObj = root.optJSONObject("adhkarReminder")
        val adhkar = if (adhkarObj != null) {
            AdhkarReminderPreferences(
                morningEnabled = adhkarObj.optBoolean("morningEnabled", false),
                morningHour = adhkarObj.optInt("morningHour", 6).coerceIn(0, 23),
                morningMinute = adhkarObj.optInt("morningMinute", 0).coerceIn(0, 59),
                eveningEnabled = adhkarObj.optBoolean("eveningEnabled", false),
                eveningHour = adhkarObj.optInt("eveningHour", 17).coerceIn(0, 23),
                eveningMinute = adhkarObj.optInt("eveningMinute", 30).coerceIn(0, 59)
            )
        } else {
            AdhkarReminderPreferences()
        }
        val ramadanObj = root.optJSONObject("ramadanReminder")
        val ramadan = if (ramadanObj != null) {
            RamadanReminderPreferences(
                suhoorEnabled = ramadanObj.optBoolean("suhoorEnabled", false),
                suhoorMinutesBefore = ramadanObj.optInt("suhoorMinutesBefore", 30).coerceIn(5, 90),
                iftarEnabled = ramadanObj.optBoolean("iftarEnabled", false),
                laylatAlQadrEnabled = ramadanObj.optBoolean("laylatAlQadrEnabled", false)
            )
        } else {
            RamadanReminderPreferences()
        }
        val jumuahObj = root.optJSONObject("jumuahReminder")
        val jumuah = if (jumuahObj != null) {
            JumuahReminderPreferences(
                enabled = jumuahObj.optBoolean("enabled", false),
                khutbahHour = jumuahObj.optInt("khutbahHour", 12).coerceIn(0, 23),
                khutbahMinute = jumuahObj.optInt("khutbahMinute", 30).coerceIn(0, 59),
                minutesBefore = jumuahObj.optInt("minutesBefore", 30).coerceIn(5, 180)
            )
        } else {
            JumuahReminderPreferences()
        }
        val perPrayerSoundsObj = root.optJSONObject("prayerAdhanSounds")
        val perPrayerSounds = buildMap {
            if (perPrayerSoundsObj != null) {
                PrayerName.entries.forEach { prayer ->
                    if (perPrayerSoundsObj.has(prayer.name)) {
                        val soundId = perPrayerSoundsObj.optString(prayer.name, "")
                        if (soundId.isNotBlank()) {
                            put(prayer, AdhanSound.fromId(soundId))
                        }
                    }
                }
            }
        }
        return UserPreferences(
            location = location,
            calculationMethod = method,
            autoSelectMethodByCountry = root.optBoolean("autoSelectMethodByCountry", true),
            asrSchool = asrSchool,
            use24HourFormat = root.optBoolean("use24HourFormat", false),
            manualMinuteOffsets = manualOffsets,
            notificationsEnabled = root.optBoolean("notificationsEnabled", false),
            notificationMinutesBefore = root.optInt("notificationMinutesBefore", 0),
            prayerAlertModes = modes,
            selectedAdhanSound = AdhanSound.fromId(root.optString("selectedAdhanSound")),
            prayerAdhanSounds = perPrayerSounds,
            respectDndAndSilentMode = root.optBoolean("respectDndAndSilentMode", true),
            prepReminderEnabled = root.optBoolean("prepReminderEnabled", false),
            prepReminderStyle = prepStyle,
            prepEnabledPrayers = prepEnabledPrayers,
            prepMinutesPerPrayer = prepMinutesMap,
            jumuahReminder = jumuah,
            adhkarReminder = adhkar,
            ramadanReminder = ramadan,
            hijriOffsetDays = root.optInt("hijriOffsetDays", 0).coerceIn(-2, 2)
        )
    }
}
