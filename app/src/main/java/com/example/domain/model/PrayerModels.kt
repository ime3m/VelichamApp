package com.example.domain.model

import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

enum class PrayerName(val displayName: String, val subtitle: String) {
    FAJR("Fajr", "Dawn Prayer"),
    DHUHR("Dhuhr", "Midday Prayer"),
    ASR("Asr", "Afternoon Prayer"),
    MAGHRIB("Maghrib", "Sunset Prayer"),
    ISHA("Isha", "Night Prayer")
}

enum class CalculationMethod(
    val displayName: String,
    val shortName: String,
    val regionSummary: String,
    val fajrAngle: Double,
    val ishaAngle: Double?,
    val ishaIntervalMinutes: Int? = null,
    val maghribAngle: Double? = null,
    val dhuhrOffsetMinutes: Int = 1
) {
    MUSLIM_WORLD_LEAGUE(
        displayName = "Muslim World League",
        shortName = "MWL",
        regionSummary = "Europe, Far East & Global Standard (18° / 17°)",
        fajrAngle = 18.0,
        ishaAngle = 17.0
    ),
    UMM_AL_QURA(
        displayName = "Umm al-Qura University, Makkah",
        shortName = "Umm al-Qura",
        regionSummary = "Saudi Arabia & Arabian Peninsula (18.5° / 90m)",
        fajrAngle = 18.5,
        ishaAngle = null,
        ishaIntervalMinutes = 90
    ),
    EGYPTIAN(
        displayName = "Egyptian General Authority",
        shortName = "Egyptian",
        regionSummary = "Egypt, Africa, Levant & Parts of Asia (19.5° / 17.5°)",
        fajrAngle = 19.5,
        ishaAngle = 17.5
    ),
    KARACHI(
        displayName = "University of Islamic Sciences, Karachi",
        shortName = "Karachi",
        regionSummary = "Pakistan, India, Bangladesh & Afghanistan (18° / 18°)",
        fajrAngle = 18.0,
        ishaAngle = 18.0
    ),
    ISNA(
        displayName = "Islamic Society of North America",
        shortName = "ISNA",
        regionSummary = "United States & Canada (15° / 15°)",
        fajrAngle = 15.0,
        ishaAngle = 15.0
    ),
    DUBAI(
        displayName = "Dubai / UAE Authority",
        shortName = "Dubai",
        regionSummary = "United Arab Emirates (18.2° / 18.2°)",
        fajrAngle = 18.2,
        ishaAngle = 18.2
    ),
    SINGAPORE(
        displayName = "MUIS (Singapore / SE Asia)",
        shortName = "MUIS",
        regionSummary = "Singapore, Malaysia, Indonesia & Brunei (20° / 18°)",
        fajrAngle = 20.0,
        ishaAngle = 18.0
    ),
    TURKEY(
        displayName = "Diyanet İşleri Başkanlığı",
        shortName = "Diyanet",
        regionSummary = "Turkey & Turkic Regions (18° / 17°)",
        fajrAngle = 18.0,
        ishaAngle = 17.0
    ),
    KUWAIT(
        displayName = "Kuwait Ministry of Awqaf",
        shortName = "Kuwait",
        regionSummary = "Kuwait (18° / 17.5°)",
        fajrAngle = 18.0,
        ishaAngle = 17.5
    ),
    QATAR(
        displayName = "Qatar Calendar House",
        shortName = "Qatar",
        regionSummary = "Qatar (18° / 90m)",
        fajrAngle = 18.0,
        ishaAngle = null,
        ishaIntervalMinutes = 90
    )
}

enum class AsrSchool(val displayName: String, val shortName: String, val shadowFactor: Int) {
    SHAFI("Standard (Shafi, Maliki, Hanbali)", "Shafi", 1),
    HANAFI("Hanafi", "Hanafi", 2)
}

enum class LocationSource(val label: String) {
    GPS("GPS"),
    MANUAL("Manual")
}

data class UserLocation(
    val city: String,
    val country: String,
    val countryCode: String,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String,
    val source: LocationSource
) {
    val zoneId: ZoneId
        get() = runCatching { ZoneId.of(timeZoneId) }.getOrElse { ZoneId.systemDefault() }

    val formattedLabel: String
        get() = if (country.isNotBlank()) "$city, $country" else city
}

data class DailyPrayerTimes(
    val date: LocalDate,
    val timeZoneId: String,
    val fajr: ZonedDateTime,
    val sunrise: ZonedDateTime,
    val dhuhr: ZonedDateTime,
    val asr: ZonedDateTime,
    val maghrib: ZonedDateTime,
    val isha: ZonedDateTime,
    val method: CalculationMethod,
    val asrSchool: AsrSchool
) {
    fun timeFor(prayer: PrayerName): ZonedDateTime = when (prayer) {
        PrayerName.FAJR -> fajr
        PrayerName.DHUHR -> dhuhr
        PrayerName.ASR -> asr
        PrayerName.MAGHRIB -> maghrib
        PrayerName.ISHA -> isha
    }

    fun orderedPrayers(): List<Pair<PrayerName, ZonedDateTime>> = listOf(
        PrayerName.FAJR to fajr,
        PrayerName.DHUHR to dhuhr,
        PrayerName.ASR to asr,
        PrayerName.MAGHRIB to maghrib,
        PrayerName.ISHA to isha
    )
}

data class NextPrayerInfo(
    val prayer: PrayerName,
    val time: ZonedDateTime,
    val remaining: Duration,
    val isTomorrow: Boolean
)

enum class PrayerAlertMode(
    val displayName: String,
    val shortLabel: String,
    val description: String
) {
    FULL_ADHAN(
        displayName = "Full Adhan Audio",
        shortLabel = "Full Adhan",
        description = "Plays the full offline Adhan call to prayer"
    ),
    SHORT_ADHAN(
        displayName = "Short Adhan Sound",
        shortLabel = "Short Adhan",
        description = "Plays a brief opening Takbir notification sound"
    ),
    SILENT(
        displayName = "Silent Notification",
        shortLabel = "Silent",
        description = "Shows a quiet visual notification without sound"
    ),
    OFF(
        displayName = "No Notification",
        shortLabel = "Off",
        description = "Do not notify for this prayer"
    )
}

enum class AdhanSound(
    val id: String,
    val displayName: String,
    val muezzin: String,
    val origin: String,
    val supportsFajrWording: Boolean = false,
    val wordingNote: String = "Classic daily Adhan wording"
) {
    MISHARY_AL_AFASY(
        id = "mishary",
        displayName = "Mishary Rashid Al-Afasy",
        muezzin = "Sheikh Mishary Al-Afasy",
        origin = "Kuwait · Fajr Tradition",
        supportsFajrWording = true,
        wordingNote = "Authentic Fajr wording (As-salatu khayrun minan-nawm)"
    ),
    NASSER_AL_QATAMI(
        id = "qatami",
        displayName = "Nasser Al-Qatami",
        muezzin = "Sheikh Nasser Al-Qatami",
        origin = "Riyadh · Hijazi Tone",
        supportsFajrWording = false,
        wordingNote = "Classic daily Adhan wording"
    ),
    AHMED_AL_IMADI(
        id = "imadi",
        displayName = "Ahmed Al-Imadi",
        muezzin = "Sheikh Ahmed Al-Imadi",
        origin = "Doha · Classic Call",
        supportsFajrWording = false,
        wordingNote = "Classic daily Adhan wording"
    ),
    MAJED_AL_HAMATHANI(
        id = "hamathani",
        displayName = "Majed Al-Hamathani",
        muezzin = "Sheikh Majed Al-Hamathani",
        origin = "UAE · Serene Recitation",
        supportsFajrWording = false,
        wordingNote = "Classic daily Adhan wording"
    );

    companion object {
        val defaultFajrSound: AdhanSound = MISHARY_AL_AFASY

        fun fromId(id: String?): AdhanSound =
            entries.firstOrNull { it.id == id } ?: MISHARY_AL_AFASY
    }
}

enum class PrayerTimeTarget(val displayName: String) {
    FAJR("Fajr"),
    SUNRISE("Sunrise"),
    DHUHR("Dhuhr"),
    ASR("Asr"),
    MAGHRIB("Maghrib"),
    ISHA("Isha");

    companion object {
        fun fromPrayerName(prayer: PrayerName): PrayerTimeTarget = when (prayer) {
            PrayerName.FAJR -> FAJR
            PrayerName.DHUHR -> DHUHR
            PrayerName.ASR -> ASR
            PrayerName.MAGHRIB -> MAGHRIB
            PrayerName.ISHA -> ISHA
        }
    }
}

enum class PrepReminderStyle(
    val displayName: String,
    val description: String
) {
    WUDU(
        displayName = "Wudu Preparation",
        description = "Dedicated prompt to perform Wudu and purify before Salah"
    ),
    SALAH_PREP(
        displayName = "Prayer Preparation",
        description = "General readiness prompt to wrap up tasks and get ready for Salah"
    )
}

data class AdhkarReminderPreferences(
    val morningEnabled: Boolean = false,
    val morningHour: Int = 6,
    val morningMinute: Int = 0,
    val eveningEnabled: Boolean = false,
    val eveningHour: Int = 17,
    val eveningMinute: Int = 30
)

data class RamadanReminderPreferences(
    val suhoorEnabled: Boolean = false,
    val suhoorMinutesBefore: Int = 30,
    val iftarEnabled: Boolean = false,
    val laylatAlQadrEnabled: Boolean = false
)

data class JumuahReminderPreferences(
    val enabled: Boolean = false,
    val khutbahHour: Int = 12,
    val khutbahMinute: Int = 30,
    val minutesBefore: Int = 30
) {
    fun formattedKhutbahTime(use24Hour: Boolean = false): String {
        val h = khutbahHour.coerceIn(0, 23)
        val m = khutbahMinute.coerceIn(0, 59)
        if (use24Hour) {
            return String.format(java.util.Locale.ENGLISH, "%02d:%02d", h, m)
        }
        val h12 = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        val amPm = if (h < 12) "AM" else "PM"
        return String.format(java.util.Locale.ENGLISH, "%d:%02d %s", h12, m, amPm)
    }
}

enum class TasbihHapticIntensity(
    val storageKey: String,
    val tapDurationMs: Long,
    val tapAmplitude: Int,
    val cycleDurationMs: Long,
    val cycleAmplitude: Int
) {
    OFF(
        storageKey = "off",
        tapDurationMs = 0L,
        tapAmplitude = 0,
        cycleDurationMs = 0L,
        cycleAmplitude = 0
    ),
    LIGHT(
        storageKey = "light",
        tapDurationMs = 14L,
        tapAmplitude = 65,
        cycleDurationMs = 32L,
        cycleAmplitude = 115
    ),
    MEDIUM(
        storageKey = "medium",
        tapDurationMs = 26L,
        tapAmplitude = 150,
        cycleDurationMs = 52L,
        cycleAmplitude = 200
    ),
    STRONG(
        storageKey = "strong",
        tapDurationMs = 42L,
        tapAmplitude = 255,
        cycleDurationMs = 78L,
        cycleAmplitude = 255
    );

    val isEnabled: Boolean
        get() = this != OFF

    fun next(): TasbihHapticIntensity {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    companion object {
        fun fromStorageKey(raw: String?): TasbihHapticIntensity {
            if (raw.isNullOrBlank()) return MEDIUM
            return entries.firstOrNull {
                it.storageKey.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true)
            } ?: MEDIUM
        }
    }
}

enum class TasbihSoundCue(
    val storageKey: String
) {
    OFF("off"),
    SYSTEM_CLICK("system_click"),
    WOODEN_BEAD("wooden_bead");

    val isEnabled: Boolean
        get() = this != OFF

    fun next(): TasbihSoundCue {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    companion object {
        fun fromStorageKey(raw: String?): TasbihSoundCue {
            if (raw.isNullOrBlank()) return OFF
            if (raw.equals("scene_acoustic", ignoreCase = true)) return WOODEN_BEAD
            return entries.firstOrNull {
                it.storageKey.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true)
            } ?: OFF
        }
    }
}

data class UserPreferences(
    val location: UserLocation? = null,
    val calculationMethod: CalculationMethod = CalculationMethod.MUSLIM_WORLD_LEAGUE,
    val autoSelectMethodByCountry: Boolean = true,
    val asrSchool: AsrSchool = AsrSchool.SHAFI,
    val use24HourFormat: Boolean = false,
    val manualMinuteOffsets: Map<PrayerTimeTarget, Int> = emptyMap(),
    val notificationsEnabled: Boolean = false,
    val notificationMinutesBefore: Int = 0,
    val prayerAlertModes: Map<PrayerName, PrayerAlertMode> = PrayerName.entries.associateWith {
        PrayerAlertMode.SHORT_ADHAN
    },
    val selectedAdhanSound: AdhanSound = AdhanSound.MISHARY_AL_AFASY,
    val prayerAdhanSounds: Map<PrayerName, AdhanSound> = emptyMap(),
    val respectDndAndSilentMode: Boolean = true,
    val prepReminderEnabled: Boolean = false,
    val prepReminderStyle: PrepReminderStyle = PrepReminderStyle.WUDU,
    val prepEnabledPrayers: Set<PrayerName> = PrayerName.entries.toSet(),
    val prepMinutesPerPrayer: Map<PrayerName, Int> = PrayerName.entries.associateWith { 15 },
    val jumuahReminder: JumuahReminderPreferences = JumuahReminderPreferences(),
    val dailyReminder: DailyReminderPreferences = DailyReminderPreferences(),
    val adhkarReminder: AdhkarReminderPreferences = AdhkarReminderPreferences(),
    val ramadanReminder: RamadanReminderPreferences = RamadanReminderPreferences(),
    val hijriOffsetDays: Int = 0,
    val qazaBackupEnabled: Boolean = false,
    val appLanguage: AppLanguage = AppLanguage.ENGLISH,
    val translationLanguage: TranslationLanguage = TranslationLanguageCatalog.ENGLISH,
    val hasCompletedLanguagePicker: Boolean = true,
    val showMeanings: Boolean = true,
    val needsTranslationConfirmation: Boolean = false,
    val pendingTranslationCandidates: List<TranslationLanguage> = emptyList(),
    val tasbihHapticIntensity: TasbihHapticIntensity = TasbihHapticIntensity.MEDIUM,
    val tasbihSoundCue: TasbihSoundCue = TasbihSoundCue.OFF,
    val tasbihCycleMilestoneEnabled: Boolean = true
) {
    val enabledPrayers: Set<PrayerName>
        get() = prayerAlertModes.filterValues { it != PrayerAlertMode.OFF }.keys

    fun offsetMinutesFor(target: PrayerTimeTarget): Int =
        (manualMinuteOffsets[target] ?: 0).coerceIn(-30, 30)

    fun offsetMinutesFor(prayer: PrayerName): Int =
        offsetMinutesFor(PrayerTimeTarget.fromPrayerName(prayer))

    fun alertModeFor(prayer: PrayerName): PrayerAlertMode {
        if (!notificationsEnabled) return PrayerAlertMode.OFF
        return prayerAlertModes[prayer] ?: PrayerAlertMode.SHORT_ADHAN
    }

    fun adhanSoundFor(prayer: PrayerName): AdhanSound {
        prayerAdhanSounds[prayer]?.let { return it }
        return if (prayer == PrayerName.FAJR && !selectedAdhanSound.supportsFajrWording) {
            AdhanSound.defaultFajrSound
        } else {
            selectedAdhanSound
        }
    }

    fun hasCustomPerPrayerAdhans(): Boolean =
        PrayerName.entries.map { adhanSoundFor(it) }.distinct().size > 1

    fun isPrepEnabledFor(prayer: PrayerName): Boolean =
        prepReminderEnabled && prepEnabledPrayers.contains(prayer)

    fun prepMinutesFor(prayer: PrayerName): Int =
        (prepMinutesPerPrayer[prayer] ?: 15).coerceIn(1, 90)
}
