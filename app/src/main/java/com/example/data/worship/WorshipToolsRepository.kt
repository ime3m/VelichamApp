package com.example.data.worship

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

enum class FastingStatus(val label: String) {
    UNMARKED("Not Logged"),
    FASTED("Fasted"),
    EXCUSED("Excused"),
    MISSED("Missed")
}

data class TasbihOverview(
    val phraseKey: String = "subhanallah",
    val arabicPhrase: String = "سُبْحَانَ اللَّهِ",
    val transliteration: String = "SubhanAllah",
    val meaning: String = "Glory be to Allah",
    val currentCount: Int = 0,
    val targetCount: Int = 33,
    val dailyCount: Int = 0,
    val completedCyclesToday: Int = 0,
    val totalAllTime: Long = 0L
)

data class RamadanTrackingOverview(
    val hijriYear: Int = 1447,
    val fastingByDay: Map<Int, FastingStatus> = emptyMap(),
    val fastedCount: Int = 0,
    val excusedCount: Int = 0,
    val missedCount: Int = 0,
    val targetJuz: Int = 30,
    val completedPages: Int = 0,
    val completedJuz: Int = 0
)

class WorshipToolsRepository(
    private val dao: WorshipDao
) {

    constructor(context: Context) : this(
        dao = WorshipToolsDatabase.getInstance(context).worshipDao()
    )

    private val tasbihMutex = Mutex()

    suspend fun ensureInitialized() {
        tasbihMutex.withLock {
            ensureInitializedLocked()
        }
    }

    private suspend fun ensureInitializedLocked() {
        if (dao.getTasbihState() == null) {
            val defaultPreset = DuaCatalog.tasbihPresets.first()
            dao.upsertTasbihState(
                TasbihStateEntity(
                    id = 1,
                    phraseKey = defaultPreset.key,
                    arabicPhrase = defaultPreset.arabic,
                    transliteration = defaultPreset.transliteration,
                    meaning = defaultPreset.meaning,
                    currentCount = 0,
                    targetCount = defaultPreset.suggestedTarget,
                    totalAllTime = 0L,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    // ---- Adhkar ----

    fun observeAdhkarCounts(date: LocalDate = LocalDate.now()): Flow<Map<String, Int>> {
        return dao.observeAdhkarForDate(date.toString()).map { list ->
            list.associate { it.dhikrId to it.currentCount }
        }
    }

    suspend fun incrementAdhkar(item: AdhkarItem, date: LocalDate = LocalDate.now()) {
        val dateKey = date.toString()
        val id = "${dateKey}_${item.id}"
        val existing = dao.getAdhkarById(id)
        val nextCount = ((existing?.currentCount ?: 0) + 1).coerceAtMost(item.recommendedCount)
        dao.upsertAdhkarProgress(
            AdhkarProgressEntity(
                id = id,
                dateKey = dateKey,
                dhikrId = item.id,
                period = item.period.name,
                currentCount = nextCount,
                targetCount = item.recommendedCount,
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun resetAdhkarItem(item: AdhkarItem, date: LocalDate = LocalDate.now()) {
        val dateKey = date.toString()
        val id = "${dateKey}_${item.id}"
        dao.upsertAdhkarProgress(
            AdhkarProgressEntity(
                id = id,
                dateKey = dateKey,
                dhikrId = item.id,
                period = item.period.name,
                currentCount = 0,
                targetCount = item.recommendedCount,
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun resetAdhkarPeriod(period: AdhkarPeriod, date: LocalDate = LocalDate.now()) {
        dao.resetAdhkarForDateAndPeriod(date.toString(), period.name)
    }

    // ---- Tasbih ----

    fun observeTasbihOverview(date: LocalDate = LocalDate.now()): Flow<TasbihOverview> {
        return combine(
            dao.observeTasbihState(),
            dao.observeTasbihDailyLog(date.toString())
        ) { state, daily ->
            if (state == null) {
                TasbihOverview(
                    dailyCount = daily?.dailyCount ?: 0,
                    completedCyclesToday = daily?.completedCycles ?: 0
                )
            } else {
                TasbihOverview(
                    phraseKey = state.phraseKey,
                    arabicPhrase = state.arabicPhrase,
                    transliteration = state.transliteration,
                    meaning = state.meaning,
                    currentCount = state.currentCount,
                    targetCount = state.targetCount.coerceAtLeast(1),
                    dailyCount = daily?.dailyCount ?: 0,
                    completedCyclesToday = daily?.completedCycles ?: 0,
                    totalAllTime = state.totalAllTime
                )
            }
        }
    }

    /**
     * Atomically processes a single Digital Tasbih tap.
     * Serialized via [tasbihMutex] so rapid consecutive taps never race or drop counts,
     * and seamlessly starts the next cycle when tapping after reaching the target.
     */
    suspend fun tapTasbih(date: LocalDate = LocalDate.now()): Boolean = tasbihMutex.withLock {
        ensureInitializedLocked()
        val nowMs = System.currentTimeMillis()
        val current = dao.getTasbihState() ?: return@withLock false
        val target = current.targetCount.coerceAtLeast(1)
        val startingCount = if (current.currentCount >= target) 0 else current.currentCount
        val nextCount = startingCount + 1
        val completedCycle = nextCount >= target
        val savedCount = if (completedCycle) target else nextCount

        dao.upsertTasbihState(
            current.copy(
                currentCount = savedCount,
                totalAllTime = current.totalAllTime + 1L,
                updatedAtMs = nowMs
            )
        )

        val dateKey = date.toString()
        val daily = dao.getTasbihDailyLog(dateKey)
        dao.upsertTasbihDailyLog(
            TasbihDailyLogEntity(
                dateKey = dateKey,
                dailyCount = (daily?.dailyCount ?: 0) + 1,
                completedCycles = (daily?.completedCycles ?: 0) + if (completedCycle && startingCount < target) 1 else 0,
                updatedAtMs = nowMs
            )
        )
        completedCycle && startingCount < target
    }

    suspend fun incrementTasbih(date: LocalDate = LocalDate.now()): Boolean = tasbihMutex.withLock {
        ensureInitializedLocked()
        val nowMs = System.currentTimeMillis()
        val current = dao.getTasbihState() ?: return@withLock false
        val target = current.targetCount.coerceAtLeast(1)
        val rawNext = current.currentCount + 1
        val completedCycle = rawNext >= target
        val savedCount = if (completedCycle) target else rawNext

        dao.upsertTasbihState(
            current.copy(
                currentCount = savedCount,
                totalAllTime = current.totalAllTime + 1L,
                updatedAtMs = nowMs
            )
        )

        val dateKey = date.toString()
        val daily = dao.getTasbihDailyLog(dateKey)
        dao.upsertTasbihDailyLog(
            TasbihDailyLogEntity(
                dateKey = dateKey,
                dailyCount = (daily?.dailyCount ?: 0) + 1,
                completedCycles = (daily?.completedCycles ?: 0) + if (completedCycle && current.currentCount < target) 1 else 0,
                updatedAtMs = nowMs
            )
        )
        completedCycle && current.currentCount < target
    }

    suspend fun startNextTasbihCycle() = tasbihMutex.withLock {
        ensureInitializedLocked()
        val current = dao.getTasbihState() ?: return@withLock
        dao.upsertTasbihState(
            current.copy(
                currentCount = 0,
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun undoTasbih(date: LocalDate = LocalDate.now()) = tasbihMutex.withLock {
        ensureInitializedLocked()
        val current = dao.getTasbihState() ?: return@withLock
        if (current.currentCount <= 0) return@withLock
        val nowMs = System.currentTimeMillis()
        dao.upsertTasbihState(
            current.copy(
                currentCount = (current.currentCount - 1).coerceAtLeast(0),
                totalAllTime = (current.totalAllTime - 1L).coerceAtLeast(0L),
                updatedAtMs = nowMs
            )
        )
        val dateKey = date.toString()
        val daily = dao.getTasbihDailyLog(dateKey)
        if (daily != null && daily.dailyCount > 0) {
            dao.upsertTasbihDailyLog(
                daily.copy(
                    dailyCount = (daily.dailyCount - 1).coerceAtLeast(0),
                    updatedAtMs = nowMs
                )
            )
        }
    }

    suspend fun resetTasbihCurrentCount() = tasbihMutex.withLock {
        ensureInitializedLocked()
        val current = dao.getTasbihState() ?: return@withLock
        dao.upsertTasbihState(
            current.copy(
                currentCount = 0,
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun selectTasbihPhrase(preset: TasbihPresetPhrase) = tasbihMutex.withLock {
        ensureInitializedLocked()
        val current = dao.getTasbihState() ?: return@withLock
        dao.upsertTasbihState(
            current.copy(
                phraseKey = preset.key,
                arabicPhrase = preset.arabic,
                transliteration = preset.transliteration,
                meaning = preset.meaning,
                currentCount = 0,
                targetCount = preset.suggestedTarget,
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun setTasbihTarget(target: Int) = tasbihMutex.withLock {
        ensureInitializedLocked()
        val safeTarget = target.coerceIn(1, 10_000)
        val current = dao.getTasbihState() ?: return@withLock
        dao.upsertTasbihState(
            current.copy(
                targetCount = safeTarget,
                currentCount = current.currentCount.coerceAtMost(safeTarget),
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    // ---- Dua Bookmarks ----

    fun observeBookmarkedDuaIds(): Flow<Set<String>> {
        return dao.observeBookmarkedDuaIds().map { it.toSet() }
    }

    suspend fun toggleDuaBookmark(duaId: String) {
        if (dao.isDuaBookmarked(duaId) > 0) {
            dao.deleteDuaBookmark(duaId)
        } else {
            dao.insertDuaBookmark(DuaBookmarkEntity(duaId = duaId, savedAtMs = System.currentTimeMillis()))
        }
    }

    // ---- Ramadan Fasting & Quran Goal ----

    fun observeRamadanTracking(hijriYear: Int): Flow<RamadanTrackingOverview> {
        return combine(
            dao.observeRamadanFasting(hijriYear),
            dao.observeRamadanQuranGoal(hijriYear)
        ) { fastingRows, goal ->
            val statusMap = fastingRows.associate { row ->
                row.hijriDay to runCatching { FastingStatus.valueOf(row.status) }
                    .getOrDefault(FastingStatus.UNMARKED)
            }
            RamadanTrackingOverview(
                hijriYear = hijriYear,
                fastingByDay = statusMap,
                fastedCount = statusMap.values.count { it == FastingStatus.FASTED },
                excusedCount = statusMap.values.count { it == FastingStatus.EXCUSED },
                missedCount = statusMap.values.count { it == FastingStatus.MISSED },
                targetJuz = goal?.targetJuz ?: 30,
                completedPages = goal?.completedPages ?: 0,
                completedJuz = goal?.completedJuz ?: 0
            )
        }
    }

    suspend fun setRamadanFastingStatus(
        hijriYear: Int,
        hijriDay: Int,
        status: FastingStatus,
        note: String = ""
    ) {
        dao.upsertRamadanFasting(
            RamadanFastingEntity(
                id = "${hijriYear}_${hijriDay}",
                hijriYear = hijriYear,
                hijriDay = hijriDay.coerceIn(1, 30),
                status = status.name,
                note = note,
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateRamadanQuranGoal(
        hijriYear: Int,
        targetJuz: Int? = null,
        completedPages: Int? = null,
        completedJuz: Int? = null
    ) {
        val current = dao.getRamadanQuranGoal(hijriYear)
        val safeTargetJuz = (targetJuz ?: current?.targetJuz ?: 30).coerceIn(1, 30)
        val safePages = (completedPages ?: current?.completedPages ?: 0).coerceIn(0, 604)
        val derivedJuz = completedJuz ?: ((safePages * 30) / 604).coerceIn(0, 30)
        dao.upsertRamadanQuranGoal(
            RamadanQuranGoalEntity(
                hijriYear = hijriYear,
                targetJuz = safeTargetJuz,
                completedPages = safePages,
                completedJuz = derivedJuz.coerceIn(0, 30),
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }
}
