package com.example.data.worship

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WorshipDao {

    // Adhkar progress
    @Query("SELECT * FROM adhkar_progress WHERE dateKey = :dateKey")
    fun observeAdhkarForDate(dateKey: String): Flow<List<AdhkarProgressEntity>>

    @Query("SELECT * FROM adhkar_progress WHERE id = :id LIMIT 1")
    suspend fun getAdhkarById(id: String): AdhkarProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdhkarProgress(entry: AdhkarProgressEntity)

    @Query("DELETE FROM adhkar_progress WHERE dateKey = :dateKey AND period = :period")
    suspend fun resetAdhkarForDateAndPeriod(dateKey: String, period: String)

    // Tasbih state & daily log
    @Query("SELECT * FROM tasbih_state WHERE id = 1 LIMIT 1")
    fun observeTasbihState(): Flow<TasbihStateEntity?>

    @Query("SELECT * FROM tasbih_state WHERE id = 1 LIMIT 1")
    suspend fun getTasbihState(): TasbihStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTasbihState(state: TasbihStateEntity)

    @Query("SELECT * FROM tasbih_daily_logs WHERE dateKey = :dateKey LIMIT 1")
    fun observeTasbihDailyLog(dateKey: String): Flow<TasbihDailyLogEntity?>

    @Query("SELECT * FROM tasbih_daily_logs WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getTasbihDailyLog(dateKey: String): TasbihDailyLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTasbihDailyLog(log: TasbihDailyLogEntity)

    // Dua bookmarks
    @Query("SELECT duaId FROM dua_bookmarks ORDER BY savedAtMs DESC")
    fun observeBookmarkedDuaIds(): Flow<List<String>>

    @Query("SELECT COUNT(*) FROM dua_bookmarks WHERE duaId = :duaId")
    suspend fun isDuaBookmarked(duaId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDuaBookmark(bookmark: DuaBookmarkEntity)

    @Query("DELETE FROM dua_bookmarks WHERE duaId = :duaId")
    suspend fun deleteDuaBookmark(duaId: String)

    // Ramadan fasting & Quran goal
    @Query("SELECT * FROM ramadan_fasting WHERE hijriYear = :hijriYear ORDER BY hijriDay ASC")
    fun observeRamadanFasting(hijriYear: Int): Flow<List<RamadanFastingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRamadanFasting(entry: RamadanFastingEntity)

    @Query("SELECT * FROM ramadan_quran_goal WHERE hijriYear = :hijriYear LIMIT 1")
    fun observeRamadanQuranGoal(hijriYear: Int): Flow<RamadanQuranGoalEntity?>

    @Query("SELECT * FROM ramadan_quran_goal WHERE hijriYear = :hijriYear LIMIT 1")
    suspend fun getRamadanQuranGoal(hijriYear: Int): RamadanQuranGoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRamadanQuranGoal(goal: RamadanQuranGoalEntity)
}
