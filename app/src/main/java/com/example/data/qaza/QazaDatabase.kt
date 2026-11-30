package com.example.data.qaza

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        QazaBalanceEntity::class,
        QazaLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class QazaDatabase : RoomDatabase() {
    abstract fun qazaDao(): QazaDao

    companion object {
        @Volatile
        private var INSTANCE: QazaDatabase? = null

        fun getInstance(context: Context): QazaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    QazaDatabase::class.java,
                    "velicham_qaza.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
