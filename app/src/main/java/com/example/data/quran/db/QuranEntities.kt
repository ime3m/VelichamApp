package com.example.data.quran.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "surahs")
data class SurahEntity(
    @PrimaryKey val surahNumber: Int,
    val arabicName: String,
    val englishName: String,
    val englishMeaning: String,
    val revelationType: String,
    val ayahCount: Int,
    val startGlobalAyah: Int
)

@Entity(
    tableName = "ayahs_arabic",
    indices = [
        Index(value = ["surahNumber", "ayahNumberInSurah"], unique = true),
        Index(value = ["page"]),
        Index(value = ["juz"])
    ]
)
data class AyahArabicEntity(
    @PrimaryKey val globalNumber: Int,
    val surahNumber: Int,
    val ayahNumberInSurah: Int,
    val juz: Int,
    val page: Int,
    val arabicText: String
)

@Entity(tableName = "translation_packages")
data class TranslationPackageEntity(
    @PrimaryKey val editionId: String,
    val languageCode: String,
    val languageName: String,
    val nativeLanguageName: String,
    val translatorName: String,
    val editionName: String,
    val sourceAttribution: String,
    val direction: String,
    val sizeBytes: Long,
    val ayahCount: Int,
    val downloadedAtMillis: Long
)

@Entity(
    tableName = "ayah_translations",
    primaryKeys = ["editionId", "globalNumber"],
    indices = [
        Index(value = ["editionId", "surahNumber"]),
        Index(value = ["globalNumber"])
    ]
)
data class AyahTranslationEntity(
    val editionId: String,
    val globalNumber: Int,
    val surahNumber: Int,
    val ayahNumberInSurah: Int,
    val translatedText: String
)

@Entity(tableName = "quran_bookmarks")
data class QuranBookmarkEntity(
    @PrimaryKey val globalNumber: Int,
    val surahNumber: Int,
    val ayahNumberInSurah: Int,
    val surahEnglishName: String,
    val arabicPreview: String,
    val createdAtMillis: Long
)

@Entity(tableName = "daily_reminders")
data class DailyReminderEntity(
    @PrimaryKey val id: String,
    val category: String,
    val title: String,
    val arabicText: String,
    val englishMeaning: String,
    val malayalamMeaning: String,
    val sourceReference: String,
    val sourceDetail: String,
    val surahNumber: Int?,
    val ayahNumber: Int?,
    val isBookmarked: Boolean,
    val downloadedAtMillis: Long
)
