package com.hifzpath.core.database.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.hifzpath.core.database.HifzPathDatabase
import com.hifzpath.core.database.MushafDatabase
import com.hifzpath.core.database.dao.ActivityDao
import com.hifzpath.core.database.dao.MushafDao
import com.hifzpath.core.database.dao.ProgressDao
import com.hifzpath.core.database.dao.QuranDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context
    ): HifzPathDatabase {
        return Room.databaseBuilder(
            context,
            HifzPathDatabase::class.java,
            "hifzpath.db"
        )
            .addMigrations(HifzPathDatabase.MIGRATION_1_2)
            .fallbackToDestructiveMigration()
            .build()
    }

    /** Explicit migration v1→v2: adds qcfText columns for QPC V2 page fonts. */
    private val MUSHAF_MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE mushaf_words ADD COLUMN qcfText TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE mushaf_lines ADD COLUMN qcfText TEXT")
        }
    }

    @Provides
    @Singleton
    fun provideMushafDatabase(
        @ApplicationContext context: Context
    ): MushafDatabase {
        return Room.databaseBuilder(
            context,
            MushafDatabase::class.java,
            "mushaf_data.db"
        )
            .createFromAsset("database/mushaf_data.db")
            .addMigrations(MUSHAF_MIGRATION_1_2)
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    fun provideQuranDao(database: HifzPathDatabase): QuranDao {
        return database.quranDao()
    }

    @Provides
    fun provideProgressDao(database: HifzPathDatabase): ProgressDao {
        return database.progressDao()
    }

    @Provides
    fun provideActivityDao(database: HifzPathDatabase): ActivityDao {
        return database.activityDao()
    }

    @Provides
    fun provideMushafDao(database: MushafDatabase): MushafDao {
        return database.mushafDao()
    }
}
