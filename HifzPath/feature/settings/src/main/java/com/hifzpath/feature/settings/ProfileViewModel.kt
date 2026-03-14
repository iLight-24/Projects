package com.hifzpath.feature.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hifzpath.core.data.repository.UserRepository
import com.hifzpath.core.model.PointsResult
import com.hifzpath.core.model.UserFirebaseStats
import com.hifzpath.gamification.TopBarStateProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val isAnonymous: Boolean = true,
    val isSignedIn: Boolean = false,
    val totalPoints: Int = 0,
    val level: Int = 1,
    val levelProgress: Float = 0f,
    val levelProgressPercent: Int = 0,
    val totalAyahsCompleted: Int = 0,
    val totalWordsRecited: Int = 0,
    val totalSessionTimeMs: Long = 0L,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val joinDate: Long = 0L,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val showEditDialog: Boolean = false,
    val editDisplayName: String = "",
    val editCountryCode: String = "",
    val isSavingProfile: Boolean = false
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val userRepository: UserRepository,
    val topBarStateProvider: TopBarStateProvider
) : ViewModel() {

    private val _stats = MutableStateFlow<UserFirebaseStats?>(null)
    private val _isLoading = MutableStateFlow(true)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _showEditDialog = MutableStateFlow(false)
    private val _editDisplayName = MutableStateFlow("")
    private val _editCountryCode = MutableStateFlow("")
    private val _isSavingProfile = MutableStateFlow(false)

    val uiState: StateFlow<ProfileUiState> = combine(
        userRepository.observeCurrentUser(),
        _stats,
        _isLoading,
        _errorMessage,
        combine(_showEditDialog, _editDisplayName, _editCountryCode, _isSavingProfile) { show, name, code, saving ->
            EditProfileState(show, name, code, saving)
        }
    ) { user, stats, loading, error, edit ->
        val totalPoints = stats?.totalPoints ?: 0
        ProfileUiState(
            displayName = user?.displayName ?: "",
            email = user?.email ?: "",
            photoUrl = user?.photoUrl,
            isAnonymous = user?.isAnonymous ?: true,
            isSignedIn = user != null,
            totalPoints = totalPoints,
            level = PointsResult.levelFromPoints(totalPoints),
            levelProgress = PointsResult.levelProgress(totalPoints),
            levelProgressPercent = (PointsResult.levelProgress(totalPoints) * 100).toInt(),
            totalAyahsCompleted = stats?.totalAyahsCompleted ?: 0,
            totalWordsRecited = stats?.totalWordsRecited ?: 0,
            totalSessionTimeMs = stats?.totalSessionTime ?: 0L,
            currentStreak = stats?.currentStreak ?: 0,
            longestStreak = stats?.longestStreak ?: 0,
            joinDate = stats?.joinDate ?: user?.createdAt ?: 0L,
            isLoading = loading,
            errorMessage = error,
            showEditDialog = edit.show,
            editDisplayName = edit.name,
            editCountryCode = edit.code,
            isSavingProfile = edit.saving
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ProfileUiState())

    init {
        topBarStateProvider.initialize()
        loadStats()
    }

    private fun loadStats() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                _stats.value = userRepository.getUserStats()
            } catch (e: Exception) {
                _errorMessage.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun signInWithGoogle(context: Context) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val result = userRepository.signInWithGoogle(context)
            result.onFailure { _errorMessage.value = it.message }
            result.onSuccess { loadStats() }
            _isLoading.value = false
        }
    }

    fun signOut() {
        viewModelScope.launch {
            userRepository.signOut()
            _stats.value = null
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun openEditProfile() {
        val current = uiState.value
        _editDisplayName.value = current.displayName
        _editCountryCode.value = current.editCountryCode
        _showEditDialog.value = true
    }

    fun dismissEditProfile() {
        _showEditDialog.value = false
    }

    fun onEditDisplayNameChange(name: String) {
        _editDisplayName.value = name
    }

    fun onEditCountryCodeChange(code: String) {
        _editCountryCode.value = code.take(2).uppercase()
    }

    fun saveProfile() {
        val name = _editDisplayName.value.trim()
        if (name.isBlank()) return
        viewModelScope.launch {
            _isSavingProfile.value = true
            val code = _editCountryCode.value.ifBlank { null }
            val result = userRepository.updateLeaderboardProfile(name, code)
            result.onFailure { _errorMessage.value = it.message }
            _isSavingProfile.value = false
            _showEditDialog.value = false
        }
    }
}

private data class EditProfileState(
    val show: Boolean,
    val name: String,
    val code: String,
    val saving: Boolean
)
