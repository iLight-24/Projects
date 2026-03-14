package com.hifzpath.app.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hifzpath.core.data.repository.UserRepository
import com.hifzpath.core.model.User
import com.hifzpath.core.model.UserFirebaseStats
import com.hifzpath.core.model.UserPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NavDrawerViewModel @Inject constructor(
    private val userRepository: UserRepository
) : ViewModel() {

    val user: StateFlow<User?> = userRepository.observeCurrentUser()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), userRepository.getCurrentUser())

    private val _stats = MutableStateFlow<UserFirebaseStats?>(null)
    val stats: StateFlow<UserFirebaseStats?> = _stats

    /** Last recited position from user preferences — used by Mushaf "continue" button. */
    val lastRecitedPrefs: StateFlow<UserPreferences> = userRepository.observePreferences()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    init {
        viewModelScope.launch {
            userRepository.observeCurrentUser().collect { u ->
                _stats.value = if (u != null && !u.isAnonymous) {
                    userRepository.getUserStats()
                } else {
                    null
                }
            }
        }
    }
}
