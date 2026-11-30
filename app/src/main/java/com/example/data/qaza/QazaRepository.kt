package com.example.data.qaza

import android.content.Context
import androidx.room.withTransaction
import com.example.domain.model.PrayerName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth

/**
 * Local-only repository for Missed Prayer / Qaza tracking.
 *
 * Privacy & truthfulness rules:
 * - Stored strictly on-device in [QazaDatabase].
 * - Never auto-assumes any missed prayer when the app is closed or unopened.
 * - All missed & completed counts reflect explicit user entries and manual edits.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QazaRepository(
    private val database: QazaDatabase
) {
    constructor(context: Context) : this(QazaDatabase.getInstance(context))

    private val dao = database.qazaDao()

    suspend fun ensureInitialized() = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val defaults = PrayerName.entries.map { prayer ->
            QazaBalanceEntity(
                prayerName = prayer.name,
                remainingCount = 0,
                completedCount = 0,
                updatedAtEpochMs = now
            )
        }
        dao.insertBalancesIfMissing(defaults)
    }

    fun observeOverview(
        selectedDateFlow: Flow<LocalDate>,
        selectedMonthFlow: Flow<YearMonth>
    ): Flow<QazaOverview> {
        val dailyLogsFlow = selectedDateFlow.flatMapLatest { date ->
            dao.observeDailyLogs(date.toString())
        }
        val monthlyLogsFlow = selectedMonthFlow.flatMapLatest { ym ->
            dao.observeMonthlyLogs(ym.toString())
        }
        val dateAndMonthFlow = combine(selectedDateFlow, selectedMonthFlow) { d, ym -> d to ym }

        return combine(
            dao.observeBalances(),
            dao.observeRecentLogs(50),
            dailyLogsFlow,
            monthlyLogsFlow,
            dateAndMonthFlow
        ) { balanceRows, recentLogs, dailyLogs, monthlyLogs, (date, ym) ->
            val mapByPrayer = balanceRows.associateBy { it.prayerName }
            val orderedBalances = PrayerName.entries.map { prayer ->
                val row = mapByPrayer[prayer.name]
                QazaPrayerBalance(
                    prayer = prayer,
                    remainingCount = row?.remainingCount?.coerceAtLeast(0) ?: 0,
                    completedCount = row?.completedCount?.coerceAtLeast(0) ?: 0,
                    updatedAtEpochMs = row?.updatedAtEpochMs ?: 0L
                )
            }
            QazaOverview(
                balances = orderedBalances,
                totalRemaining = orderedBalances.sumOf { it.remainingCount },
                totalCompleted = orderedBalances.sumOf { it.completedCount },
                selectedDate = date,
                dailyStats = computePeriodStats(dailyLogs),
                selectedMonth = ym,
                monthlyStats = computePeriodStats(monthlyLogs),
                recentLogs = recentLogs
            )
        }
    }

    suspend fun recordMissedPrayer(
        prayer: PrayerName,
        count: Int = 1,
        date: LocalDate = LocalDate.now(),
        note: String = ""
    ) = withContext(Dispatchers.IO) {
        val safeCount = count.coerceIn(1, 50_000)
        val now = System.currentTimeMillis()
        database.withTransaction {
            val current = dao.getBalance(prayer.name)
                ?: QazaBalanceEntity(prayer.name, 0, 0, now)
            val nextRemaining = (current.remainingCount + safeCount).coerceAtLeast(0)
            dao.upsertBalance(
                current.copy(
                    remainingCount = nextRemaining,
                    updatedAtEpochMs = now
                )
            )
            dao.insertLog(
                QazaLogEntity(
                    prayerName = prayer.name,
                    action = QazaLogAction.MISSED_RECORDED.name,
                    deltaRemaining = safeCount,
                    deltaCompleted = 0,
                    localDateIso = date.toString(),
                    yearMonthIso = YearMonth.from(date).toString(),
                    note = note.trim(),
                    createdAtEpochMs = now
                )
            )
        }
    }

    suspend fun recordCompletedQaza(
        prayer: PrayerName,
        count: Int = 1,
        date: LocalDate = LocalDate.now(),
        note: String = ""
    ) = withContext(Dispatchers.IO) {
        val safeCount = count.coerceIn(1, 50_000)
        val now = System.currentTimeMillis()
        database.withTransaction {
            val current = dao.getBalance(prayer.name)
                ?: QazaBalanceEntity(prayer.name, 0, 0, now)
            val subtracted = minOf(current.remainingCount.coerceAtLeast(0), safeCount)
            val nextRemaining = (current.remainingCount - subtracted).coerceAtLeast(0)
            val nextCompleted = (current.completedCount + safeCount).coerceAtLeast(0)
            dao.upsertBalance(
                current.copy(
                    remainingCount = nextRemaining,
                    completedCount = nextCompleted,
                    updatedAtEpochMs = now
                )
            )
            dao.insertLog(
                QazaLogEntity(
                    prayerName = prayer.name,
                    action = QazaLogAction.QAZA_COMPLETED.name,
                    deltaRemaining = -subtracted,
                    deltaCompleted = safeCount,
                    localDateIso = date.toString(),
                    yearMonthIso = YearMonth.from(date).toString(),
                    note = note.trim(),
                    createdAtEpochMs = now
                )
            )
        }
    }

    suspend fun setManualCounts(
        prayer: PrayerName,
        newRemaining: Int,
        newCompleted: Int,
        date: LocalDate = LocalDate.now(),
        note: String = "Manual edit"
    ) = withContext(Dispatchers.IO) {
        val safeRem = newRemaining.coerceIn(0, 500_000)
        val safeComp = newCompleted.coerceIn(0, 500_000)
        val now = System.currentTimeMillis()
        database.withTransaction {
            val current = dao.getBalance(prayer.name)
                ?: QazaBalanceEntity(prayer.name, 0, 0, now)
            val deltaRem = safeRem - current.remainingCount
            val deltaComp = safeComp - current.completedCount
            if (deltaRem == 0 && deltaComp == 0) return@withTransaction

            dao.upsertBalance(
                current.copy(
                    remainingCount = safeRem,
                    completedCount = safeComp,
                    updatedAtEpochMs = now
                )
            )
            dao.insertLog(
                QazaLogEntity(
                    prayerName = prayer.name,
                    action = QazaLogAction.MANUAL_EDIT.name,
                    deltaRemaining = deltaRem,
                    deltaCompleted = deltaComp,
                    localDateIso = date.toString(),
                    yearMonthIso = YearMonth.from(date).toString(),
                    note = note.trim(),
                    createdAtEpochMs = now
                )
            )
        }
    }

    suspend fun deleteLogAndRevert(logId: Long) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            val log = dao.getLogById(logId) ?: return@withTransaction
            val current = dao.getBalance(log.prayerName)
            if (current != null) {
                val revertedRemaining = (current.remainingCount - log.deltaRemaining).coerceAtLeast(0)
                val revertedCompleted = (current.completedCount - log.deltaCompleted).coerceAtLeast(0)
                dao.upsertBalance(
                    current.copy(
                        remainingCount = revertedRemaining,
                        completedCount = revertedCompleted,
                        updatedAtEpochMs = now
                    )
                )
            }
            dao.deleteLogById(logId)
        }
    }

    suspend fun resetAllData() = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            dao.clearAllLogs()
            dao.clearAllBalances()
            PrayerName.entries.forEach { prayer ->
                dao.upsertBalance(QazaBalanceEntity(prayer.name, 0, 0, now))
            }
        }
    }

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        val balances = dao.getAllBalancesSync()
        val logs = dao.getAllLogsSync()
        val root = JSONObject().apply {
            put("schemaVersion", 1)
            put("app", "VELICHAM")
            put("exportedAtEpochMs", System.currentTimeMillis())
            put(
                "balances",
                JSONArray().apply {
                    balances.forEach { b ->
                        put(
                            JSONObject().apply {
                                put("prayerName", b.prayerName)
                                put("remainingCount", b.remainingCount)
                                put("completedCount", b.completedCount)
                                put("updatedAtEpochMs", b.updatedAtEpochMs)
                            }
                        )
                    }
                }
            )
            put(
                "logs",
                JSONArray().apply {
                    logs.forEach { l ->
                        put(
                            JSONObject().apply {
                                put("prayerName", l.prayerName)
                                put("action", l.action)
                                put("deltaRemaining", l.deltaRemaining)
                                put("deltaCompleted", l.deltaCompleted)
                                put("localDateIso", l.localDateIso)
                                put("yearMonthIso", l.yearMonthIso)
                                put("note", l.note)
                                put("createdAtEpochMs", l.createdAtEpochMs)
                            }
                        )
                    }
                }
            )
        }
        root.toString(2)
    }

    suspend fun importBackupJson(rawJson: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject(rawJson)
            val balancesArr = root.getJSONArray("balances")
            val logsArr = root.optJSONArray("logs") ?: JSONArray()
            val now = System.currentTimeMillis()

            val parsedBalances = mutableMapOf<PrayerName, QazaBalanceEntity>()
            for (i in 0 until balancesArr.length()) {
                val obj = balancesArr.getJSONObject(i)
                val prayer = PrayerName.valueOf(obj.getString("prayerName"))
                parsedBalances[prayer] = QazaBalanceEntity(
                    prayerName = prayer.name,
                    remainingCount = obj.getInt("remainingCount").coerceAtLeast(0),
                    completedCount = obj.getInt("completedCount").coerceAtLeast(0),
                    updatedAtEpochMs = obj.optLong("updatedAtEpochMs", now)
                )
            }

            val parsedLogs = mutableListOf<QazaLogEntity>()
            for (i in 0 until logsArr.length()) {
                val obj = logsArr.getJSONObject(i)
                val prayer = PrayerName.valueOf(obj.getString("prayerName"))
                val dateIso = obj.optString("localDateIso", LocalDate.now().toString())
                val ymIso = obj.optString("yearMonthIso", dateIso.take(7))
                parsedLogs.add(
                    QazaLogEntity(
                        prayerName = prayer.name,
                        action = obj.optString("action", QazaLogAction.MANUAL_EDIT.name),
                        deltaRemaining = obj.optInt("deltaRemaining", 0),
                        deltaCompleted = obj.optInt("deltaCompleted", 0),
                        localDateIso = dateIso,
                        yearMonthIso = ymIso,
                        note = obj.optString("note", ""),
                        createdAtEpochMs = obj.optLong("createdAtEpochMs", now)
                    )
                )
            }

            database.withTransaction {
                dao.clearAllLogs()
                dao.clearAllBalances()
                PrayerName.entries.forEach { prayer ->
                    val entity = parsedBalances[prayer] ?: QazaBalanceEntity(prayer.name, 0, 0, now)
                    dao.upsertBalance(entity)
                }
                parsedLogs.forEach { dao.insertLog(it) }
            }
            parsedLogs.size
        }
    }

    private fun computePeriodStats(logs: List<QazaLogEntity>): QazaPeriodStats {
        var missed = 0
        var completed = 0
        for (log in logs) {
            when (log.logAction) {
                QazaLogAction.MISSED_RECORDED -> missed += log.deltaRemaining.coerceAtLeast(0)
                QazaLogAction.QAZA_COMPLETED -> completed += log.deltaCompleted.coerceAtLeast(0)
                QazaLogAction.MANUAL_EDIT, QazaLogAction.BACKUP_RESTORED -> {
                    if (log.deltaRemaining > 0) missed += log.deltaRemaining
                    if (log.deltaCompleted > 0) completed += log.deltaCompleted
                }
            }
        }
        return QazaPeriodStats(missedLoggedCount = missed, qazaCompletedCount = completed)
    }
}
