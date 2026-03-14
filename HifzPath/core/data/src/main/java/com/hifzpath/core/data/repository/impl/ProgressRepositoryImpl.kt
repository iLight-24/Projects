package com.hifzpath.core.data.repository.impl

import com.hifzpath.core.data.repository.ProgressRepository
import com.hifzpath.core.database.dao.ActivityDao
import com.hifzpath.core.database.dao.ProgressDao
import com.hifzpath.core.database.dao.QuranDao
import com.hifzpath.core.database.entity.AyahProgressEntity
import com.hifzpath.core.database.entity.DailyActivityEntity
import com.hifzpath.core.database.entity.SurahProgressEntity
import com.hifzpath.core.model.AyahProgress
import com.hifzpath.core.model.CompactSurahEntry
import com.hifzpath.core.model.DailyActivity
import com.hifzpath.core.model.SessionStats
import com.hifzpath.core.model.StreakData
import com.hifzpath.core.model.SurahProgress
import com.hifzpath.core.network.FirebaseAuthService
import com.hifzpath.core.network.FirebaseDbService
import com.hifzpath.core.network.FirebasePaths
import com.google.firebase.database.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/** Minimum fraction of words recited in hidden mode for an ayah to count as memorized. */
private const val MEMORIZATION_THRESHOLD = 0.8f

@Singleton
class ProgressRepositoryImpl @Inject constructor(
    private val progressDao: ProgressDao,
    private val activityDao: ActivityDao,
    private val quranDao: QuranDao,
    private val firebaseDb: FirebaseDbService,
    private val authService: FirebaseAuthService
) : ProgressRepository {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    override fun observeSurahProgress(surahNumber: Int): Flow<SurahProgress?> {
        return progressDao.observeSurahProgress(surahNumber).map { entity ->
            entity?.toSurahProgress()
        }
    }

    override fun getAllSurahProgress(): Flow<List<SurahProgress>> {
        return progressDao.getAllSurahProgress().map { entities ->
            entities.map { it.toSurahProgress() }
        }
    }

    override suspend fun getAllSurahProgressSync(): List<SurahProgress> {
        return progressDao.getAllSurahProgressSync().map { it.toSurahProgress() }
    }

    override suspend fun getCompactSurahEntries(): List<CompactSurahEntry> {
        val surahs = quranDao.getAllSurahsSync()
        val progressList = progressDao.getAllSurahProgressSync()
        val progressMap = progressList.associateBy { it.surahNumber }

        return surahs.map { surah ->
            val progress = progressMap[surah.number]
            val completed = progress?.completedAyahs ?: 0
            val percentage = if (surah.totalAyahs > 0) completed.toFloat() / surah.totalAyahs else 0f
            CompactSurahEntry(
                surahNumber = surah.number,
                surahName = surah.nameArabic,
                totalAyahs = surah.totalAyahs,
                completedAyahs = completed,
                completionPercentage = percentage,
                isComplete = completed >= surah.totalAyahs
            )
        }
    }

    override suspend fun markAyahCompleted(
        surahNumber: Int,
        ayahNumber: Int,
        accuracy: Float,
        timeMs: Long,
        mistakes: Int,
        hintsUsed: Boolean,
        hiddenWordRatio: Float
    ) {
        // At least 80% of words must have been recited in hidden mode to count as memorized
        val isMemorized = hiddenWordRatio >= MEMORIZATION_THRESHOLD

        // Update ayah progress
        val existing = progressDao.getAyahProgress(surahNumber, ayahNumber)
        val newCount = (existing?.completionCount ?: 0) + 1
        val bestAccuracy = maxOf(accuracy, existing?.bestAccuracy ?: 0f)
        val avgTime = if (existing != null) {
            ((existing.averageTimeMs * existing.completionCount) + timeMs) / newCount
        } else timeMs

        progressDao.upsertAyahProgress(
            AyahProgressEntity(
                surahNumber = surahNumber,
                ayahNumber = ayahNumber,
                completionCount = newCount,
                bestAccuracy = bestAccuracy,
                lastCompletedAt = System.currentTimeMillis(),
                totalMistakes = (existing?.totalMistakes ?: 0) + mistakes,
                averageTimeMs = avgTime,
                hintsUsed = hintsUsed || (existing?.hintsUsed ?: false),
                memorized = isMemorized || (existing?.memorized ?: false)
            )
        )

        // Update surah progress (binary string)
        val totalAyahs = quranDao.getSurahAyahCount(surahNumber) ?: return
        val surahProgress = progressDao.getSurahProgress(surahNumber)
        val verses = surahProgress?.versesCompleted?.toCharArray()
            ?: CharArray(totalAyahs) { '0' }

        if (ayahNumber in 1..totalAyahs) {
            verses[ayahNumber - 1] = '1'
        }

        val versesStr = String(verses)
        val completedCount = versesStr.count { it == '1' }
        val isComplete = completedCount >= totalAyahs
        val khatmCount = if (isComplete && surahProgress?.completedAyahs != totalAyahs) {
            (surahProgress?.khatmCount ?: 0) + 1
        } else {
            surahProgress?.khatmCount ?: 0
        }

        // Memorization tracking
        val memVerses = surahProgress?.memorizedVerses?.takeIf { it.length == totalAyahs }?.toCharArray()
            ?: CharArray(totalAyahs) { '0' }
        if (isMemorized && ayahNumber in 1..totalAyahs) {
            memVerses[ayahNumber - 1] = '1'
        }
        val memVersesStr = String(memVerses)
        val memCount = memVersesStr.count { it == '1' }
        val isMemorizationComplete = memCount >= totalAyahs
        val memKhatmCount = if (isMemorizationComplete && (surahProgress?.memorizedAyahs ?: 0) != totalAyahs) {
            (surahProgress?.memorizedKhatmCount ?: 0) + 1
        } else {
            surahProgress?.memorizedKhatmCount ?: 0
        }

        val newTotalRecitations = (surahProgress?.totalRecitations ?: 0) + 1

        progressDao.upsertSurahProgress(
            SurahProgressEntity(
                surahNumber = surahNumber,
                versesCompleted = versesStr,
                totalAyahs = totalAyahs,
                completedAyahs = completedCount,
                lastActivityAt = System.currentTimeMillis(),
                khatmCount = khatmCount,
                memorizedVerses = memVersesStr,
                memorizedAyahs = memCount,
                memorizedKhatmCount = memKhatmCount,
                totalRecitations = newTotalRecitations,
                lastVerseRecited = ayahNumber
            )
        )

        // Sync to Firebase if signed in
        syncAyahToFirebase(surahNumber, versesStr, khatmCount, memVersesStr, memCount, memKhatmCount, newTotalRecitations, ayahNumber)
    }

    override suspend fun getAyahProgress(surahNumber: Int, ayahNumber: Int): AyahProgress? {
        return progressDao.getAyahProgress(surahNumber, ayahNumber)?.toAyahProgress()
    }

    override fun observeAyahProgressBySurah(surahNumber: Int): Flow<List<AyahProgress>> {
        return progressDao.getAyahProgressBySurah(surahNumber).map { entities ->
            entities.map { it.toAyahProgress() }
        }
    }

    override suspend fun getTotalCompletedAyahs(): Int {
        return progressDao.getTotalCompletedAyahs()
    }

    override suspend fun getCompletedSurahCount(): Int {
        return progressDao.getCompletedSurahCount()
    }

    override suspend fun getStreakData(): StreakData {
        val uid = authService.uid ?: return StreakData()
        val result = firebaseDb.getValue(FirebasePaths.userStatsPath(uid))
        val snapshot = result.getOrNull() ?: return StreakData()
        return StreakData(
            currentStreak = snapshot.child("currentStreak").getValue(Int::class.java) ?: 0,
            longestStreak = snapshot.child("longestStreak").getValue(Int::class.java) ?: 0,
            lastActiveDate = snapshot.child("lastActiveDate").getValue(String::class.java),
            streakFreezes = snapshot.child("streakFreezes").getValue(Int::class.java) ?: 0,
            totalActiveDays = snapshot.child("totalActiveDays").getValue(Int::class.java) ?: 0
        )
    }

    override suspend fun updateStreak() {
        // Streak is now managed by StreakManager (called from PointsManager.onAyahComplete).
        // This method is kept for interface compatibility but is a no-op.
        // The StreakManager uses Firebase transactions for atomic streak updates.
    }

    override suspend fun recordDailyActivity(activity: DailyActivity) {
        val existing = activityDao.getDailyActivity(activity.date)
        val merged = if (existing != null) {
            DailyActivityEntity(
                date = activity.date,
                ayahsCompleted = existing.ayahsCompleted + activity.ayahsCompleted,
                wordsRecited = existing.wordsRecited + activity.wordsRecited,
                correctWords = existing.correctWords + activity.correctWords,
                wrongWords = existing.wrongWords + activity.wrongWords,
                timeSpentMs = existing.timeSpentMs + activity.timeSpentMs,
                pointsEarned = existing.pointsEarned + activity.pointsEarned,
                quizzesTaken = existing.quizzesTaken + activity.quizzesTaken,
                azkarCompleted = existing.azkarCompleted + activity.azkarCompleted,
                challengesCompleted = existing.challengesCompleted + activity.challengesCompleted,
                sessionsCount = existing.sessionsCount + activity.sessionsCount
            )
        } else {
            DailyActivityEntity(
                date = activity.date,
                ayahsCompleted = activity.ayahsCompleted,
                wordsRecited = activity.wordsRecited,
                correctWords = activity.correctWords,
                wrongWords = activity.wrongWords,
                timeSpentMs = activity.timeSpentMs,
                pointsEarned = activity.pointsEarned,
                quizzesTaken = activity.quizzesTaken,
                azkarCompleted = activity.azkarCompleted,
                challengesCompleted = activity.challengesCompleted,
                sessionsCount = activity.sessionsCount
            )
        }
        activityDao.upsertDailyActivity(merged)
    }

    override suspend fun getRecentActivity(days: Int): List<DailyActivity> {
        return activityDao.getRecentActivity(days).map { it.toDailyActivity() }
    }

    override suspend fun syncToFirebase() {
        val uid = authService.uid ?: return
        val unsynced = activityDao.getUnsyncedActivity()
        for (activity in unsynced) {
            // FIX: Use transaction for daily activity to avoid overwriting web data.
            // The old code used updateChildren with absolute values which could
            // overwrite concurrent writes from the web app.
            val path = "${FirebasePaths.activityStatsPath(uid)}/${activity.date}"
            val result = firebaseDb.runTransaction(path) { mutableData ->
                val curAyahs = mutableData.child("ayahsCompleted").getValue(Int::class.java) ?: 0
                val curWords = mutableData.child("wordsRecited").getValue(Int::class.java) ?: 0
                val curCorrect = mutableData.child("correctWords").getValue(Int::class.java) ?: 0
                val curWrong = mutableData.child("wrongWords").getValue(Int::class.java) ?: 0
                val curTime = mutableData.child("timeSpentMs").getValue(Long::class.java) ?: 0L
                val curPoints = mutableData.child("pointsEarned").getValue(Int::class.java) ?: 0
                val curSessions = mutableData.child("sessionsCount").getValue(Int::class.java) ?: 0

                mutableData.child("ayahsCompleted").value = curAyahs + activity.ayahsCompleted
                mutableData.child("wordsRecited").value = curWords + activity.wordsRecited
                mutableData.child("correctWords").value = curCorrect + activity.correctWords
                mutableData.child("wrongWords").value = curWrong + activity.wrongWords
                mutableData.child("timeSpentMs").value = curTime + activity.timeSpentMs
                mutableData.child("pointsEarned").value = curPoints + activity.pointsEarned
                mutableData.child("sessionsCount").value = curSessions + activity.sessionsCount

                Transaction.success(mutableData)
            }
            if (result.isSuccess) {
                activityDao.markActivitySynced(activity.date)
            }
        }
    }

    override suspend fun syncFromFirebase() {
        val uid = authService.uid ?: return
        val result = firebaseDb.getAllProgress(uid)
        result.onSuccess { snapshot ->
            for (child in snapshot.children) {
                val surahNumber = child.key?.toIntOrNull() ?: continue
                val versesCompleted = child.child("versesCompleted").getValue(String::class.java) ?: continue
                val totalAyahs = quranDao.getSurahAyahCount(surahNumber) ?: continue

                val memorizedVerses = child.child("memorizedVerses").getValue(String::class.java) ?: ""
                val safeMemVerses = if (memorizedVerses.length == totalAyahs) memorizedVerses else "0".repeat(totalAyahs)

                progressDao.upsertSurahProgress(
                    SurahProgressEntity(
                        surahNumber = surahNumber,
                        versesCompleted = versesCompleted,
                        totalAyahs = totalAyahs,
                        completedAyahs = versesCompleted.count { it == '1' },
                        lastActivityAt = child.child("lastActivityAt").getValue(Long::class.java) ?: 0L,
                        khatmCount = child.child("khatmCount").getValue(Int::class.java) ?: 0,
                        memorizedVerses = safeMemVerses,
                        memorizedAyahs = safeMemVerses.count { it == '1' },
                        memorizedKhatmCount = child.child("memorizedKhatmCount").getValue(Int::class.java) ?: 0,
                        totalRecitations = child.child("totalRecitations").getValue(Int::class.java) ?: 0,
                        lastVerseRecited = child.child("lastVerseRecited").getValue(Int::class.java) ?: 0
                    )
                )
            }
        }
    }

    override suspend fun saveSessionStats(stats: SessionStats) {
        val today = dateFormat.format(Date())
        recordDailyActivity(
            DailyActivity(
                date = today,
                ayahsCompleted = stats.ayahsCompleted,
                wordsRecited = stats.totalWords,
                correctWords = stats.correctWords,
                wrongWords = stats.wrongWords,
                timeSpentMs = stats.durationMs,
                pointsEarned = stats.pointsEarned,
                sessionsCount = 1
            )
        )
    }

    // ── Private helpers ──

    private suspend fun syncAyahToFirebase(
        surahNumber: Int,
        versesCompleted: String,
        khatmCount: Int,
        memorizedVerses: String,
        memorizedAyahs: Int,
        memorizedKhatmCount: Int,
        totalRecitations: Int,
        lastVerseRecited: Int
    ) {
        val uid = authService.uid ?: return
        firebaseDb.updateSurahProgress(uid, surahNumber, mapOf(
            "versesCompleted" to versesCompleted,
            "lastActivityAt" to System.currentTimeMillis(),
            "khatmCount" to khatmCount,
            "memorizedVerses" to memorizedVerses,
            "memorizedAyahs" to memorizedAyahs,
            "memorizedKhatmCount" to memorizedKhatmCount,
            "totalRecitations" to totalRecitations,
            "lastVerseRecited" to lastVerseRecited
        ))
    }

    // ── Mappers ──

    private fun SurahProgressEntity.toSurahProgress() = SurahProgress(
        surahNumber = surahNumber,
        versesCompleted = versesCompleted,
        totalAyahs = totalAyahs,
        completedAyahs = completedAyahs,
        completionPercentage = if (totalAyahs > 0) completedAyahs.toFloat() / totalAyahs else 0f,
        isComplete = completedAyahs >= totalAyahs,
        lastActivityAt = lastActivityAt,
        khatmCount = khatmCount,
        memorizedVerses = memorizedVerses,
        memorizedAyahs = memorizedAyahs,
        memorizedPercentage = if (totalAyahs > 0) memorizedAyahs.toFloat() / totalAyahs else 0f,
        memorizedKhatmCount = memorizedKhatmCount,
        totalRecitations = totalRecitations,
        lastVerseRecited = lastVerseRecited
    )

    private fun AyahProgressEntity.toAyahProgress() = AyahProgress(
        surahNumber = surahNumber,
        ayahNumber = ayahNumber,
        completionCount = completionCount,
        bestAccuracy = bestAccuracy,
        lastCompletedAt = lastCompletedAt,
        totalMistakes = totalMistakes,
        averageTimeMs = averageTimeMs,
        hintsUsed = hintsUsed,
        memorized = memorized
    )

    private fun DailyActivityEntity.toDailyActivity() = DailyActivity(
        date = date,
        ayahsCompleted = ayahsCompleted,
        wordsRecited = wordsRecited,
        correctWords = correctWords,
        wrongWords = wrongWords,
        timeSpentMs = timeSpentMs,
        pointsEarned = pointsEarned,
        quizzesTaken = quizzesTaken,
        azkarCompleted = azkarCompleted,
        challengesCompleted = challengesCompleted,
        sessionsCount = sessionsCount
    )

    override suspend fun resetSurahProgress(
        surahNumber: Int,
        resetRecitation: Boolean,
        resetMemorization: Boolean
    ) {
        val entity = progressDao.getSurahProgress(surahNumber) ?: return

        val uid = authService.uid
        val firebaseUpdates = mutableMapOf<String, Any?>()
        val path = "users/$uid/progress/$surahNumber"
        var updated = entity

        if (resetRecitation) {
            val emptyVerses = "0".repeat(entity.totalAyahs)
            updated = updated.copy(
                versesCompleted = emptyVerses,
                completedAyahs = 0,
                totalRecitations = 0,
                lastVerseRecited = 0,
                lastActivityAt = 0L
            )
            if (uid != null) {
                firebaseUpdates["$path/versesCompleted"] = emptyVerses
                firebaseUpdates["$path/completedAyahs"] = 0
                firebaseUpdates["$path/totalRecitations"] = 0
                firebaseUpdates["$path/lastVerseRecited"] = 0
                firebaseUpdates["$path/lastActivityAt"] = 0
            }
        }

        if (resetMemorization) {
            val emptyMem = "0".repeat(entity.totalAyahs)
            updated = updated.copy(
                memorizedVerses = emptyMem,
                memorizedAyahs = 0
            )
            if (uid != null) {
                firebaseUpdates["$path/memorizedVerses"] = emptyMem
                firebaseUpdates["$path/memorizedAyahs"] = 0
            }
        }

        if (updated != entity) {
            progressDao.upsertSurahProgress(updated)
        }

        // Atomically update Firebase
        if (uid != null && firebaseUpdates.isNotEmpty()) {
            firebaseDb.multiPathUpdate(firebaseUpdates)
        }

        // Reset ayah-level progress in Room
        if (resetRecitation || resetMemorization) {
            val ayahEntities = progressDao.getAyahProgressBySurahSync(surahNumber)
            for (ayah in ayahEntities) {
                var updatedAyah = ayah
                if (resetRecitation) {
                    updatedAyah = updatedAyah.copy(
                        completionCount = 0,
                        bestAccuracy = 0f,
                        lastCompletedAt = 0L,
                        totalMistakes = 0,
                        averageTimeMs = 0L,
                        hintsUsed = false
                    )
                }
                if (resetMemorization) {
                    updatedAyah = updatedAyah.copy(memorized = false)
                }
                if (updatedAyah != ayah) {
                    progressDao.upsertAyahProgress(updatedAyah)
                }
            }
        }
    }
}
