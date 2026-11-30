package com.example.data.qaza

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface QazaDao {

    @Query("SELECT * FROM qaza_balances")
    fun observeBalances(): Flow<List<QazaBalanceEntity>>

    @Query("SELECT * FROM qaza_balances")
    suspend fun getAllBalancesSync(): List<QazaBalanceEntity>

    @Query("SELECT * FROM qaza_balances WHERE prayerName = :prayerName LIMIT 1")
    suspend fun getBalance(prayerName: String): QazaBalanceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBalance(entity: QazaBalanceEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBalancesIfMissing(entities: List<QazaBalanceEntity>)

    @Query("SELECT * FROM qaza_logs ORDER BY createdAtEpochMs DESC, id DESC LIMIT :limit")
    fun observeRecentLogs(limit: Int = 50): Flow<List<QazaLogEntity>>

    @Query("SELECT * FROM qaza_logs WHERE localDateIso = :localDateIso ORDER BY createdAtEpochMs DESC, id DESC")
    fun observeDailyLogs(localDateIso: String): Flow<List<QazaLogEntity>>

    @Query("SELECT * FROM qaza_logs WHERE yearMonthIso = :yearMonthIso ORDER BY createdAtEpochMs DESC, id DESC")
    fun observeMonthlyLogs(yearMonthIso: String): Flow<List<QazaLogEntity>>

    @Query("SELECT * FROM qaza_logs ORDER BY createdAtEpochMs DESC, id DESC")
    suspend fun getAllLogsSync(): List<QazaLogEntity>

    @Query("SELECT * FROM qaza_logs WHERE id = :id LIMIT 1")
    suspend fun getLogById(id: Long): QazaLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: QazaLogEntity): Long

    @Query("DELETE FROM qaza_logs WHERE id = :id")
    suspend fun deleteLogById(id: Long)

    @Query("DELETE FROM qaza_logs")
    suspend fun clearAllLogs()

    @Query("DELETE FROM qaza_balances")
    suspend fun clearAllBalances()
}
