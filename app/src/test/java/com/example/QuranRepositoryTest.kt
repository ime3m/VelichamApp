package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.quran.QuranRepository
import com.example.data.quran.db.QuranDatabase
import com.example.domain.model.QuranCatalog
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QuranRepositoryTest {

    @Test
    fun `arabic uthmani quran loads all 114 surahs and 6236 ayahs offline`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = QuranRepository(context)
        repo.ensureArabicQuranLoaded()

        val dao = QuranDatabase.getInstance(context).quranDao()
        assertEquals(114, dao.getSurahCount())
        assertEquals(6236, dao.getArabicAyahCount())

        val surahs = repo.allSurahs.first()
        assertEquals(114, surahs.size)
        assertEquals(7, surahs.first { it.surahNumber == 1 }.ayahCount)
        assertEquals(286, surahs.first { it.surahNumber == 2 }.ayahCount)
        assertEquals(129, surahs.first { it.surahNumber == 9 }.ayahCount)
        assertEquals(6, surahs.first { it.surahNumber == 114 }.ayahCount)

        val fatihaAyahs = repo.getArabicAyahsSync(1)
        assertEquals(7, fatihaAyahs.size)
        assertTrue(fatihaAyahs.all { it.arabicText.isNotBlank() })
        assertEquals((1..7).toList(), fatihaAyahs.map { it.ayahNumberInSurah })
    }

    @Test
    fun `language library catalog covers required languages with attribution`() {
        val requiredLanguages = setOf(
            "English", "Malayalam", "Urdu", "Hindi", "Tamil", "Bengali", "Indonesian"
        )
        val catalogLanguages = QuranCatalog.translationEditions.map { it.languageName }.toSet()
        assertTrue(catalogLanguages.containsAll(requiredLanguages))
        assertTrue(
            QuranCatalog.translationEditions.all {
                it.translatorName.isNotBlank() &&
                    it.editionName.isNotBlank() &&
                    it.sourceAttribution.isNotBlank() &&
                    it.estimatedSizeBytes > 0L
            }
        )
        assertTrue(QuranCatalog.reciters.size >= 4)
    }

    @Test
    fun `authentic 604 mushaf pages and 30 juz summaries load offline with exact boundaries`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = QuranRepository(context)
        repo.ensureArabicQuranLoaded()

        val dao = QuranDatabase.getInstance(context).quranDao()
        assertEquals(604, dao.getDistinctPageCount())

        val page1 = repo.getArabicAyahsForPageSync(1)
        assertEquals(7, page1.size)
        assertTrue(page1.all { it.surahNumber == 1 })

        val page2 = repo.getArabicAyahsForPageSync(2)
        assertEquals(5, page2.size)
        assertEquals((1..5).toList(), page2.map { it.ayahNumberInSurah })

        val page187 = repo.getArabicAyahsForPageSync(187)
        assertEquals(9, page187.first().surahNumber)
        assertEquals(1, page187.first().ayahNumberInSurah)

        val page604 = repo.getArabicAyahsForPageSync(604)
        assertEquals(15, page604.size)
        assertEquals(listOf(112, 113, 114), page604.map { it.surahNumber }.distinct())

        val juzs = repo.juzSummaries.first()
        assertEquals(30, juzs.size)
        assertEquals(1, juzs.first().startPage)
        assertEquals(22, juzs[1].startPage)
        assertEquals(582, juzs.last().startPage)
    }

    @Test
    fun `mushaf bismillah helper strips only leading prefix without losing words`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = QuranRepository(context)
        repo.ensureArabicQuranLoaded()

        val fatiha1 = repo.getArabicAyah(1, 1)!!
        assertEquals(
            fatiha1.arabicText,
            com.example.domain.model.QuranTextUtils.formatAyahTextForMushafSurahHeader(
                1, 1, fatiha1.arabicText
            )
        )

        val baqarah1 = repo.getArabicAyah(2, 1)!!
        assertEquals(
            "الٓمٓ",
            com.example.domain.model.QuranTextUtils.formatAyahTextForMushafSurahHeader(
                2, 1, baqarah1.arabicText
            )
        )

        val tawbah1 = repo.getArabicAyah(9, 1)!!
        assertEquals(
            tawbah1.arabicText,
            com.example.domain.model.QuranTextUtils.formatAyahTextForMushafSurahHeader(
                9, 1, tawbah1.arabicText
            )
        )

        val qadr1 = repo.getArabicAyah(97, 1)!!
        val strippedQadr = com.example.domain.model.QuranTextUtils.formatAyahTextForMushafSurahHeader(
            97, 1, qadr1.arabicText
        )
        assertTrue(strippedQadr.startsWith("إِنَّآ"))
    }
}
