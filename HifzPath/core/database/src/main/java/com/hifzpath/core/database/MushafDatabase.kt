package com.hifzpath.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.hifzpath.core.database.dao.MushafDao
import com.hifzpath.core.database.entity.MushafLineEntity
import com.hifzpath.core.database.entity.MushafPageEntity
import com.hifzpath.core.database.entity.MushafWordEntity

/**
 * Read-only Room database for mushaf page layout data.
 * Pre-packaged from assets/database/mushaf_data.db (604 pages, ~77K words).
 */
@Database(
    entities = [
        MushafPageEntity::class,
        MushafLineEntity::class,
        MushafWordEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class MushafDatabase : RoomDatabase() {
    abstract fun mushafDao(): MushafDao
}
