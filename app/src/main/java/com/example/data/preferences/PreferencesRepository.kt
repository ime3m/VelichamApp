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
import com.example.data.quran.LegacyQuranTranslationState
import com.example.data.quran.QuranPreferencesRepository
import com.example.domain.model.AdhanSound
import com.example.domain.model.AdhkarReminderPreferences
import com.example.domain.model.AppLanguage
import com.example.domain.model.AsrSchool
import com.example.domain.model.CalculationMethod
import com.example.domain.model.JumuahReminderPreferences
import com.example.domain.model.LocationSource
import com.example.domain.model.PrayerAlertMode
import com.example.domain.model.DailyReminderPreferences
import com.example.domain.model.PrayerName
import com.example.domain.model.PrayerTimeTarget
import com.example.domain.model.PrepReminderStyle
import com.example.domain.model.QuranCatalog
import com.example.domain.model.QuranDisplayMode
import com.example.domain.model.RamadanReminderPreferences
import com.example.domain.model.TasbihHapticIntensity
import com.example.domain.model.TasbihSoundCue
import com.example.domain.model.TranslationLanguage
import com.example.domain.model.TranslationLanguageCatalog
import com.example.domain.model.UserLocation
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.CountryMethodMapper
import com.example.localization.AppLocaleManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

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
        val DAILY_REMINDER_SHOW_SELECTED_LANG = booleanPreferencesKey("daily_reminder_show_selected_lang")
        val APP_LANGUAGE_CODE = stringPreferencesKey("app_language_code")
        val TRANSLATION_LANGUAGE_CODE = stringPreferencesKey("translation_language_code")
        val TRANSLATION_UPGRADE_CONFIRMED = booleanPreferencesKey("translation_upgrade_confirmed")
        val HAS_COMPLETED_LANGUAGE_PICKER = booleanPreferencesKey("has_completed_language_picker")
        val SHOW_MEANINGS = booleanPreferencesKey("show_meanings")
        val HIJRI_OFFSET_DAYS = intPreferencesKey("hijri_offset_days")

        val PREP_REMINDER_ENABLED = booleanPreferencesKey("prep_reminder_enabled")
        val PREP_REMINDER_STYLE = stringPreferencesKey("prep_reminder_style")
        val PREP_ENABLED_PRAYERS = stringSetPreferencesKey("prep_enabled_prayers")
        val QAZA_BACKUP_ENABLED = booleanPreferencesKey("qaza_backup_enabled")

        val ADHKAR_MORNING_ENABLED = booleanPreferencesKey("adhkar_morning_enabled")
        val ADHKAR_MORNING_HOUR = intPreferencesKey("adhkar_morning_hour")
        val ADHKAR_MORNING_MINUTE = intPreferencesKey("adhkar_morning_minute")
        val ADHKAR_EVENING_ENABLED = booleanPreferencesKey("adhkar_evening_enabled")
        val ADHKAR_EVENING_HOUR = intPreferencesKey("adhkar_evening_hour")
        val ADHKAR_EVENING_MINUTE = intPreferencesKey("adhkar_evening_minute")

        val RAMADAN_SUHOOR_ENABLED = booleanPreferencesKey("ramadan_suhoor_enabled")
        val RAMADAN_SUHOOR_MINUTES = intPreferencesKey("ramadan_suhoor_minutes")
        val RAMADAN_IFTAR_ENABLED = booleanPreferencesKey("ramadan_iftar_enabled")
        val RAMADAN_LAYLAT_QADR_ENABLED = booleanPreferencesKey("ramadan_laylat_qadr_enabled")

        val JUMUAH_REMINDER_ENABLED = booleanPreferencesKey("jumuah_reminder_enabled")
        val JUMUAH_KHUTBAH_HOUR = intPreferencesKey("jumuah_khutbah_hour")
        val JUMUAH_KHUTBAH_MINUTE = intPreferencesKey("jumuah_khutbah_minute")
        val JUMUAH_MINUTES_BEFORE = intPreferencesKey("jumuah_minutes_before")

        val TASBIH_HAPTIC_INTENSITY = stringPreferencesKey("tasbih_haptic_intensity")
        val TASBIH_SOUND_CUE = stringPreferencesKey("tasbih_sound_cue")
        val TASBIH_CYCLE_MILESTONE_ENABLED = booleanPreferencesKey("tasbih_cycle_milestone_enabled")

        fun manualOffsetKey(target: PrayerTimeTarget) =
            intPreferencesKey("manual_offset_${target.name.lowercase()}")

        fun prepMinutesKey(prayer: PrayerName) =
            intPreferencesKey("prep_minutes_${prayer.name.lowercase()}")

        fun prayerModeKey(prayer: PrayerName) =
            stringPreferencesKey("prayer_alert_mode_${prayer.name.lowercase()}")

        fun lastActiveModeKey(prayer: PrayerName) =
            stringPreferencesKey("prayer_last_active_mode_${prayer.name.lowercase()}")

        fun prayerAdhanSoundKey(prayer: PrayerName) =
            stringPreferencesKey("prayer_adhan_sound_${prayer.name.lowercase()}")
    }

    private val quranPrefsRepo = QuranPreferencesRepository(context.applicationContext)

    val preferencesFlow: Flow<UserPreferences> = combine(
        context.velichamDataStore.data,
        quranPrefsRepo.legacyTranslationStateFlow
    ) { prefs, legacyQuran ->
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

        val manualOffsets = PrayerTimeTarget.entries.associateWith { target ->
            (prefs[Keys.manualOffsetKey(target)] ?: 0).coerceIn(-30, 30)
        }

        val prepStyle = runCatching {
            PrepReminderStyle.valueOf(prefs[Keys.PREP_REMINDER_STYLE] ?: PrepReminderStyle.WUDU.name)
        }.getOrDefault(PrepReminderStyle.WUDU)

        val globalAdhanSound = AdhanSound.fromId(prefs[Keys.ADHAN_SOUND_ID])
        val perPrayerSounds = buildMap {
            PrayerName.entries.forEach { prayer ->
                val storedId = prefs[Keys.prayerAdhanSoundKey(prayer)]
                if (storedId != null) {
                    put(prayer, AdhanSound.fromId(storedId))
                }
            }
        }

        val explicitLanguage = AppLanguage.fromCode(prefs[Keys.APP_LANGUAGE_CODE])
        val explicitTranslationLanguage = TranslationLanguageCatalog.fromCode(
            prefs[Keys.TRANSLATION_LANGUAGE_CODE]
        )
        val legacyQuranLanguages = legacyQuran.activeTranslationIds
            .mapNotNull { id ->
                QuranCatalog.catalogItemById(id)?.languageCode?.let { TranslationLanguageCatalog.fromCode(it) }
            }
            .distinctBy { it.code }
        val hasExistingLegacyPrefs = prefs[Keys.HAS_LOCATION] != null ||
            prefs[Keys.CALC_METHOD] != null ||
            prefs[Keys.NOTIFICATIONS_ENABLED] != null ||
            prefs[Keys.DAILY_REMINDER_SHOW_ENGLISH] != null ||
            prefs[Keys.DAILY_REMINDER_SHOW_MALAYALAM] != null ||
            prefs[Keys.USE_24_HOUR] != null ||
            prefs[Keys.ADHAN_SOUND_ID] != null ||
            legacyQuran.explicitDisplayMode != null ||
            legacyQuranLanguages.isNotEmpty()
        val resolvedLanguage = explicitLanguage ?: AppLanguage.ENGLISH
        val hasCompletedPicker = prefs[Keys.HAS_COMPLETED_LANGUAGE_PICKER]
            ?: (explicitLanguage != null || explicitTranslationLanguage != null || hasExistingLegacyPrefs)

        // Preserve any existing Arabic-only preference on upgrade
        val legacyDailyArabicOnly = prefs[Keys.DAILY_REMINDER_SHOW_ENGLISH] == false &&
            prefs[Keys.DAILY_REMINDER_SHOW_MALAYALAM] == false &&
            prefs[Keys.DAILY_REMINDER_SHOW_SELECTED_LANG] != true
        val legacySingleLangArabicOnly = explicitTranslationLanguage == null &&
            explicitLanguage == AppLanguage.ARABIC
        val legacyQuranArabicOnly = explicitTranslationLanguage == null &&
            explicitLanguage == null &&
            prefs[Keys.DAILY_REMINDER_SHOW_ENGLISH] == null &&
            prefs[Keys.DAILY_REMINDER_SHOW_MALAYALAM] == null &&
            legacyQuran.explicitDisplayMode == QuranDisplayMode.ARABIC_ONLY

        val resolvedShowMeanings = prefs[Keys.SHOW_MEANINGS]
            ?: !(legacyDailyArabicOnly || legacySingleLangArabicOnly || legacyQuranArabicOnly)

        val (resolvedTranslationLanguage, needsTranslationConfirm, pendingCandidates) =
            resolveTranslationLanguageMigration(
                prefs = prefs,
                explicitAppLanguage = explicitLanguage,
                explicitTranslationLanguage = explicitTranslationLanguage,
                legacyQuran = legacyQuran,
                legacyQuranLanguages = legacyQuranLanguages,
                resolvedShowMeanings = resolvedShowMeanings
            )

        UserPreferences(
            location = location,
            calculationMethod = method,
            autoSelectMethodByCountry = prefs[Keys.AUTO_METHOD] ?: true,
            asrSchool = asrSchool,
            use24HourFormat = prefs[Keys.USE_24_HOUR] ?: false,
            manualMinuteOffsets = manualOffsets,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: false,
            notificationMinutesBefore = prefs[Keys.NOTIF_MINUTES_BEFORE] ?: 0,
            prayerAlertModes = alertModes,
            selectedAdhanSound = globalAdhanSound,
            prayerAdhanSounds = perPrayerSounds,
            respectDndAndSilentMode = prefs[Keys.RESPECT_DND_SILENT] ?: true,
            prepReminderEnabled = prefs[Keys.PREP_REMINDER_ENABLED] ?: false,
            prepReminderStyle = prepStyle,
            prepEnabledPrayers = prepEnabledSet,
            prepMinutesPerPrayer = prepMinutesMap,
            jumuahReminder = JumuahReminderPreferences(
                enabled = prefs[Keys.JUMUAH_REMINDER_ENABLED] ?: false,
                khutbahHour = (prefs[Keys.JUMUAH_KHUTBAH_HOUR] ?: 12).coerceIn(0, 23),
                khutbahMinute = (prefs[Keys.JUMUAH_KHUTBAH_MINUTE] ?: 30).coerceIn(0, 59),
                minutesBefore = (prefs[Keys.JUMUAH_MINUTES_BEFORE] ?: 30).coerceIn(5, 180)
            ),
            dailyReminder = DailyReminderPreferences(
                enabled = prefs[Keys.DAILY_REMINDER_ENABLED] ?: false,
                hour = (prefs[Keys.DAILY_REMINDER_HOUR] ?: 7).coerceIn(0, 23),
                minute = (prefs[Keys.DAILY_REMINDER_MINUTE] ?: 30).coerceIn(0, 59),
                showEnglishMeaning = prefs[Keys.DAILY_REMINDER_SHOW_ENGLISH] ?: true,
                showMalayalamMeaning = prefs[Keys.DAILY_REMINDER_SHOW_MALAYALAM] ?: true,
                showSelectedLanguageMeaning = prefs[Keys.DAILY_REMINDER_SHOW_SELECTED_LANG] ?: true
            ),
            adhkarReminder = AdhkarReminderPreferences(
                morningEnabled = prefs[Keys.ADHKAR_MORNING_ENABLED] ?: false,
                morningHour = (prefs[Keys.ADHKAR_MORNING_HOUR] ?: 6).coerceIn(0, 23),
                morningMinute = (prefs[Keys.ADHKAR_MORNING_MINUTE] ?: 0).coerceIn(0, 59),
                eveningEnabled = prefs[Keys.ADHKAR_EVENING_ENABLED] ?: false,
                eveningHour = (prefs[Keys.ADHKAR_EVENING_HOUR] ?: 17).coerceIn(0, 23),
                eveningMinute = (prefs[Keys.ADHKAR_EVENING_MINUTE] ?: 30).coerceIn(0, 59)
            ),
            ramadanReminder = RamadanReminderPreferences(
                suhoorEnabled = prefs[Keys.RAMADAN_SUHOOR_ENABLED] ?: false,
                suhoorMinutesBefore = (prefs[Keys.RAMADAN_SUHOOR_MINUTES] ?: 30).coerceIn(5, 90),
                iftarEnabled = prefs[Keys.RAMADAN_IFTAR_ENABLED] ?: false,
                laylatAlQadrEnabled = prefs[Keys.RAMADAN_LAYLAT_QADR_ENABLED] ?: false
            ),
            hijriOffsetDays = (prefs[Keys.HIJRI_OFFSET_DAYS] ?: 0).coerceIn(-2, 2),
            qazaBackupEnabled = prefs[Keys.QAZA_BACKUP_ENABLED] ?: false,
            appLanguage = resolvedLanguage,
            translationLanguage = resolvedTranslationLanguage,
            hasCompletedLanguagePicker = hasCompletedPicker,
            showMeanings = resolvedShowMeanings,
            needsTranslationConfirmation = needsTranslationConfirm,
            pendingTranslationCandidates = pendingCandidates,
            tasbihHapticIntensity = TasbihHapticIntensity.fromStorageKey(
                prefs[Keys.TASBIH_HAPTIC_INTENSITY]
            ),
            tasbihSoundCue = TasbihSoundCue.fromStorageKey(
                prefs[Keys.TASBIH_SOUND_CUE]
            ),
            tasbihCycleMilestoneEnabled = prefs[Keys.TASBIH_CYCLE_MILESTONE_ENABLED] ?: true
        )
    }

    private fun resolveTranslationLanguageMigration(
        prefs: Preferences,
        explicitAppLanguage: AppLanguage?,
        explicitTranslationLanguage: TranslationLanguage?,
        legacyQuran: LegacyQuranTranslationState,
        legacyQuranLanguages: List<TranslationLanguage>,
        resolvedShowMeanings: Boolean
    ): Triple<TranslationLanguage, Boolean, List<TranslationLanguage>> {
        if (explicitTranslationLanguage != null) {
            return Triple(explicitTranslationLanguage, false, emptyList())
        }

        val candidates = LinkedHashMap<String, TranslationLanguage>()

        // 1. Legacy Daily Reflections per-language toggles (only when explicitly stored)
        val showEnKey = prefs[Keys.DAILY_REMINDER_SHOW_ENGLISH]
        val showMlKey = prefs[Keys.DAILY_REMINDER_SHOW_MALAYALAM]
        if (showEnKey != null || showMlKey != null) {
            val enEnabled = showEnKey ?: true
            val mlEnabled = showMlKey ?: true
            if (mlEnabled) candidates[TranslationLanguageCatalog.MALAYALAM.code] = TranslationLanguageCatalog.MALAYALAM
            if (enEnabled) candidates[TranslationLanguageCatalog.ENGLISH.code] = TranslationLanguageCatalog.ENGLISH
        }

        // 2. Legacy Quran active translations (when Quran was not set to Arabic Only)
        if (legacyQuran.explicitDisplayMode != QuranDisplayMode.ARABIC_ONLY && legacyQuranLanguages.isNotEmpty()) {
            legacyQuranLanguages.forEach { lang ->
                candidates[lang.code] = lang
            }
        }

        val orderedCandidates = TranslationLanguageCatalog.sortCanonical(candidates.values)
        val alreadyConfirmed = prefs[Keys.TRANSLATION_UPGRADE_CONFIRMED] == true

        return when {
            orderedCandidates.size == 1 -> {
                Triple(orderedCandidates.single(), false, emptyList())
            }
            orderedCandidates.size >= 2 -> {
                val defaultPick = explicitAppLanguage?.let { appLang ->
                    orderedCandidates.firstOrNull { it.code == appLang.code }
                } ?: orderedCandidates.first()
                val needsConfirm = resolvedShowMeanings && !alreadyConfirmed
                Triple(defaultPick, needsConfirm, if (needsConfirm) orderedCandidates else emptyList())
            }
            else -> {
                val inherited = explicitAppLanguage?.let { TranslationLanguageCatalog.fromAppLanguage(it) }
                    ?: TranslationLanguageCatalog.ENGLISH
                Triple(inherited, false, emptyList())
            }
        }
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
            PrayerName.entries.forEach { prayer ->
                prefs[Keys.prayerAdhanSoundKey(prayer)] = sound.id
            }
        }
    }

    suspend fun setPrayerAdhanSound(prayer: PrayerName, sound: AdhanSound) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.prayerAdhanSoundKey(prayer)] = sound.id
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

    suspend fun setDailyReminderShowSelectedLanguage(show: Boolean) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.DAILY_REMINDER_SHOW_SELECTED_LANG] = show
        }
    }

    /**
     * Persists the single app-wide [showMeanings] preference (defaults to true; turn off for
     * Arabic-only reading across Quran, Daily Reflections, Duas, Adhkar, notifications, and sharing).
     */
    suspend fun setShowMeanings(show: Boolean) {
        AppLocaleManager.saveShowMeaningsSync(context, show)
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.SHOW_MEANINGS] = show
        }
    }

    /**
     * Persists both first-launch language preferences together from the onboarding screen.
     */
    suspend fun setInitialLanguages(
        appLanguage: AppLanguage,
        translationLanguage: TranslationLanguage
    ) {
        AppLocaleManager.saveLanguageSync(context, appLanguage)
        AppLocaleManager.saveTranslationLanguageSync(context, translationLanguage)
        AppLocaleManager.saveShowMeaningsSync(context, true)
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.APP_LANGUAGE_CODE] = appLanguage.code
            prefs[Keys.TRANSLATION_LANGUAGE_CODE] = translationLanguage.code
            prefs[Keys.TRANSLATION_UPGRADE_CONFIRMED] = true
            prefs[Keys.HAS_COMPLETED_LANGUAGE_PICKER] = true
            if (prefs[Keys.SHOW_MEANINGS] == null) {
                prefs[Keys.SHOW_MEANINGS] = true
            }
        }
    }

    /**
     * Persists ONLY the app interface language ([AppLanguage]).
     * Never alters the user's selected religious [TranslationLanguage], location, prayer settings,
     * reading progress, or [showMeanings] preference.
     */
    suspend fun setAppLanguage(language: AppLanguage, isFirstLaunchSelection: Boolean = false) {
        val currentResolved = preferencesFlow.first()
        AppLocaleManager.saveLanguageSync(context, language)
        context.velichamDataStore.edit { prefs ->
            // Lock in the currently effective translation language if not yet explicitly persisted,
            // so changing only App Language never shifts the user's selected religious meaning.
            if (prefs[Keys.TRANSLATION_LANGUAGE_CODE] == null && !isFirstLaunchSelection) {
                prefs[Keys.TRANSLATION_LANGUAGE_CODE] = currentResolved.translationLanguage.code
                AppLocaleManager.saveTranslationLanguageSync(context, currentResolved.translationLanguage)
            }
            prefs[Keys.APP_LANGUAGE_CODE] = language.code
            prefs[Keys.HAS_COMPLETED_LANGUAGE_PICKER] = true
            if (isFirstLaunchSelection && prefs[Keys.SHOW_MEANINGS] == null) {
                prefs[Keys.SHOW_MEANINGS] = true
            }
        }
    }

    /**
     * Persists ONLY the religious [TranslationLanguage] without modifying [AppLanguage]
     * or any reading progress.
     */
    suspend fun setTranslationLanguage(language: TranslationLanguage) {
        AppLocaleManager.saveTranslationLanguageSync(context, language)
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.TRANSLATION_LANGUAGE_CODE] = language.code
            prefs[Keys.TRANSLATION_UPGRADE_CONFIRMED] = true
            prefs[Keys.HAS_COMPLETED_LANGUAGE_PICKER] = true
        }
    }

    /**
     * Test helper to clear all preferences (simulating a fresh install or upgrade setup).
     */
    suspend fun clearAllForTesting() {
        AppLocaleManager.clearForTesting(context)
        context.velichamDataStore.edit { it.clear() }
        quranPrefsRepo.clearAllForTesting()
    }

    suspend fun putRawBooleanPreferenceForTesting(keyName: String, value: Boolean) {
        context.velichamDataStore.edit { prefs ->
            prefs[booleanPreferencesKey(keyName)] = value
        }
    }

    suspend fun putRawStringPreferenceForTesting(keyName: String, value: String) {
        context.velichamDataStore.edit { prefs ->
            prefs[stringPreferencesKey(keyName)] = value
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

    suspend fun setManualMinuteOffset(target: PrayerTimeTarget, offsetMinutes: Int) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.manualOffsetKey(target)] = offsetMinutes.coerceIn(-30, 30)
        }
    }

    suspend fun resetManualMinuteOffsets() {
        context.velichamDataStore.edit { prefs ->
            PrayerTimeTarget.entries.forEach { target ->
                prefs[Keys.manualOffsetKey(target)] = 0
            }
        }
    }

    suspend fun setPrepReminderStyle(style: PrepReminderStyle) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.PREP_REMINDER_STYLE] = style.name
        }
    }

    suspend fun setAdhkarMorningReminder(enabled: Boolean, hour: Int? = null, minute: Int? = null) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.ADHKAR_MORNING_ENABLED] = enabled
            if (hour != null) prefs[Keys.ADHKAR_MORNING_HOUR] = hour.coerceIn(0, 23)
            if (minute != null) prefs[Keys.ADHKAR_MORNING_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setAdhkarEveningReminder(enabled: Boolean, hour: Int? = null, minute: Int? = null) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.ADHKAR_EVENING_ENABLED] = enabled
            if (hour != null) prefs[Keys.ADHKAR_EVENING_HOUR] = hour.coerceIn(0, 23)
            if (minute != null) prefs[Keys.ADHKAR_EVENING_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setRamadanSuhoorReminder(enabled: Boolean, minutesBefore: Int? = null) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.RAMADAN_SUHOOR_ENABLED] = enabled
            if (minutesBefore != null) prefs[Keys.RAMADAN_SUHOOR_MINUTES] = minutesBefore.coerceIn(5, 90)
        }
    }

    suspend fun setRamadanIftarReminder(enabled: Boolean) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.RAMADAN_IFTAR_ENABLED] = enabled
        }
    }

    suspend fun setRamadanLaylatAlQadrReminder(enabled: Boolean) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.RAMADAN_LAYLAT_QADR_ENABLED] = enabled
        }
    }

    suspend fun setJumuahReminderEnabled(enabled: Boolean) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.JUMUAH_REMINDER_ENABLED] = enabled
        }
    }

    suspend fun setJumuahKhutbahTime(hour: Int, minute: Int) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.JUMUAH_KHUTBAH_HOUR] = hour.coerceIn(0, 23)
            prefs[Keys.JUMUAH_KHUTBAH_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setJumuahMinutesBefore(minutesBefore: Int) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.JUMUAH_MINUTES_BEFORE] = minutesBefore.coerceIn(5, 180)
        }
    }

    suspend fun setTasbihHapticIntensity(intensity: TasbihHapticIntensity) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.TASBIH_HAPTIC_INTENSITY] = intensity.storageKey
        }
    }

    suspend fun setTasbihSoundCue(cue: TasbihSoundCue) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.TASBIH_SOUND_CUE] = cue.storageKey
        }
    }

    suspend fun setTasbihCycleMilestoneEnabled(enabled: Boolean) {
        context.velichamDataStore.edit { prefs ->
            prefs[Keys.TASBIH_CYCLE_MILESTONE_ENABLED] = enabled
        }
    }
}
