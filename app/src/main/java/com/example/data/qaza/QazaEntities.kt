package com.example.data.qaza

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.PrayerName
import java.time.LocalDate
import java.time.YearMonth

enum class QazaLogAction(val label: String) {
    MISSED_RECORDED("Missed Logged"),
    QAZA_COMPLETED("Qaza Completed"),
    MANUAL_EDIT("Manual Adjustment"),
    BACKUP_RESTORED("Backup Restored")
}

@Entity(tableName = "qaza_balances")
data class QazaBalanceEntity(
    @PrimaryKey val prayerName: String,
    val remainingCount: Int,
    val completedCount: Int,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "qaza_logs")
data class QazaLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val prayerName: String,
    val action: String,
    val deltaRemaining: Int,
    val deltaCompleted: Int,
    val localDateIso: String,
    val yearMonthIso: String,
    val note: String = "",
    val createdAtEpochMs: Long
) {
    val prayer: PrayerName?
        get() = runCatching { PrayerName.valueOf(prayerName) }.getOrNull()

    val logAction: QazaLogAction
        get() = runCatching { QazaLogAction.valueOf(action) }.getOrElse { QazaLogAction.MANUAL_EDIT }
}

data class QazaPrayerBalance(
    val prayer: PrayerName,
    val remainingCount: Int,
    val completedCount: Int,
    val updatedAtEpochMs: Long
)

data class QazaPeriodStats(
    val missedLoggedCount: Int = 0,
    val qazaCompletedCount: Int = 0
)

data class QazaOverview(
    val balances: List<QazaPrayerBalance> = PrayerName.entries.map {
        QazaPrayerBalance(prayer = it, remainingCount = 0, completedCount = 0, updatedAtEpochMs = 0L)
    },
    val totalRemaining: Int = 0,
    val totalCompleted: Int = 0,
    val selectedDate: LocalDate = LocalDate.now(),
    val dailyStats: QazaPeriodStats = QazaPeriodStats(),
    val selectedMonth: YearMonth = YearMonth.now(),
    val monthlyStats: QazaPeriodStats = QazaPeriodStats(),
    val recentLogs: List<QazaLogEntity> = emptyList()
)
