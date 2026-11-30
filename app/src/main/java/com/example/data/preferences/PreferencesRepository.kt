package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AdhanSound
import com.example.domain.model.AsrSchool
import com.example.domain.model.CalculationMethod
import com.example.domain.model.LocationSource
import com.example.domain.model.PrayerAlertMode
import com.example.domain.model.DailyReminderPreferences
import com.example.domain.model.PrayerName
import com.example.domain.model.UserLocation
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CountryMethodMapper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.velichamDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "velicham_preferences"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val HAS_LOCATION = booleanPreferencesKey("has_location")
        val CITY = stringPreferencesKey("loc_city")
        val COUNTRY = stringPreferencesKey("loc_country")
        val COUNTRY_CODE = stringPreferencesKey("loc_country_code")
        val LATITUDE = doublePreferencesKey("loc_latitude")
        val LONGITUDE = doublePreferencesKey("loc_longitude")
        val TIMEZONE_ID = stringPreferencesKey("loc_timezone_id")
        val LOCATION_SOURCE = stringPreferencesKey("loc_source")

        val CALC_METHOD = stringPreferencesKey("calc_method")
        val AUTO_METHOD = booleanPreferencesKey("auto_method")
        val ASR_SCHOOL = stringPreferencesKey("asr_school")
        val USE_24_HOUR = booleanPreferencesKey("use_24_hour")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val NOTIF_MINUTES_BEFORE = intPreferencesKey("notif_minutes_before")
        val ENABLED_PRAYERS = stringSetPreferencesKey("enabled_prayers")
        val ADHAN_SOUND_ID = stringPreferencesKey("adhan_sound_id")
        val RESPECT_DND_SILENT = booleanPreferencesKey("respect_dnd_silent")

        val DAILY_REMINDER_ENABLED = booleanPreferencesKey("daily_reminder_enabled")
        val DAILY_REMINDER_HOUR = intPreferencesKey("daily_reminder_hour")
        val DAILY_REMINDER_MINUTE = intPreferencesKey("daily_reminder_minute")
        val DAILY_REMINDER_SHOW_ENGLISH = booleanPreferencesKey("daily_reminder_show_english")
        val DAILY_REMINDER_SHOW_MALAYALAM = booleanPreferencesKey("daily_reminder_show_malayalam")
        val HIJRI_OFFSET_DAYS = intPreferencesKey("hijri_offset_days")

        val PREP_REMINDER_ENABLED = booleanPreferencesKey("prep_reminder_enabled")
        val PREP_ENABLED_PRAYERS = stringSetPreferencesKey("prep_enabled_prayers")
        val QAZA_BACKUP_ENABLED = booleanPreferencesKey("qaza_backup_enabled")

        fun prepMinutesKey(prayer: PrayerName) =
            intPreferencesKey("prep_minutes_${prayer.name.lowercase()}")

        fun prayerModeKey(prayer: PrayerName) =
            stringPreferencesKey("prayer_alert_mode_${prayer.name.lowercase()}")

        fun lastActiveModeKey(prayer: PrayerName) =
            stringPreferencesKey("prayer_last_active_mode_${prayer.name.lowercase()}")
    }

    val preferencesFlow: Flow<UserPreferences> = context.velichamDataStore.data.map { prefs ->
        val hasLocation = prefs[Keys.HAS_LOCATION] ?: false
        val location = if (hasLocation) {
            val city = prefs[Keys.CITY].orEmpty()
            val country = prefs[Keys.COUNTRY].orEmpty()
            val countryCode = prefs[Keys.COUNTRY_CODE].orEmpty()
            val lat = prefs[Keys.LATITUDE]
            val lon = prefs[Keys.LONGITUDE]
            val tz = prefs[Keys.TIMEZONE_ID].orEmpty()
            val source = runCatching {
                LocationSource.valueOf(prefs[Keys.LOCATION_SOURCE] ?: LocationSource.MANUAL.name)
            }.getOrDefault(LocationSource.MANUAL)

            if (city.isNotBlank() && lat != null && lon != null && tz.isNotBlank()) {
                UserLocation(
                    city = city,
                    country = country,
                    countryCode = countryCode,
                    latitude = lat,
                    longitude = lon,
                    timeZoneId = tz,
                    source = source
                )
            } else {
                null
            }
        } else {
            null
        }

        val method = runCatching {
            CalculationMethod.valueOf(
                prefs[Keys.CALC_METHOD] ?: CalculationMethod.MUSLIM_WORLD_LEAGUE.name
            )
        }.getOrDefault(CalculationMethod.MUSLIM_WORLD_LEAGUE)

        val asrSchool = runCatching {
            AsrSchool.valueOf(prefs[Keys.ASR_SCHOOL] ?: AsrSchool.SHAFI.name)
        }.getOrDefault(AsrSchool.SHAFI)

        val legacyEnabledSet = prefs[Keys.ENABLED_PRAYERS]?.mapNotNull { name ->
            runCatching { PrayerName.valueOf(name) }.getOrNull()
        }?.toSet()

        val alertModes = PrayerName.entries.associateWith { prayer ->
            val explicit = prefs[Keys.prayerModeKey(prayer)]?.let { raw ->
                runCatching { PrayerAlertMode.valueOf(raw) }.getOrNull()
            }
            when {
                explicit != null -> explicit
                legacyEnabledSet != null && !legacyEnabledSet.contains(prayer) -> PrayerAlertMode.OFF
                else -> PrayerAlertMode.SHORT_ADHAN
            }
        }

        val prepEnabledSet = prefs[Keys.PREP_ENABLED_PRAYERS]?.mapNotNull { name ->
            runCatching { PrayerName.valueOf(name) }.getOrNull()
        }?.toSet() ?: PrayerName.entries.toSet()

        val prepMinutesMap = PrayerName.entries.associateWith { prayer ->
            (prefs[Keys.prepMinutesKey(prayer)] ?: 15).coerceIn(1, 90)
        }

        UserPreferences(
            location = location,
            calculationMethod = method,
            autoSelectMethodByCountry = prefs[Keys.AUTO_METHOD] ?: true,
            asrSchool = asrSchool,
            use24HourFormat = prefs[Keys.USE_24_HOUR] ?: false,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: false,
            notificationMinutesBefore = prefs[Keys.NOTIF_MINUTES_BEFORE] ?: 0,
            prayerAlertModes = alertModes,
            selectedAdhanSound = AdhanSound.fromId(prefs[Keys.ADHAN_SOUND_ID]),
            respectDndAndSilentMode = prefs[Keys.RESPECT_DND_SILENT] ?: true,
            prepReminderEnabled = prefs[Keys.PREP_REMINDER_ENABLED] ?: false,
            prepEnabledPrayers = prepEnabledSet,
            prepMinutesPerPrayer = prepMinutesMap,
            dailyReminder = DailyReminderPreferences(
                enabled = prefs[Keys.DAILY_REMINDER_ENABLED] ?: false,
                hour = (prefs[Keys.DAILY_REMINDER_HOUR] ?: 7).coerceIn(0, 23),
                minute = (prefs[Keys.DAILY_REMINDER_MINUTE] ?: 30).coerceIn(0, 59),
                showEnglishMeaning = prefs[Keys.DAILY_REMINDER_SHOW_ENGLISH] ?: true,
                showMalayalamMeaning = prefs[Keys.DAILY_REMINDER_SHOW_MALAYALAM] ?: true
            ),
            hijriOffsetDays = (prefs[Keys.HIJRI_OFFSET_DAYS] ?: 0).coerceIn(-2, 2),
            qazaBackupEnabled = prefs[Keys.QAZA_BACKUP_ENABLED] ?: false
        )
    }

    suspend fun saveLocation(location: UserLocation) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.HAS_LOCATION] = true
            prefs[Keys.CITY] = location.city
            prefs[Keys.COUNTRY] = location.country
            prefs[Keys.COUNTRY_CODE] = location.countryCode
            prefs[Keys.LATITUDE] = location.latitude
            prefs[Keys.LONGITUDE] = location.longitude
            prefs[Keys.TIMEZONE_ID] = location.timeZoneId
            prefs[Keys.LOCATION_SOURCE] = location.source.name

            val autoMethod = prefs[Keys.AUTO_METHOD] ?: true
            if (autoMethod) {
                val recommended = CountryMethodMapper.methodForCountry(
                    countryCode = location.countryCode,
                    countryName = location.country
                )
                prefs[Keys.CALC_METHOD] = recommended.name
            }
        }
    }

    suspend fun setCalculationMethod(method: CalculationMethod, autoSelect: Boolean) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.CALC_METHOD] = method.name
            prefs[Keys.AUTO_METHOD] = autoSelect
        }
    }

    suspend fun setAutoSelectMethodByCountry(enabled: Boolean, currentLocation: UserLocation?) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.AUTO_METHOD] = enabled
            if (enabled && currentLocation != null) {
                val recommended = CountryMethodMapper.methodForCountry(
                    countryCode = currentLocation.countryCode,
                    countryName = currentLocation.country
                )
                prefs[Keys.CALC_METHOD] = recommended.name
            }
        }
    }

    suspend fun setAsrSchool(school: AsrSchool) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.ASR_SCHOOL] = school.name
        }
    }

    suspend fun setUse24HourFormat(use24Hour: Boolean) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.USE_24_HOUR] = use24Hour
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun setNotificationMinutesBefore(minutes: Int) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.NOTIF_MINUTES_BEFORE] = minutes
        }
    }

    suspend fun setPrayerAlertMode(prayer: PrayerName, mode: PrayerAlertMode) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.prayerModeKey(prayer)] = mode.name
            if (mode != PrayerAlertMode.OFF) {
                prefs[Keys.lastActiveModeKey(prayer)] = mode.name
            }
            val currentEnabled = prefs[Keys.ENABLED_PRAYERS]?.toMutableSet()
                ?: PrayerName.entries.map { it.name }.toMutableSet()
            if (mode != PrayerAlertMode.OFF) {
                currentEnabled.add(prayer.name)
            } else {
                currentEnabled.remove(prayer.name)
            }
            prefs[Keys.ENABLED_PRAYERS] = currentEnabled
        }
    }

    suspend fun setAllActivePrayersAlertMode(mode: PrayerAlertMode) {
        context.velichamDataStore.edit { prefs ->
            PrayerName.entries.forEach { prayer ->
                val currentMode = prefs[Keys.prayerModeKey(prayer)]?.let { raw ->
                    runCatching { PrayerAlertMode.valueOf(raw) }.getOrNull()
                } ?: PrayerAlertMode.SHORT_ADHAN
                if (mode == PrayerAlertMode.OFF || currentMode != PrayerAlertMode.OFF) {
                    prefs[Keys.prayerModeKey(prayer)] = mode.name
                    if (mode != PrayerAlertMode.OFF) {
                        prefs[Keys.lastActiveModeKey(prayer)] = mode.name
                    }
                }
            }
            if (mode == PrayerAlertMode.OFF) {
                prefs[Keys.ENABLED_PRAYERS] = emptySet()
            }
        }
    }

    suspend fun togglePrayerNotification(prayer: PrayerName, enabled: Boolean) {
        context.velichamDataStore.edit { prefs ->
            if (enabled) {
                val restored = prefs[Keys.lastActiveModeKey(prayer)]?.let { raw ->
                    runCatching { PrayerAlertMode.valueOf(raw) }.getOrNull()
                }?.takeIf { it != PrayerAlertMode.OFF } ?: PrayerAlertMode.SHORT_ADHAN
                prefs[Keys.prayerModeKey(prayer)] = restored.name
            } else {
                val current = prefs[Keys.prayerModeKey(prayer)]?.let { raw ->
                    runCatching { PrayerAlertMode.valueOf(raw) }.getOrNull()
                }
                if (current != null && current != PrayerAlertMode.OFF) {
                    prefs[Keys.lastActiveModeKey(prayer)] = current.name
                }
                prefs[Keys.prayerModeKey(prayer)] = PrayerAlertMode.OFF.name
            }

            val currentSet = prefs[Keys.ENABLED_PRAYERS]?.toMutableSet()
                ?: PrayerName.entries.map { it.name }.toMutableSet()
            if (enabled) currentSet.add(prayer.name) else currentSet.remove(prayer.name)
            prefs[Keys.ENABLED_PRAYERS] = currentSet
        }
    }

    suspend fun setSelectedAdhanSound(sound: AdhanSound) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.ADHAN_SOUND_ID] = sound.id
        }
    }

    suspend fun setRespectDndAndSilentMode(respect: Boolean) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.RESPECT_DND_SILENT] = respect
        }
    }

    suspend fun setDailyReminderEnabled(enabled: Boolean) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.DAILY_REMINDER_ENABLED] = enabled
        }
    }

    suspend fun setDailyReminderTime(hour: Int, minute: Int) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.DAILY_REMINDER_HOUR] = hour.coerceIn(0, 23)
            prefs[Keys.DAILY_REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setDailyReminderShowEnglish(show: Boolean) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.DAILY_REMINDER_SHOW_ENGLISH] = show
        }
    }

    suspend fun setDailyReminderShowMalayalam(show: Boolean) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.DAILY_REMINDER_SHOW_MALAYALAM] = show
        }
    }

    suspend fun setHijriOffsetDays(offset: Int) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.HIJRI_OFFSET_DAYS] = offset.coerceIn(-2, 2)
        }
    }

    suspend fun setPrepReminderEnabled(enabled: Boolean) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.PREP_REMINDER_ENABLED] = enabled
        }
    }

    suspend fun setPrepPrayerEnabled(prayer: PrayerName, enabled: Boolean) {
        context.velichamDataStore.edit { prefs ->
            val currentSet = prefs[Keys.PREP_ENABLED_PRAYERS]?.toMutableSet()
                ?: PrayerName.entries.map { it.name }.toMutableSet()
            if (enabled) currentSet.add(prayer.name) else currentSet.remove(prayer.name)
            prefs[Keys.PREP_ENABLED_PRAYERS] = currentSet
        }
    }

    suspend fun setPrepPrayerMinutes(prayer: PrayerName, minutes: Int) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.prepMinutesKey(prayer)] = minutes.coerceIn(1, 90)
        }
    }

    suspend fun setAllPrepMinutes(minutes: Int) {
        val safe = minutes.coerceIn(1, 90)
        context.velichamDataStore.edit { prefs ->
            PrayerName.entries.forEach { prayer ->
                prefs[Keys.prepMinutesKey(prayer)] = safe
            }
        }
    }

    suspend fun setQazaBackupEnabled(enabled: Boolean) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.QAZA_BACKUP_ENABLED] = enabled
        }
    }
}
