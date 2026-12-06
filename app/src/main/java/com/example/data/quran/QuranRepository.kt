package com.example.data.quran

import android.content.Context
import android.util.JsonReader
import com.example.data.quran.db.AyahArabicEntity
import com.example.data.quran.db.AyahSearchHit
import com.example.data.quran.db.AyahTranslationEntity
import com.example.data.quran.db.QuranBookmarkEntity
import com.example.data.quran.db.QuranDao
import com.example.data.quran.db.QuranDatabase
import com.example.data.quran.db.SurahEntity
import com.example.data.quran.db.TranslationPackageEntity
import com.example.domain.model.QuranCatalog
import com.example.domain.model.TranslationEditionCatalogItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

class QuranRepository(private val context: Context) {

    private val dao: QuranDao = QuranDatabase.getInstance(context).quranDao()
    private val populateMutex = Mutex()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    val allSurahs: Flow<List<SurahEntity>> = dao.observeAllSurahs()
    val juzSummaries: Flow<List<com.example.domain.model.JuzSummary>> = dao.observeJuzSummaries()
    val downloadedPackages: Flow<List<TranslationPackageEntity>> = dao.observeDownloadedPackages()
    val totalTranslationBytes: Flow<Long> = dao.observeTotalTranslationBytes()
    val bookmarks: Flow<List<QuranBookmarkEntity>> = dao.observeBookmarks()

    fun observeArabicAyahs(surahNumber: Int): Flow<List<AyahArabicEntity>> =
        dao.observeArabicAyahsForSurah(surahNumber)

    fun observeArabicAyahsForPages(pages: List<Int>): Flow<List<AyahArabicEntity>> {
        if (pages.isEmpty()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return dao.observeArabicAyahsForPages(pages)
    }

    fun observeTranslationsForSurah(
        surahNumber: Int,
        editionIds: List<String>
    ): Flow<List<AyahTranslationEntity>> {
        if (editionIds.isEmpty()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return dao.observeTranslationsForSurah(surahNumber, editionIds)
    }

    suspend fun getTranslationsForSurahSync(
        surahNumber: Int,
        editionIds: List<String>
    ): List<AyahTranslationEntity> = withContext(Dispatchers.IO) {
        if (editionIds.isEmpty()) return@withContext emptyList()
        dao.getTranslationsForSurahSync(surahNumber, editionIds)
    }

    fun observeTranslationsForPages(
        pages: List<Int>,
        editionIds: List<String>
    ): Flow<List<AyahTranslationEntity>> {
        if (pages.isEmpty() || editionIds.isEmpty()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return dao.observeTranslationsForPages(pages, editionIds)
    }

    suspend fun getSurah(surahNumber: Int): SurahEntity? = withContext(Dispatchers.IO) {
        ensureArabicQuranLoaded()
        dao.getSurah(surahNumber)
    }

    suspend fun getArabicAyahsSync(surahNumber: Int): List<AyahArabicEntity> = withContext(Dispatchers.IO) {
        ensureArabicQuranLoaded()
        dao.getArabicAyahsForSurahSync(surahNumber)
    }

    suspend fun getArabicAyah(surahNumber: Int, ayahNumberInSurah: Int): AyahArabicEntity? =
        withContext(Dispatchers.IO) {
            ensureArabicQuranLoaded()
            dao.getArabicAyah(surahNumber, ayahNumberInSurah)
        }

    suspend fun getArabicAyahByGlobal(globalNumber: Int): AyahArabicEntity? =
        withContext(Dispatchers.IO) {
            ensureArabicQuranLoaded()
            dao.getArabicAyahByGlobal(globalNumber)
        }

    suspend fun getArabicAyahsForPageSync(pageNumber: Int): List<AyahArabicEntity> =
        withContext(Dispatchers.IO) {
            ensureArabicQuranLoaded()
            dao.getArabicAyahsForPageSync(pageNumber)
        }

    suspend fun getFirstAyahOfPage(pageNumber: Int): AyahArabicEntity? =
        withContext(Dispatchers.IO) {
            ensureArabicQuranLoaded()
            dao.getFirstAyahOfPage(pageNumber)
        }

    suspend fun getFirstAyahOfJuz(juzNumber: Int): AyahArabicEntity? =
        withContext(Dispatchers.IO) {
            ensureArabicQuranLoaded()
            dao.getFirstAyahOfJuz(juzNumber)
        }

    /**
     * Ensures all 114 Surahs and 6,236 verified Arabic Uthmani Ayahs are populated in Room
     * from the bundled compressed asset. Runs once and never blocks if already loaded.
     */
    suspend fun ensureArabicQuranLoaded() = withContext(Dispatchers.IO) {
        if (dao.getSurahCount() == QuranCatalog.TOTAL_SURAHS &&
            dao.getArabicAyahCount() == QuranCatalog.TOTAL_AYAHS
        ) {
            return@withContext
        }

        populateMutex.withLock {
            if (dao.getSurahCount() == QuranCatalog.TOTAL_SURAHS &&
                dao.getArabicAyahCount() == QuranCatalog.TOTAL_AYAHS
            ) {
                return@withLock
            }

            val surahs = ArrayList<SurahEntity>(QuranCatalog.TOTAL_SURAHS)
            val ayahs = ArrayList<AyahArabicEntity>(QuranCatalog.TOTAL_AYAHS)

            context.assets.open("quran_uthmani.json").use { rawStream ->
                JsonReader(InputStreamReader(rawStream, Charsets.UTF_8)).use { reader ->
                        reader.beginObject()
                        while (reader.hasNext()) {
                            when (reader.nextName()) {
                                "surahs" -> {
                                    reader.beginArray()
                                    while (reader.hasNext()) {
                                        var number = 0
                                        var arabicName = ""
                                        var englishName = ""
                                        var englishMeaning = ""
                                        var revelationType = ""
                                        val surahAyahs = mutableListOf<AyahArabicEntity>()

                                        reader.beginObject()
                                        while (reader.hasNext()) {
                                            when (reader.nextName()) {
                                                "n" -> number = reader.nextInt()
                                                "ar" -> arabicName = reader.nextString()
                                                "en" -> englishName = reader.nextString()
                                                "tr" -> englishMeaning = reader.nextString()
                                                "rev" -> revelationType = reader.nextString()
                                                "ayahs" -> {
                                                    reader.beginArray()
                                                    while (reader.hasNext()) {
                                                        var g = 0
                                                        var v = 0
                                                        var j = 1
                                                        var p = 1
                                                        var t = ""
                                                        reader.beginObject()
                                                        while (reader.hasNext()) {
                                                            when (reader.nextName()) {
                                                                "g" -> g = reader.nextInt()
                                                                "v" -> v = reader.nextInt()
                                                                "j" -> j = reader.nextInt()
                                                                "p" -> p = reader.nextInt()
                                                                "t" -> t = reader.nextString().trimStart('\uFEFF')
                                                                else -> reader.skipValue()
                                                            }
                                                        }
                                                        reader.endObject()
                                                        surahAyahs.add(
                                                            AyahArabicEntity(
                                                                globalNumber = g,
                                                                surahNumber = number,
                                                                ayahNumberInSurah = v,
                                                                juz = j,
                                                                page = p,
                                                                arabicText = t
                                                            )
                                                        )
                                                    }
                                                    reader.endArray()
                                                }
                                                else -> reader.skipValue()
                                            }
                                        }
                                        reader.endObject()

                                        surahs.add(
                                            SurahEntity(
                                                surahNumber = number,
                                                arabicName = arabicName,
                                                englishName = englishName,
                                                englishMeaning = englishMeaning,
                                                revelationType = revelationType,
                                                ayahCount = surahAyahs.size,
                                                startGlobalAyah = surahAyahs.firstOrNull()?.globalNumber ?: 1
                                            )
                                        )
                                        ayahs.addAll(surahAyahs)
                                    }
                                    reader.endArray()
                                }
                                else -> reader.skipValue()
                            }
                        }
                        reader.endObject()
                }
            }

            check(surahs.size == QuranCatalog.TOTAL_SURAHS) {
                "Invalid Uthmani Quran asset: expected 114 surahs, found ${surahs.size}"
            }
            check(ayahs.size == QuranCatalog.TOTAL_AYAHS) {
                "Invalid Uthmani Quran asset: expected 6236 ayahs, found ${ayahs.size}"
            }

            dao.populateArabicQuran(surahs, ayahs)
        }
    }

    /**
     * Downloads a verified translation package from AlQuran Cloud, validates all 6,236 ayahs,
     * and persists it locally in Room for full offline use.
     */
    suspend fun downloadTranslationPackage(
        item: TranslationEditionCatalogItem,
        onProgress: (Float, String) -> Unit
    ): Result<TranslationPackageEntity> = withContext(Dispatchers.IO) {
        val tempFile = File(context.cacheDir, "dl_${item.editionId}.json")
        try {
            ensureArabicQuranLoaded()
            onProgress(0.03f, "Connecting to verified Quran archive...")

            val request = Request.Builder()
                .url(item.downloadUrl)
                .header("User-Agent", "VelichamAndroid/1.0")
                .build()

            val downloadedBytes: Long
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Download failed (HTTP ${response.code}). Please try again later.")
                    )
                }
                val body = response.body
                    ?: return@withContext Result.failure(
                        IllegalStateException("Empty response received from translation server.")
                    )

                val totalBytes = body.contentLength().takeIf { it > 0L } ?: item.estimatedSizeBytes
                var bytesReadTotal = 0L
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            bytesReadTotal += read
                            val dlProgress = (bytesReadTotal.toFloat() / totalBytes.toFloat())
                                .coerceIn(0.05f, 0.72f)
                            val mbDone = bytesReadTotal / (1024f * 1024f)
                            onProgress(
                                dlProgress,
                                String.format("Downloading %s (%.1f MB)...", item.languageName, mbDone)
                            )
                        }
                    }
                }
                downloadedBytes = bytesReadTotal
            }

            onProgress(0.76f, "Verifying 6,236 verses...")
            val parsedAyahs = parseTranslationJson(tempFile)
            if (parsedAyahs.size != QuranCatalog.TOTAL_AYAHS) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Incomplete translation package (${parsedAyahs.size}/6236 verses). Package discarded."
                    )
                )
            }

            onProgress(0.90f, "Saving offline database...")
            val pkg = TranslationPackageEntity(
                editionId = item.editionId,
                languageCode = item.languageCode,
                languageName = item.languageName,
                nativeLanguageName = item.nativeLanguageName,
                translatorName = item.translatorName,
                editionName = item.editionName,
                sourceAttribution = item.sourceAttribution,
                direction = item.direction,
                sizeBytes = downloadedBytes.coerceAtLeast(tempFile.length()),
                ayahCount = parsedAyahs.size,
                downloadedAtMillis = System.currentTimeMillis()
            )
            dao.saveTranslationPackage(pkg, parsedAyahs.map { it.copy(editionId = item.editionId) })
            onProgress(1.0f, "Ready offline")
            Result.success(pkg)
        } catch (t: Throwable) {
            Result.failure(
                IllegalStateException(
                    t.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Network error while downloading ${item.languageName}. Check your connection and retry."
                )
            )
        } finally {
            runCatching { if (tempFile.exists()) tempFile.delete() }
        }
    }

    private fun parseTranslationJson(file: File): List<AyahTranslationEntity> {
        val result = ArrayList<AyahTranslationEntity>(QuranCatalog.TOTAL_AYAHS)
        FileInputStream(file).use { fis ->
            JsonReader(InputStreamReader(fis, Charsets.UTF_8)).use { reader ->
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "data" -> {
                            reader.beginObject()
                            while (reader.hasNext()) {
                                when (reader.nextName()) {
                                    "surahs" -> {
                                        reader.beginArray()
                                        while (reader.hasNext()) {
                                            var surahNum = 0
                                            reader.beginObject()
                                            while (reader.hasNext()) {
                                                when (reader.nextName()) {
                                                    "number" -> surahNum = reader.nextInt()
                                                    "ayahs" -> {
                                                        reader.beginArray()
                                                        while (reader.hasNext()) {
                                                            var globalNum = 0
                                                            var ayahNumInSurah = 0
                                                            var text = ""
                                                            reader.beginObject()
                                                            while (reader.hasNext()) {
                                                                when (reader.nextName()) {
                                                                    "number" -> globalNum = reader.nextInt()
                                                                    "numberInSurah" -> ayahNumInSurah = reader.nextInt()
                                                                    "text" -> text = reader.nextString()
                                                                    else -> reader.skipValue()
                                                                }
                                                            }
                                                            reader.endObject()
                                                            result.add(
                                                                AyahTranslationEntity(
                                                                    editionId = "",
                                                                    globalNumber = globalNum,
                                                                    surahNumber = surahNum,
                                                                    ayahNumberInSurah = ayahNumInSurah,
                                                                    translatedText = text
                                                                )
                                                            )
                                                        }
                                                        reader.endArray()
                                                    }
                                                    else -> reader.skipValue()
                                                }
                                            }
                                            reader.endObject()
                                        }
                                        reader.endArray()
                                    }
                                    else -> reader.skipValue()
                                }
                            }
                            reader.endObject()
                        }
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
            }
        }
        return result
    }

    suspend fun deleteTranslationPackage(editionId: String) = withContext(Dispatchers.IO) {
        dao.deleteTranslationPackage(editionId)
    }

    suspend fun toggleBookmark(ayah: AyahArabicEntity, surahEnglishName: String) = withContext(Dispatchers.IO) {
        if (dao.isBookmarked(ayah.globalNumber)) {
            dao.deleteBookmark(ayah.globalNumber)
        } else {
            dao.insertBookmark(
                QuranBookmarkEntity(
                    globalNumber = ayah.globalNumber,
                    surahNumber = ayah.surahNumber,
                    ayahNumberInSurah = ayah.ayahNumberInSurah,
                    surahEnglishName = surahEnglishName,
                    arabicPreview = ayah.arabicText.take(90),
                    createdAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun removeBookmark(globalNumber: Int) = withContext(Dispatchers.IO) {
        dao.deleteBookmark(globalNumber)
    }

    suspend fun searchAyahs(query: String): List<AyahSearchHit> = withContext(Dispatchers.IO) {
        ensureArabicQuranLoaded()
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()
        val arabicHits = dao.searchArabicAyahs(trimmed)
        val translationHits = dao.searchDownloadedTranslations(trimmed)
        (translationHits + arabicHits).distinctBy { "${it.globalNumber}_${it.matchedEditionName ?: "ar"}" }
    }
}
