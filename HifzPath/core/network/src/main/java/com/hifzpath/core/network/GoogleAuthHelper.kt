package com.hifzpath.core.network

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Helper for Google Sign-In using the modern Credential Manager API.
 * Uses GetSignInWithGoogleOption which shows the Google sign-in bottom sheet.
 */
@Singleton
class GoogleAuthHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val TAG = "GoogleAuthHelper"
        // Web Client ID from Firebase Console → Authentication → Google provider
        const val WEB_CLIENT_ID = "25685471403-kv8cqf742u0h9ekr38j04l6107b34tgi.apps.googleusercontent.com"
    }

    /**
     * Launch Google Sign-In and return the Google ID token.
     * Must be called with an Activity context for the UI prompt.
     */
    suspend fun getGoogleIdToken(activityContext: Context): Result<String> {
        return try {
            val credentialManager = CredentialManager.create(activityContext)

            val signInOption = GetSignInWithGoogleOption.Builder(WEB_CLIENT_ID)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()

            Log.d(TAG, "Requesting Google credential with client ID: ${WEB_CLIENT_ID.take(20)}...")
            val result = credentialManager.getCredential(activityContext, request)
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(result.credential.data)
            val idToken = googleIdTokenCredential.idToken

            Log.d(TAG, "Successfully obtained Google ID token")
            Result.success(idToken)
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Sign-in cancelled by user")
            Result.failure(Exception("Sign-in cancelled"))
        } catch (e: NoCredentialException) {
            Log.e(TAG, "No credential available. Check: 1) SHA-1 fingerprint added to Firebase Console, 2) Google sign-in enabled in Firebase Auth, 3) google-services.json re-downloaded", e)
            Result.failure(Exception("No Google accounts available. Please check Firebase setup."))
        } catch (e: Exception) {
            Log.e(TAG, "Google sign-in failed", e)
            Result.failure(e)
        }
    }
}
