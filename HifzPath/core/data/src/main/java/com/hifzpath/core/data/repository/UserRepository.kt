package com.hifzpath.core.data.repository

import com.hifzpath.core.model.User
import com.hifzpath.core.model.UserFirebaseStats
import com.hifzpath.core.model.UserPreferences
import kotlinx.coroutines.flow.Flow

/**
 * Repository for user data, authentication, and preferences.
 * Sources: Firebase Auth, Firebase RTDB, DataStore.
 */
interface UserRepository {

    /** Observe current user (null if signed out). */
    fun observeCurrentUser(): Flow<User?>

    /** Get current user synchronously. */
    fun getCurrentUser(): User?

    /** Whether user is signed in. */
    val isSignedIn: Boolean

    /** Sign in anonymously. */
    suspend fun signInAnonymously(): Result<User>

    /** Sign in with Google (or link anonymous account). */
    suspend fun signInWithGoogle(activityContext: android.content.Context): Result<User>

    /** Sign in with email/password. */
    suspend fun signInWithEmail(email: String, password: String): Result<User>

    /** Create account with email/password. */
    suspend fun createAccount(email: String, password: String): Result<User>

    /** Sign out. */
    suspend fun signOut()

    /** Send password reset email. */
    suspend fun sendPasswordReset(email: String): Result<Unit>

    /** Get user Firebase stats. */
    suspend fun getUserStats(): UserFirebaseStats?

    /** Update user Firebase stats. */
    suspend fun updateUserStats(stats: UserFirebaseStats)

    /** Observe user preferences. */
    fun observePreferences(): Flow<UserPreferences>

    /** Update user preferences. */
    suspend fun updatePreferences(transform: (UserPreferences) -> UserPreferences)

    /** Get current preferences synchronously. */
    suspend fun getPreferences(): UserPreferences

    /** Update public profile on Firebase. */
    suspend fun updatePublicProfile()

    /** Update the user's leaderboard display name and country code. */
    suspend fun updateLeaderboardProfile(displayName: String, countryCode: String?): Result<Unit>
}
