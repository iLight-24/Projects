package com.hifzpath.feature.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hifzpath.core.data.repository.UserRepository
import com.hifzpath.core.data.repository.impl.PreferencesDataSource
import com.hifzpath.gamification.TopBarStateProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val autoTransition: Boolean = true,
    val alwaysOnMic: Boolean = true,
    val revealOnInterim: Boolean = true,
    val darkMode: Boolean = false,
    val language: String = "en",
    val isSignedIn: Boolean = false,
    val isAnonymous: Boolean = true,
    val userEmail: String = "",
    val userName: String = "",
    val userPhotoUrl: String? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferences: PreferencesDataSource,
    private val userRepository: UserRepository,
    val topBarStateProvider: TopBarStateProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        topBarStateProvider.initialize()
        viewModelScope.launch {
            combine(
                preferences.preferences,
                userRepository.observeCurrentUser()
            ) { prefs, user ->
                SettingsUiState(
                    autoTransition = prefs.autoTransition,
                    alwaysOnMic = prefs.alwaysOnMic,
                    revealOnInterim = prefs.revealOnInterim,
                    darkMode = prefs.darkMode,
                    language = prefs.language,
                    isSignedIn = user != null,
                    isAnonymous = user?.isAnonymous ?: true,
                    userEmail = user?.email ?: "",
                    userName = user?.displayName ?: "",
                    userPhotoUrl = user?.photoUrl
                )
            }.collect { _uiState.value = it }
        }
    }

    fun updateAutoTransition(value: Boolean) {
        viewModelScope.launch {
            preferences.update { it.copy(autoTransition = value) }
        }
    }

    fun updateAlwaysOnMic(value: Boolean) {
        viewModelScope.launch {
            preferences.update { it.copy(alwaysOnMic = value) }
        }
    }

    fun updateRevealOnInterim(value: Boolean) {
        viewModelScope.launch {
            preferences.update { it.copy(revealOnInterim = value) }
        }
    }

    fun updateDarkMode(value: Boolean) {
        viewModelScope.launch {
            preferences.update { it.copy(darkMode = value) }
        }
    }

    fun updateLanguage(value: String) {
        viewModelScope.launch {
            preferences.update { it.copy(language = value) }
        }
    }

    fun signInAnonymously() {
        viewModelScope.launch {
            userRepository.signInAnonymously()
        }
    }

    fun signOut() {
        viewModelScope.launch {
            userRepository.signOut()
        }
    }

    fun signInWithGoogle(activityContext: Context) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = userRepository.signInWithGoogle(activityContext)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = result.exceptionOrNull()?.message
                )
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
