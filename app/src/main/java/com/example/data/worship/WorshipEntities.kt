package com.example.data.worship

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "adhkar_progress")
data class AdhkarProgressEntity(
    @PrimaryKey val id: String, // "${dateKey}_${dhikrId}"
    val dateKey: String,
    val dhikrId: String,
    val period: String, // "MORNING" | "EVENING"
    val currentCount: Int,
    val targetCount: Int,
    val updatedAtMs: Long
)

@Entity(tableName = "tasbih_state")
data class TasbihStateEntity(
    @PrimaryKey val id: Int = 1,
    val phraseKey: String,
    val arabicPhrase: String,
    val transliteration: String,
    val meaning: String,
    val currentCount: Int,
    val targetCount: Int,
    val totalAllTime: Long,
    val updatedAtMs: Long
)

@Entity(tableName = "tasbih_daily_logs")
data class TasbihDailyLogEntity(
    @PrimaryKey val dateKey: String,
    val dailyCount: Int,
    val completedCycles: Int,
    val updatedAtMs: Long
)

@Entity(tableName = "dua_bookmarks")
data class DuaBookmarkEntity(
    @PrimaryKey val duaId: String,
    val savedAtMs: Long
)

@Entity(tableName = "ramadan_fasting")
data class RamadanFastingEntity(
    @PrimaryKey val id: String, // "${hijriYear}_${hijriDay}"
    val hijriYear: Int,
    val hijriDay: Int,
    val status: String, // "FASTED" | "EXCUSED" | "MISSED" | "UNMARKED"
    val note: String,
    val updatedAtMs: Long
)

@Entity(tableName = "ramadan_quran_goal")
data class RamadanQuranGoalEntity(
    @PrimaryKey val hijriYear: Int,
    val targetJuz: Int,
    val completedPages: Int,
    val completedJuz: Int,
    val updatedAtMs: Long
)
