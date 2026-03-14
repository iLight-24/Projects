package com.hifzpath.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.hifzpath.core.database.entity.ActivityLogEntity
import com.hifzpath.core.database.entity.DailyActivityEntity
import com.hifzpath.core.database.entity.QuizHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityDao {

    // ── Daily Activity ──

    @Query("SELECT * FROM daily_activity WHERE date = :date")
    suspend fun getDailyActivity(date: String): DailyActivityEntity?

    @Query("SELECT * FROM daily_activity WHERE date = :date")
    fun observeDailyActivity(date: String): Flow<DailyActivityEntity?>

    @Query("SELECT * FROM daily_activity ORDER BY date DESC LIMIT :limit")
    suspend fun getRecentActivity(limit: Int = 30): List<DailyActivityEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyActivity(activity: DailyActivityEntity)

    @Query("SELECT * FROM daily_activity WHERE syncedToFirebase = 0")
    suspend fun getUnsyncedActivity(): List<DailyActivityEntity>

    @Query("UPDATE daily_activity SET syncedToFirebase = 1 WHERE date = :date")
    suspend fun markActivitySynced(date: String)

    // ── Activity Log ──

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLogEntry(entry: ActivityLogEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLogEntries(entries: List<ActivityLogEntity>)

    @Query("SELECT * FROM activity_log WHERE syncedToFirebase = 0 ORDER BY timestamp LIMIT :limit")
    suspend fun getUnsyncedLogEntries(limit: Int = 100): List<ActivityLogEntity>

    @Query("UPDATE activity_log SET syncedToFirebase = 1 WHERE id IN (:ids)")
    suspend fun markLogEntriesSynced(ids: List<String>)

    @Query("DELETE FROM activity_log WHERE timestamp < :before AND syncedToFirebase = 1")
    suspend fun cleanupOldSyncedEntries(before: Long)

    // ── Quiz History ──

    @Insert
    suspend fun insertQuizHistory(entry: QuizHistoryEntity)

    @Query("SELECT * FROM quiz_history ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getQuizHistory(limit: Int = 50): List<QuizHistoryEntity>

    @Query("SELECT * FROM quiz_history ORDER BY timestamp DESC")
    fun observeQuizHistory(): Flow<List<QuizHistoryEntity>>

    @Query("SELECT COUNT(*) FROM quiz_history")
    suspend fun getQuizCount(): Int

    @Query("SELECT MAX(score) FROM quiz_history")
    suspend fun getBestQuizScore(): Int?

    @Query("SELECT AVG(CAST(correctAnswers AS FLOAT) / totalQuestions) FROM quiz_history")
    suspend fun getAverageQuizAccuracy(): Float?

    // ── Clear all user data ──

    @Query("DELETE FROM daily_activity")
    suspend fun deleteAllDailyActivity()

    @Query("DELETE FROM activity_log")
    suspend fun deleteAllActivityLog()

    @Query("DELETE FROM quiz_history")
    suspend fun deleteAllQuizHistory()
}
