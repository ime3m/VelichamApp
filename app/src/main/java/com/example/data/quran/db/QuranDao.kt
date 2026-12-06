package com.example.data.quran.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.domain.model.JuzSummary
import kotlinx.coroutines.flow.Flow

data class AyahSearchHit(
    val globalNumber: Int,
    val surahNumber: Int,
    val ayahNumberInSurah: Int,
    val surahEnglishName: String,
    val arabicText: String,
    val matchedTranslationText: String?,
    val matchedEditionName: String?
)

@Dao
interface QuranDao {

    @Query("SELECT COUNT(*) FROM surahs")
    suspend fun getSurahCount(): Int

    @Query("SELECT COUNT(*) FROM ayahs_arabic")
    suspend fun getArabicAyahCount(): Int

    @Query("SELECT * FROM surahs ORDER BY surahNumber ASC")
    fun observeAllSurahs(): Flow<List<SurahEntity>>

    @Query("SELECT * FROM surahs WHERE surahNumber = :surahNumber LIMIT 1")
    suspend fun getSurah(surahNumber: Int): SurahEntity?

    @Query("SELECT * FROM ayahs_arabic WHERE surahNumber = :surahNumber ORDER BY ayahNumberInSurah ASC")
    fun observeArabicAyahsForSurah(surahNumber: Int): Flow<List<AyahArabicEntity>>

    @Query("SELECT * FROM ayahs_arabic WHERE surahNumber = :surahNumber ORDER BY ayahNumberInSurah ASC")
    suspend fun getArabicAyahsForSurahSync(surahNumber: Int): List<AyahArabicEntity>

    @Query("SELECT * FROM ayahs_arabic WHERE globalNumber = :globalNumber LIMIT 1")
    suspend fun getArabicAyahByGlobal(globalNumber: Int): AyahArabicEntity?

    @Query("SELECT * FROM ayahs_arabic WHERE surahNumber = :surahNumber AND ayahNumberInSurah = :ayahNumberInSurah LIMIT 1")
    suspend fun getArabicAyah(surahNumber: Int, ayahNumberInSurah: Int): AyahArabicEntity?

    @Query("SELECT * FROM ayahs_arabic WHERE page = :pageNumber ORDER BY globalNumber ASC LIMIT 1")
    suspend fun getFirstAyahOfPage(pageNumber: Int): AyahArabicEntity?

    @Query("SELECT * FROM ayahs_arabic WHERE juz = :juzNumber ORDER BY globalNumber ASC LIMIT 1")
    suspend fun getFirstAyahOfJuz(juzNumber: Int): AyahArabicEntity?

    @Query("SELECT * FROM ayahs_arabic WHERE page = :pageNumber ORDER BY globalNumber ASC")
    suspend fun getArabicAyahsForPageSync(pageNumber: Int): List<AyahArabicEntity>

    @Query("SELECT * FROM ayahs_arabic WHERE page IN (:pages) ORDER BY globalNumber ASC")
    fun observeArabicAyahsForPages(pages: List<Int>): Flow<List<AyahArabicEntity>>

    @Query("SELECT COUNT(DISTINCT page) FROM ayahs_arabic")
    suspend fun getDistinctPageCount(): Int

    @Query(
        """
        SELECT a.juz AS juzNumber,
               a.surahNumber AS startSurahNumber,
               s.englishName AS startSurahEnglishName,
               s.arabicName AS startSurahArabicName,
               a.ayahNumberInSurah AS startAyahNumber,
               a.page AS startPage
        FROM ayahs_arabic a
        INNER JOIN surahs s ON a.surahNumber = s.surahNumber
        WHERE a.globalNumber IN (SELECT MIN(globalNumber) FROM ayahs_arabic GROUP BY juz)
        ORDER BY a.juz ASC
        """
    )
    fun observeJuzSummaries(): Flow<List<JuzSummary>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSurahs(surahs: List<SurahEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertArabicAyahs(ayahs: List<AyahArabicEntity>)

    @Transaction
    suspend fun populateArabicQuran(
        surahs: List<SurahEntity>,
        ayahs: List<AyahArabicEntity>
    ) {
        insertSurahs(surahs)
        insertArabicAyahs(ayahs)
    }

    // Translation Packages
    @Query("SELECT * FROM translation_packages ORDER BY downloadedAtMillis DESC")
    fun observeDownloadedPackages(): Flow<List<TranslationPackageEntity>>

    @Query("SELECT * FROM translation_packages WHERE editionId = :editionId LIMIT 1")
    suspend fun getDownloadedPackage(editionId: String): TranslationPackageEntity?

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM translation_packages")
    fun observeTotalTranslationBytes(): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPackage(pkg: TranslationPackageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTranslationAyahs(items: List<AyahTranslationEntity>)

    @Transaction
    suspend fun saveTranslationPackage(
        pkg: TranslationPackageEntity,
        ayahs: List<AyahTranslationEntity>
    ) {
        deleteTranslationAyahsByEdition(pkg.editionId)
        insertPackage(pkg)
        ayahs.chunked(500).forEach { chunk ->
            insertTranslationAyahs(chunk)
        }
    }

    @Query("DELETE FROM ayah_translations WHERE editionId = :editionId")
    suspend fun deleteTranslationAyahsByEdition(editionId: String)

    @Query("DELETE FROM translation_packages WHERE editionId = :editionId")
    suspend fun deletePackageRecord(editionId: String)

    @Transaction
    suspend fun deleteTranslationPackage(editionId: String) {
        deleteTranslationAyahsByEdition(editionId)
        deletePackageRecord(editionId)
    }

    @Query(
        "SELECT * FROM ayah_translations WHERE surahNumber = :surahNumber AND editionId IN (:editionIds) ORDER BY ayahNumberInSurah ASC"
    )
    fun observeTranslationsForSurah(
        surahNumber: Int,
        editionIds: List<String>
    ): Flow<List<AyahTranslationEntity>>

    @Query(
        "SELECT * FROM ayah_translations WHERE surahNumber = :surahNumber AND editionId IN (:editionIds) ORDER BY ayahNumberInSurah ASC"
    )
    suspend fun getTranslationsForSurahSync(
        surahNumber: Int,
        editionIds: List<String>
    ): List<AyahTranslationEntity>

    @Query(
        """
        SELECT t.* FROM ayah_translations t
        INNER JOIN ayahs_arabic a ON t.globalNumber = a.globalNumber
        WHERE a.page IN (:pages) AND t.editionId IN (:editionIds)
        ORDER BY t.globalNumber ASC
        """
    )
    fun observeTranslationsForPages(
        pages: List<Int>,
        editionIds: List<String>
    ): Flow<List<AyahTranslationEntity>>

    // Bookmarks
    @Query("SELECT * FROM quran_bookmarks ORDER BY createdAtMillis DESC")
    fun observeBookmarks(): Flow<List<QuranBookmarkEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM quran_bookmarks WHERE globalNumber = :globalNumber)")
    suspend fun isBookmarked(globalNumber: Int): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: QuranBookmarkEntity)

    @Query("DELETE FROM quran_bookmarks WHERE globalNumber = :globalNumber")
    suspend fun deleteBookmark(globalNumber: Int)

    // Search
    @Query(
        """
        SELECT a.globalNumber, a.surahNumber, a.ayahNumberInSurah, s.englishName AS surahEnglishName,
               a.arabicText, NULL AS matchedTranslationText, NULL AS matchedEditionName
        FROM ayahs_arabic a
        INNER JOIN surahs s ON a.surahNumber = s.surahNumber
        WHERE a.arabicText LIKE '%' || :query || '%'
        ORDER BY a.globalNumber ASC
        LIMIT 40
        """
    )
    suspend fun searchArabicAyahs(query: String): List<AyahSearchHit>

    @Query(
        """
        SELECT a.globalNumber, a.surahNumber, a.ayahNumberInSurah, s.englishName AS surahEnglishName,
               a.arabicText, t.translatedText AS matchedTranslationText, p.editionName AS matchedEditionName
        FROM ayah_translations t
        INNER JOIN ayahs_arabic a ON t.globalNumber = a.globalNumber
        INNER JOIN surahs s ON a.surahNumber = s.surahNumber
        INNER JOIN translation_packages p ON t.editionId = p.editionId
        WHERE t.translatedText LIKE '%' || :query || '%'
        ORDER BY a.globalNumber ASC
        LIMIT 60
        """
    )
    suspend fun searchDownloadedTranslations(query: String): List<AyahSearchHit>

    // Daily Islamic Reminders (Offline Cache & Synced Archive)
    @Query("SELECT COUNT(*) FROM daily_reminders")
    suspend fun getDailyReminderCount(): Int

    @Query("SELECT * FROM daily_reminders ORDER BY downloadedAtMillis ASC, id ASC")
    fun observeAllDailyReminders(): Flow<List<DailyReminderEntity>>

    @Query("SELECT * FROM daily_reminders ORDER BY downloadedAtMillis ASC, id ASC")
    suspend fun getAllDailyRemindersSync(): List<DailyReminderEntity>

    @Query("SELECT id FROM daily_reminders")
    suspend fun getAllDailyReminderIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDailyRemindersIfMissing(items: List<DailyReminderEntity>)

    @Query("UPDATE daily_reminders SET isBookmarked = :bookmarked WHERE id = :id")
    suspend fun setDailyReminderBookmarked(id: String, bookmarked: Boolean)

    @Query("SELECT isBookmarked FROM daily_reminders WHERE id = :id LIMIT 1")
    suspend fun isDailyReminderBookmarked(id: String): Boolean?
}
