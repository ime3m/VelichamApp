package com.example.domain.model

enum class ReminderCategory(val displayName: String, val badgeLabel: String) {
    QURAN_VERSE("Quran Verse", "Quran"),
    HADITH("Verified Hadith", "Hadith"),
    DAILY_DUA("Daily Dua", "Dua");

    companion object {
        fun fromRaw(raw: String?): ReminderCategory =
            entries.firstOrNull { it.name == raw } ?: QURAN_VERSE
    }
}

data class DailyIslamicReminder(
    val id: String,
    val category: ReminderCategory,
    val title: String,
    val arabicText: String,
    val englishMeaning: String,
    val malayalamMeaning: String,
    val sourceReference: String,
    val sourceDetail: String,
    val surahNumber: Int? = null,
    val ayahNumber: Int? = null,
    val isBookmarked: Boolean = false,
    val downloadedAtMillis: Long = 0L,
    val additionalTranslations: Map<String, String> = emptyMap()
)

data class DailyReminderPreferences(
    val enabled: Boolean = false,
    val hour: Int = 7,
    val minute: Int = 30,
    val showEnglishMeaning: Boolean = true,
    val showMalayalamMeaning: Boolean = true,
    val showSelectedLanguageMeaning: Boolean = true
) {
    val formattedTime: String
        get() {
            val h12 = when {
                hour == 0 -> 12
                hour > 12 -> hour - 12
                else -> hour
            }
            val amPm = if (hour < 12) "AM" else "PM"
            return "%d:%02d %s".format(h12, minute, amPm)
        }
}

sealed interface ReminderSyncState {
    data object Idle : ReminderSyncState
    data object Syncing : ReminderSyncState
    data class Success(val addedCount: Int) : ReminderSyncState
    data class Failed(val message: String) : ReminderSyncState
}
