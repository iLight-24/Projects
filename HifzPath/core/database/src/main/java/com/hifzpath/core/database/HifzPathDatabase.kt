package com.hifzpath.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.hifzpath.core.database.dao.ActivityDao
import com.hifzpath.core.database.dao.ProgressDao
import com.hifzpath.core.database.dao.QuranDao
import com.hifzpath.core.database.entity.ActivityLogEntity
import com.hifzpath.core.database.entity.AyahEntity
import com.hifzpath.core.database.entity.AyahProgressEntity
import com.hifzpath.core.database.entity.DailyActivityEntity
import com.hifzpath.core.database.entity.QuizHistoryEntity
import com.hifzpath.core.database.entity.SurahEntity
import com.hifzpath.core.database.entity.SurahProgressEntity

@Database(
    entities = [
        AyahEntity::class,
        SurahEntity::class,
        AyahProgressEntity::class,
        SurahProgressEntity::class,
        DailyActivityEntity::class,
        ActivityLogEntity::class,
        QuizHistoryEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class HifzPathDatabase : RoomDatabase() {
    abstract fun quranDao(): QuranDao
    abstract fun progressDao(): ProgressDao
    abstract fun activityDao(): ActivityDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Add memorization + tracking columns to surah_progress
                db.execSQL("ALTER TABLE surah_progress ADD COLUMN memorizedVerses TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE surah_progress ADD COLUMN memorizedAyahs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE surah_progress ADD COLUMN memorizedKhatmCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE surah_progress ADD COLUMN totalRecitations INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE surah_progress ADD COLUMN lastVerseRecited INTEGER NOT NULL DEFAULT 0")
                // Add memorized flag to ayah_progress
                db.execSQL("ALTER TABLE ayah_progress ADD COLUMN memorized INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
