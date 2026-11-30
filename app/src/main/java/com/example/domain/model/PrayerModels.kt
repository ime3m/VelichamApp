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
    val origin: String
) {
    MISHARY_AL_AFASY(
        id = "mishary",
        displayName = "Mishary Rashid Al-Afasy",
        muezzin = "Sheikh Mishary Al-Afasy",
        origin = "Kuwait · Fajr Tradition"
    ),
    NASSER_AL_QATAMI(
        id = "qatami",
        displayName = "Nasser Al-Qatami",
        muezzin = "Sheikh Nasser Al-Qatami",
        origin = "Riyadh · Hijazi Tone"
    ),
    AHMED_AL_IMADI(
        id = "imadi",
        displayName = "Ahmed Al-Imadi",
        muezzin = "Sheikh Ahmed Al-Imadi",
        origin = "Doha · Classic Call"
    ),
    MAJED_AL_HAMATHANI(
        id = "hamathani",
        displayName = "Majed Al-Hamathani",
        muezzin = "Sheikh Majed Al-Hamathani",
        origin = "UAE · Serene Recitation"
    );

    companion object {
        fun fromId(id: String?): AdhanSound =
            entries.firstOrNull { it.id == id } ?: MISHARY_AL_AFASY
    }
}

data class UserPreferences(
    val location: UserLocation? = null,
    val calculationMethod: CalculationMethod = CalculationMethod.MUSLIM_WORLD_LEAGUE,
    val autoSelectMethodByCountry: Boolean = true,
    val asrSchool: AsrSchool = AsrSchool.SHAFI,
    val use24HourFormat: Boolean = false,
    val notificationsEnabled: Boolean = false,
    val notificationMinutesBefore: Int = 0,
    val prayerAlertModes: Map<PrayerName, PrayerAlertMode> = PrayerName.entries.associateWith {
        PrayerAlertMode.SHORT_ADHAN
    },
    val selectedAdhanSound: AdhanSound = AdhanSound.MISHARY_AL_AFASY,
    val respectDndAndSilentMode: Boolean = true,
    val prepReminderEnabled: Boolean = false,
    val prepEnabledPrayers: Set<PrayerName> = PrayerName.entries.toSet(),
    val prepMinutesPerPrayer: Map<PrayerName, Int> = PrayerName.entries.associateWith { 15 },
    val dailyReminder: DailyReminderPreferences = DailyReminderPreferences(),
    val hijriOffsetDays: Int = 0,
    val qazaBackupEnabled: Boolean = false
) {
    val enabledPrayers: Set<PrayerName>
        get() = prayerAlertModes.filterValues { it != PrayerAlertMode.OFF }.keys

    fun alertModeFor(prayer: PrayerName): PrayerAlertMode {
        if (!notificationsEnabled) return PrayerAlertMode.OFF
        return prayerAlertModes[prayer] ?: PrayerAlertMode.SHORT_ADHAN
    }

    fun isPrepEnabledFor(prayer: PrayerName): Boolean =
        prepReminderEnabled && prepEnabledPrayers.contains(prayer)

    fun prepMinutesFor(prayer: PrayerName): Int =
        (prepMinutesPerPrayer[prayer] ?: 15).coerceIn(1, 90)
}
