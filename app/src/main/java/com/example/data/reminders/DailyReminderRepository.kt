package com.example.data.reminders

import android.content.Context
import com.example.data.quran.QuranRepository
import com.example.data.quran.db.DailyReminderEntity
import com.example.data.quran.db.QuranDao
import com.example.data.quran.db.QuranDatabase
import com.example.domain.model.DailyIslamicReminder
import com.example.domain.model.ReminderCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.time.LocalDate
import java.util.concurrent.TimeUnit

private data class ExtraVerifiedQuranSpec(
    val id: String,
    val surahNumber: Int,
    val ayahNumber: Int,
    val title: String,
    val category: ReminderCategory = ReminderCategory.QURAN_VERSE
)

class DailyReminderRepository(
    private val context: Context,
    private val dao: QuranDao = QuranDatabase.getInstance(context).quranDao(),
    private val quranRepository: QuranRepository = QuranRepository(context)
) {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    fun observeReminders(): Flow<List<DailyIslamicReminder>> =
        dao.observeAllDailyReminders().map { entities ->
            entities.map { it.toDomain() }
        }

    suspend fun ensureOfflineSeeded() = withContext(Dispatchers.IO) {
        val currentCount = dao.getDailyReminderCount()
        if (currentCount > 0) return@withContext
        val bundled = loadBundledVerifiedReminders()
        if (bundled.isNotEmpty()) {
            dao.insertDailyRemindersIfMissing(bundled)
        }
    }

    suspend fun getReminderForDate(date: LocalDate = LocalDate.now()): DailyIslamicReminder? =
        withContext(Dispatchers.IO) {
            ensureOfflineSeeded()
            val all = dao.getAllDailyRemindersSync().ifEmpty { loadBundledVerifiedReminders() }
            if (all.isEmpty()) return@withContext null
            val idx = Math.floorMod(date.toEpochDay(), all.size.toLong()).toInt()
            all[idx].toDomain()
        }

    fun getReminderForDateBlocking(date: LocalDate = LocalDate.now()): DailyIslamicReminder? {
        return kotlinx.coroutines.runBlocking {
            getReminderForDate(date)
        }
    }

    suspend fun toggleBookmark(reminderId: String) = withContext(Dispatchers.IO) {
        val current = dao.isDailyReminderBookmarked(reminderId) ?: false
        dao.setDailyReminderBookmarked(reminderId, !current)
    }

    /**
     * Downloads additional curated authentic Quranic reflections & Duas from AlQuran Cloud
     * paired with local verified Uthmani Arabic script and verified English (en.sahih) +
     * Malayalam (ml.abdulhameed) translations, persisting them for full offline access.
     */
    suspend fun syncVerifiedQuranPack(): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            ensureOfflineSeeded()
            quranRepository.ensureArabicQuranLoaded()
            val existingIds = dao.getAllDailyReminderIds().toSet()
            val pendingSpecs = EXTRA_VERIFIED_QURAN_SPECS.filter { !existingIds.contains(it.id) }
            if (pendingSpecs.isEmpty()) {
                return@runCatching 0
            }

            val toInsert = mutableListOf<DailyReminderEntity>()
            val baseTime = System.currentTimeMillis()

            pendingSpecs.forEachIndexed { idx, spec ->
                val arabicAyah = dao.getArabicAyah(spec.surahNumber, spec.ayahNumber) ?: return@forEachIndexed
                val surah = dao.getSurah(spec.surahNumber)
                val url = "https://api.alquran.cloud/v1/ayah/${spec.surahNumber}:${spec.ayahNumber}/editions/en.sahih,ml.abdulhameed"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "VelichamAndroid/1.0")
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        error("Unable to fetch verified reminders (HTTP ${response.code}).")
                    }
                    val bodyStr = response.body?.string().orEmpty()
                    val json = JSONObject(bodyStr)
                    val dataArr = json.optJSONArray("data") ?: return@use
                    if (dataArr.length() < 2) return@use

                    val enText = cleanQuotationArtifacts(dataArr.getJSONObject(0).optString("text"))
                    val mlText = cleanQuotationArtifacts(dataArr.getJSONObject(1).optString("text"))
                    if (enText.isBlank() || mlText.isBlank()) return@use

                    val surahName = surah?.englishName ?: "Surah ${spec.surahNumber}"
                    toInsert.add(
                        DailyReminderEntity(
                            id = spec.id,
                            category = spec.category.name,
                            title = spec.title,
                            arabicText = arabicAyah.arabicText.trimStart('\uFEFF').trim(),
                            englishMeaning = enText,
                            malayalamMeaning = mlText,
                            sourceReference = "Surah $surahName (${spec.surahNumber}:${spec.ayahNumber})",
                            sourceDetail = if (spec.category == ReminderCategory.DAILY_DUA) {
                                "Quranic Supplication · Saheeh International · Abdul Hameed & Parappoor"
                            } else {
                                "Quran Uthmani · Saheeh International · Abdul Hameed & Parappoor"
                            },
                            surahNumber = spec.surahNumber,
                            ayahNumber = spec.ayahNumber,
                            isBookmarked = false,
                            downloadedAtMillis = baseTime + idx
                        )
                    )
                }
            }

            if (toInsert.isNotEmpty()) {
                dao.insertDailyRemindersIfMissing(toInsert)
            }
            toInsert.size
        }
    }

    private fun loadBundledVerifiedReminders(): List<DailyReminderEntity> {
        val raw = context.assets.open("daily_islamic_reminders.json").bufferedReader().use { it.readText() }
        val root = JSONObject(raw)
        val arr = root.optJSONArray("reminders") ?: return emptyList()
        val list = ArrayList<DailyReminderEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val surah = if (obj.has("surahNumber") && !obj.isNull("surahNumber")) obj.getInt("surahNumber") else null
            val ayah = if (obj.has("ayahNumber") && !obj.isNull("ayahNumber")) obj.getInt("ayahNumber") else null
            list.add(
                DailyReminderEntity(
                    id = obj.getString("id"),
                    category = ReminderCategory.fromRaw(obj.getString("category")).name,
                    title = obj.getString("title"),
                    arabicText = obj.getString("arabicText").trimStart('\uFEFF').trim(),
                    englishMeaning = cleanQuotationArtifacts(obj.getString("englishMeaning")),
                    malayalamMeaning = cleanQuotationArtifacts(obj.getString("malayalamMeaning")),
                    sourceReference = obj.getString("sourceReference"),
                    sourceDetail = obj.getString("sourceDetail"),
                    surahNumber = surah,
                    ayahNumber = ayah,
                    isBookmarked = false,
                    downloadedAtMillis = i.toLong()
                )
            )
        }
        return list
    }

    private fun cleanQuotationArtifacts(text: String): String {
        var result = text.trim()
        if (result.endsWith("\"") && result.count { it == '"' } % 2 != 0) {
            result = result.dropLast(1).trim()
        }
        return result
    }

    private fun DailyReminderEntity.toDomain(): DailyIslamicReminder = DailyIslamicReminder(
        id = id,
        category = ReminderCategory.fromRaw(category),
        title = title,
        arabicText = arabicText,
        englishMeaning = englishMeaning,
        malayalamMeaning = malayalamMeaning,
        sourceReference = sourceReference,
        sourceDetail = sourceDetail,
        surahNumber = surahNumber,
        ayahNumber = ayahNumber,
        isBookmarked = isBookmarked,
        downloadedAtMillis = downloadedAtMillis
    )

    companion object {
        private val EXTRA_VERIFIED_QURAN_SPECS = listOf(
            ExtraVerifiedQuranSpec("q_2_286", 2, 286, "Allah Does Not Burden Beyond Capacity"),
            ExtraVerifiedQuranSpec("d_q_3_193", 3, 193, "Prayer for Forgiveness", ReminderCategory.DAILY_DUA),
            ExtraVerifiedQuranSpec("q_3_159", 3, 159, "Gentleness & Trust in Allah"),
            ExtraVerifiedQuranSpec("q_8_2", 8, 2, "Qualities of True Believers"),
            ExtraVerifiedQuranSpec("d_q_14_41", 14, 41, "Prayer for Parents & Believers", ReminderCategory.DAILY_DUA),
            ExtraVerifiedQuranSpec("d_q_17_80", 17, 80, "Truthful Entry & Exit", ReminderCategory.DAILY_DUA),
            ExtraVerifiedQuranSpec("d_q_21_87", 21, 87, "Supplication of Prophet Yunus (AS)", ReminderCategory.DAILY_DUA),
            ExtraVerifiedQuranSpec("d_q_28_24", 28, 24, "Supplication of Prophet Musa (AS)", ReminderCategory.DAILY_DUA),
            ExtraVerifiedQuranSpec("q_31_17", 31, 17, "Advice of Luqman (AS)"),
            ExtraVerifiedQuranSpec("q_42_40", 42, 40, "Reward for Pardon & Reconciliation"),
            ExtraVerifiedQuranSpec("q_49_10", 49, 10, "Brotherhood & Peace"),
            ExtraVerifiedQuranSpec("q_49_13", 49, 13, "Honor Through Righteousness")
        )
    }
}
