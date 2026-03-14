package com.hifzpath.core.data.repository.impl

import android.content.Context
import android.util.Log
import com.google.firebase.auth.FirebaseUser
import com.hifzpath.core.data.repository.UserRepository
import com.hifzpath.core.database.dao.ActivityDao
import com.hifzpath.core.database.dao.ProgressDao
import com.hifzpath.core.model.QuizAggregateStats
import com.hifzpath.core.model.User
import com.hifzpath.core.model.UserFirebaseStats
import com.hifzpath.core.model.UserPreferences
import com.hifzpath.core.network.FirebaseAuthService
import com.hifzpath.core.network.FirebaseDbService
import com.hifzpath.core.network.FirebasePaths
import com.hifzpath.core.network.GoogleAuthHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserRepositoryImpl @Inject constructor(
    private val authService: FirebaseAuthService,
    private val firebaseDb: FirebaseDbService,
    private val preferencesDataSource: PreferencesDataSource,
    private val googleAuthHelper: GoogleAuthHelper,
    private val progressDao: ProgressDao,
    private val activityDao: ActivityDao
) : UserRepository {

    override fun observeCurrentUser(): Flow<User?> {
        return authService.observeAuthState().map { firebaseUser ->
            firebaseUser?.toUser()
        }
    }

    override fun getCurrentUser(): User? {
        return authService.currentUser?.toUser()
    }

    override val isSignedIn: Boolean
        get() = authService.isSignedIn

    override suspend fun signInAnonymously(): Result<User> {
        return authService.signInAnonymously().map { it.toUser() }
    }

    override suspend fun signInWithGoogle(activityContext: Context): Result<User> {
        return try {
            val tokenResult = googleAuthHelper.getGoogleIdToken(activityContext)
            val idToken = tokenResult.getOrElse { return Result.failure(it) }

            // If user is currently anonymous, try to link first (preserves data)
            val result = if (authService.currentUser?.isAnonymous == true) {
                val linkResult = authService.linkWithGoogleCredential(idToken)
                if (linkResult.isSuccess) {
                    linkResult
                } else {
                    // Link failed (e.g., Google account already used) — sign in directly
                    Log.w("UserRepository", "Link failed, falling back to signIn", linkResult.exceptionOrNull())
                    authService.signInWithGoogleCredential(idToken)
                }
            } else {
                authService.signInWithGoogleCredential(idToken)
            }

            result.map { firebaseUser ->
                firebaseUser.toUser().also {
                    // Update public profile with Google display name/photo
                    updatePublicProfile()
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun signInWithEmail(email: String, password: String): Result<User> {
        return authService.signInWithEmail(email, password).map { it.toUser() }
    }

    override suspend fun createAccount(email: String, password: String): Result<User> {
        return authService.createAccount(email, password).map { it.toUser() }
    }

    override suspend fun signOut() {
        authService.signOut()
        // Clear all user-specific local data so the next user starts fresh
        progressDao.deleteAllAyahProgress()
        progressDao.deleteAllSurahProgress()
        activityDao.deleteAllDailyActivity()
        activityDao.deleteAllActivityLog()
        activityDao.deleteAllQuizHistory()
        preferencesDataSource.clearUserSpecificPreferences()
    }

    override suspend fun sendPasswordReset(email: String): Result<Unit> {
        return authService.sendPasswordResetEmail(email)
    }

    override suspend fun getUserStats(): UserFirebaseStats? {
        val uid = authService.uid ?: return null
        val result = firebaseDb.getUserStats(uid)
        return result.getOrNull()?.let { snapshot ->
            if (!snapshot.exists()) return null
            UserFirebaseStats(
                totalPoints = snapshot.child("totalPoints").getValue(Int::class.java) ?: 0,
                level = snapshot.child("level").getValue(Int::class.java) ?: 1,
                totalAyahsCompleted = snapshot.child("totalAyahsCompleted").getValue(Int::class.java) ?: 0,
                totalWordsRecited = snapshot.child("totalWordsRecited").getValue(Int::class.java) ?: 0,
                totalCorrectWords = snapshot.child("totalCorrectWords").getValue(Int::class.java) ?: 0,
                totalWrongWords = snapshot.child("totalWrongWords").getValue(Int::class.java) ?: 0,
                totalSessionTime = snapshot.child("totalSessionTime").getValue(Long::class.java) ?: 0L,
                currentStreak = snapshot.child("currentStreak").getValue(Int::class.java) ?: 0,
                longestStreak = snapshot.child("longestStreak").getValue(Int::class.java) ?: 0,
                lastActiveDate = snapshot.child("lastActiveDate").getValue(String::class.java),
                khatmCount = snapshot.child("khatmCount").getValue(Int::class.java) ?: 0,
                joinDate = snapshot.child("joinDate").getValue(Long::class.java) ?: 0L
            )
        }
    }

    override suspend fun updateUserStats(stats: UserFirebaseStats) {
        val uid = authService.uid ?: return
        firebaseDb.updateUserStats(uid, mapOf(
            "totalPoints" to stats.totalPoints,
            "level" to stats.level,
            "totalAyahsCompleted" to stats.totalAyahsCompleted,
            "totalWordsRecited" to stats.totalWordsRecited,
            "totalCorrectWords" to stats.totalCorrectWords,
            "totalWrongWords" to stats.totalWrongWords,
            "totalSessionTime" to stats.totalSessionTime,
            "currentStreak" to stats.currentStreak,
            "longestStreak" to stats.longestStreak,
            "lastActiveDate" to stats.lastActiveDate,
            "khatmCount" to stats.khatmCount,
            "joinDate" to stats.joinDate
        ))
    }

    override fun observePreferences(): Flow<UserPreferences> {
        return preferencesDataSource.preferences
    }

    override suspend fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
        preferencesDataSource.update(transform)
    }

    override suspend fun getPreferences(): UserPreferences {
        return preferencesDataSource.getPreferences()
    }

    override suspend fun updatePublicProfile() {
        val user = authService.currentUser ?: return
        val uid = user.uid
        val stats = getUserStats() ?: return

        // Uses updateChildren (merge) — preserves fields not included here.
        val updates = mutableMapOf<String, Any?>(
            "displayName" to (user.displayName ?: "Anonymous"),
            "totalPoints" to stats.totalPoints,
            "totalAyahs" to stats.totalAyahsCompleted,
            "level" to stats.level,
            "currentStreak" to stats.currentStreak,
            "lastUpdated" to System.currentTimeMillis()
        )
        user.photoUrl?.toString()?.let { updates["photoUrl"] = it }
        firebaseDb.updateLeaderboardEntry(uid, updates)
    }

    override suspend fun updateLeaderboardProfile(
        displayName: String,
        countryCode: String?
    ): Result<Unit> {
        val uid = authService.uid ?: return Result.failure(Exception("Not signed in"))
        val updates = mutableMapOf<String, Any?>(
            "displayName" to displayName,
            "lastUpdated" to System.currentTimeMillis()
        )
        if (countryCode != null) {
            updates["countryCode"] = countryCode
        }
        return firebaseDb.updateLeaderboardEntry(uid, updates)
    }

    // ── Mappers ──

    private fun FirebaseUser.toUser() = User(
        uid = uid,
        email = email,
        displayName = displayName,
        photoUrl = photoUrl?.toString(),
        isAnonymous = isAnonymous,
        isEmailVerified = isEmailVerified,
        createdAt = metadata?.creationTimestamp ?: 0L,
        lastSignInAt = metadata?.lastSignInTimestamp ?: 0L
    )
}
