package com.example.data.quran.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SurahEntity::class,
        AyahArabicEntity::class,
        TranslationPackageEntity::class,
        AyahTranslationEntity::class,
        QuranBookmarkEntity::class,
        DailyReminderEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class QuranDatabase : RoomDatabase() {
    abstract fun quranDao(): QuranDao

    companion object {
        @Volatile
        private var INSTANCE: QuranDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ayahs_arabic_page` ON `ayahs_arabic` (`page`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ayahs_arabic_juz` ON `ayahs_arabic` (`juz`)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_reminders` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `arabicText` TEXT NOT NULL,
                        `englishMeaning` TEXT NOT NULL,
                        `malayalamMeaning` TEXT NOT NULL,
                        `sourceReference` TEXT NOT NULL,
                        `sourceDetail` TEXT NOT NULL,
                        `surahNumber` INTEGER,
                        `ayahNumber` INTEGER,
                        `isBookmarked` INTEGER NOT NULL DEFAULT 0,
                        `downloadedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): QuranDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    QuranDatabase::class.java,
                    "velicham_quran.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
