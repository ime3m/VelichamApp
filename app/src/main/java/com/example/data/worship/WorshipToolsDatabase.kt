package com.example.data.worship

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        AdhkarProgressEntity::class,
        TasbihStateEntity::class,
        TasbihDailyLogEntity::class,
        DuaBookmarkEntity::class,
        RamadanFastingEntity::class,
        RamadanQuranGoalEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class WorshipToolsDatabase : RoomDatabase() {
    abstract fun worshipDao(): WorshipDao

    companion object {
        @Volatile
        private var instance: WorshipToolsDatabase? = null

        fun getInstance(context: Context): WorshipToolsDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    WorshipToolsDatabase::class.java,
                    "velicham_worship.db"
                ).build().also { instance = it }
            }
        }
    }
}
