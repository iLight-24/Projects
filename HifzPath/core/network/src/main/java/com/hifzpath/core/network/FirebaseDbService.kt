package com.hifzpath.core.network

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.ServerValue
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Firebase Realtime Database paths matching the web app's schema.
 */
object FirebasePaths {
    // User-scoped paths (under users/{uid}/)
    const val USERS = "users"
    const val STATS = "stats"
    const val PROFILE = "profile"
    const val PROGRESS = "progress"          // users/{uid}/progress/{surahNumber}
    const val QUIZ_HISTORY = "quizHistory"    // users/{uid}/quizHistory
    const val QUIZ_STATS = "quizStats"        // users/{uid}/quizStats
    const val CHALLENGES = "challenges"      // users/{uid}/challenges
    const val OBJECTIVES = "objectives"      // users/{uid}/objectives
    const val ACHIEVEMENTS = "achievements"  // users/{uid}/achievements
    const val SETTINGS = "settings"          // users/{uid}/settings

    // Global paths
    const val LEADERBOARD = "publicLeaderboard"
    const val GLOBAL_COUNTER = "globalCounter"
    const val GLOBAL_STATS = "globalStats"
    const val RECENT_ACTIVITY = "recentActivity"
    const val ACTIVITY_LOGS = "activityLogs"       // activityLogs/{uid}
    const val ACTIVITY_STATS = "activityStats"     // activityStats/{uid}
    const val ACTIVITY_INDEX = "activityIndex"
    const val DIAGNOSTICS = "diagnostics"

    // Helper to build user path
    fun userPath(uid: String) = "$USERS/$uid"
    fun userStatsPath(uid: String) = "$USERS/$uid/$STATS"
    fun userProfilePath(uid: String) = "$USERS/$uid/$PROFILE"
    fun userProgressPath(uid: String, surahNumber: Int) = "$USERS/$uid/$PROGRESS/$surahNumber"
    fun userAllProgressPath(uid: String) = "$USERS/$uid/$PROGRESS"
    fun userQuizHistoryPath(uid: String) = "$USERS/$uid/$QUIZ_HISTORY"
    fun userQuizStatsPath(uid: String) = "$USERS/$uid/$QUIZ_STATS"
    fun userChallengesPath(uid: String) = "$USERS/$uid/$CHALLENGES"
    fun userObjectivesPath(uid: String) = "$USERS/$uid/$OBJECTIVES"
    fun userAchievementsPath(uid: String) = "$USERS/$uid/$ACHIEVEMENTS"
    fun activityLogsPath(uid: String) = "$ACTIVITY_LOGS/$uid"
    fun activityStatsPath(uid: String) = "$USERS/$uid/dailyActivity"
}

/**
 * Service for interacting with Firebase Realtime Database.
 * Mirrors the web app's full RTDB schema.
 */
@Singleton
class FirebaseDbService @Inject constructor(
    private val database: FirebaseDatabase
) {
    private val rootRef: DatabaseReference get() = database.reference

    // ══════════════════════════════════════
    // Generic RTDB Operations
    // ══════════════════════════════════════

    /**
     * Write a value to a path.
     */
    suspend fun setValue(path: String, value: Any?): Result<Unit> {
        return try {
            rootRef.child(path).setValue(value).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Update multiple children at a path.
     */
    suspend fun updateChildren(path: String, updates: Map<String, Any?>): Result<Unit> {
        return try {
            rootRef.child(path).updateChildren(updates).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Multi-path atomic update from root.
     */
    suspend fun multiPathUpdate(updates: Map<String, Any?>): Result<Unit> {
        return try {
            rootRef.updateChildren(updates).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Read a value once from a path.
     */
    suspend fun getValue(path: String): Result<DataSnapshot> {
        return try {
            val snapshot = rootRef.child(path).get().await()
            Result.success(snapshot)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Observe a path as a Flow of DataSnapshots.
     */
    fun observeValue(path: String): Flow<DataSnapshot> = callbackFlow {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        rootRef.child(path).addValueEventListener(listener)
        awaitClose { rootRef.child(path).removeEventListener(listener) }
    }

    /**
     * Push a new child with auto-generated key.
     */
    suspend fun push(path: String, value: Any): Result<String> {
        return try {
            val ref = rootRef.child(path).push()
            ref.setValue(value).await()
            Result.success(ref.key ?: "")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Delete a value at a path.
     */
    suspend fun removeValue(path: String): Result<Unit> {
        return try {
            rootRef.child(path).removeValue().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Run a transaction at a path.
     */
    suspend fun runTransaction(
        path: String,
        transform: (MutableData) -> Transaction.Result
    ): Result<DataSnapshot> {
        return try {
            val result = kotlinx.coroutines.suspendCancellableCoroutine { continuation ->
                rootRef.child(path).runTransaction(object : Transaction.Handler {
                    override fun doTransaction(data: MutableData): Transaction.Result {
                        return transform(data)
                    }

                    override fun onComplete(
                        error: DatabaseError?,
                        committed: Boolean,
                        snapshot: DataSnapshot?
                    ) {
                        if (error != null) {
                            continuation.resumeWith(Result.failure(error.toException()))
                        } else if (snapshot != null) {
                            continuation.resumeWith(Result.success(snapshot))
                        } else {
                            continuation.resumeWith(
                                Result.failure(Exception("Transaction completed with null snapshot"))
                            )
                        }
                    }
                })
            }
            Result.success(result)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ══════════════════════════════════════
    // User Stats
    // ══════════════════════════════════════

    suspend fun getUserStats(uid: String): Result<DataSnapshot> {
        return getValue(FirebasePaths.userStatsPath(uid))
    }

    suspend fun updateUserStats(uid: String, stats: Map<String, Any?>): Result<Unit> {
        return updateChildren(FirebasePaths.userStatsPath(uid), stats)
    }

    // ══════════════════════════════════════
    // Surah Progress
    // ══════════════════════════════════════

    suspend fun getSurahProgress(uid: String, surahNumber: Int): Result<DataSnapshot> {
        return getValue(FirebasePaths.userProgressPath(uid, surahNumber))
    }

    suspend fun updateSurahProgress(uid: String, surahNumber: Int, data: Map<String, Any?>): Result<Unit> {
        return updateChildren(FirebasePaths.userProgressPath(uid, surahNumber), data)
    }

    suspend fun getAllProgress(uid: String): Result<DataSnapshot> {
        return getValue(FirebasePaths.userAllProgressPath(uid))
    }

    // ══════════════════════════════════════
    // Global Counter
    // ══════════════════════════════════════

    /**
     * Increment the global counter atomically using ServerValue.increment().
     * No client-side transaction needed — the server applies the increment directly,
     * eliminating contention when many users increment simultaneously.
     */
    suspend fun incrementGlobalCounter(amount: Int = 1): Result<Unit> {
        return try {
            rootRef.child(FirebasePaths.GLOBAL_COUNTER)
                .setValue(ServerValue.increment(amount.toLong())).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeGlobalCounter(): Flow<DataSnapshot> {
        return observeValue(FirebasePaths.GLOBAL_COUNTER)
    }

    // ══════════════════════════════════════
    // Leaderboard
    // ══════════════════════════════════════

    /**
     * Update a leaderboard entry using merge (preserves fields not in the map).
     * FIX: Changed from setValue (which wiped web-only fields like weeklyAyahs,
     * monthlyAyahs, countryCode, isAnonymous) to updateChildren (merge).
     */
    suspend fun updateLeaderboardEntry(uid: String, entry: Map<String, Any?>): Result<Unit> {
        return updateChildren("${FirebasePaths.LEADERBOARD}/$uid", entry)
    }

    fun observeLeaderboard(): Flow<DataSnapshot> {
        return observeValue(FirebasePaths.LEADERBOARD)
    }

    /**
     * Fetch a paginated slice of the leaderboard, ordered by a child field.
     * Uses limitToLast() to get the top entries (highest values).
     * This downloads only [limit] entries instead of the entire leaderboard.
     */
    suspend fun getLeaderboardPage(orderBy: String, limit: Int): Result<DataSnapshot> {
        return try {
            val snapshot = rootRef.child(FirebasePaths.LEADERBOARD)
                .orderByChild(orderBy)
                .limitToLast(limit)
                .get()
                .await()
            Result.success(snapshot)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Fetch a range-filtered, paginated slice of the leaderboard.
     * Uses orderByChild + startAt + endAt + limitToLast for server-side
     * composite key filtering (e.g., "2026-03-12_00000000" to "2026-03-12_99999999").
     * This enables date+value filtering in a single RTDB query without downloading all data.
     */
    suspend fun getLeaderboardRange(
        orderBy: String,
        startAt: String,
        endAt: String,
        limit: Int
    ): Result<DataSnapshot> {
        return try {
            val snapshot = rootRef.child(FirebasePaths.LEADERBOARD)
                .orderByChild(orderBy)
                .startAt(startAt)
                .endAt(endAt)
                .limitToLast(limit)
                .get()
                .await()
            Result.success(snapshot)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Fetch a single leaderboard entry for the current user.
     */
    suspend fun getLeaderboardEntry(uid: String): Result<DataSnapshot> {
        return getValue("${FirebasePaths.LEADERBOARD}/$uid")
    }

    // ══════════════════════════════════════
    // Activity Logging
    // ══════════════════════════════════════

    suspend fun logActivity(uid: String, entry: Map<String, Any?>): Result<String> {
        return push(FirebasePaths.activityLogsPath(uid), entry)
    }

    suspend fun updateActivityStats(uid: String, date: String, stats: Map<String, Any?>): Result<Unit> {
        return updateChildren("${FirebasePaths.activityStatsPath(uid)}/$date", stats)
    }
}
