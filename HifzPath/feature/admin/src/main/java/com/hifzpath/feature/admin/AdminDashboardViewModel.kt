package com.hifzpath.feature.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hifzpath.core.network.FirebaseAuthService
import com.hifzpath.feature.admin.data.model.*
import com.hifzpath.feature.admin.data.repository.AdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

// ═══════════════════════════════════════
// UI State
// ═══════════════════════════════════════

data class AdminUiState(
    val isAuthorized: Boolean = false,
    val isLoading: Boolean = true,
    val selectedTab: AdminTab = AdminTab.OVERVIEW,
    val error: String? = null
)

data class OverviewState(
    val globalStats: AdminGlobalStats = AdminGlobalStats(),
    val topUsersThisWeek: List<AdminUserSummary> = emptyList(),
    val isLoading: Boolean = true
)

data class UsersState(
    val users: List<AdminUserSummary> = emptyList(),
    val searchQuery: String = "",
    val sortBy: String = "stats/totalPoints",
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val selectedUserProfile: AdminUserProfile? = null,
    val isProfileLoading: Boolean = false
)

data class LiveFeedState(
    val events: List<AdminLiveEvent> = emptyList(),
    val isPaused: Boolean = false,
    val isLoading: Boolean = true
)

data class AlertsState(
    val securityAlerts: List<AdminSecurityAlert> = emptyList(),
    val highPriorityAlerts: List<AdminSecurityAlert> = emptyList(),
    val bugReports: List<AdminBugReport> = emptyList(),
    val selectedSubTab: AlertSubTab = AlertSubTab.SECURITY,
    val isLoading: Boolean = true,
    val actionInProgress: String? = null // Alert ID of in-progress action
)

enum class AdminTab(val label: String) {
    OVERVIEW("Overview"),
    USERS("Users"),
    LIVE_FEED("Live Feed"),
    ALERTS("Alerts")
}

enum class AlertSubTab(val label: String) {
    SECURITY("Security"),
    BUG_REPORTS("Bug Reports")
}

// ═══════════════════════════════════════
// ViewModel
// ═══════════════════════════════════════

@HiltViewModel
class AdminDashboardViewModel @Inject constructor(
    private val adminRepository: AdminRepository,
    private val authService: FirebaseAuthService
) : ViewModel() {

    companion object {
        private const val ADMIN_UID = "4O3vxnEhtcOeqQsXbbpzAfrl0W22"
        private const val USERS_PAGE_SIZE = 50
    }

    private val _uiState = MutableStateFlow(AdminUiState())
    val uiState: StateFlow<AdminUiState> = _uiState.asStateFlow()

    private val _overviewState = MutableStateFlow(OverviewState())
    val overviewState: StateFlow<OverviewState> = _overviewState.asStateFlow()

    private val _usersState = MutableStateFlow(UsersState())
    val usersState: StateFlow<UsersState> = _usersState.asStateFlow()

    private val _liveFeedState = MutableStateFlow(LiveFeedState())
    val liveFeedState: StateFlow<LiveFeedState> = _liveFeedState.asStateFlow()

    private val _alertsState = MutableStateFlow(AlertsState())
    val alertsState: StateFlow<AlertsState> = _alertsState.asStateFlow()

    // Keep a reference to pause/resume the feed
    private var liveFeedJob: kotlinx.coroutines.Job? = null

    init {
        checkAuthorization()
    }

    // ═══════════════════════════════════════
    // Authorization
    // ═══════════════════════════════════════

    private fun checkAuthorization() {
        val currentUid = authService.uid
        val isAdmin = currentUid == ADMIN_UID
        _uiState.update { it.copy(isAuthorized = isAdmin, isLoading = false) }

        if (isAdmin) {
            loadOverview()
            loadUsers()
            startLiveFeed()
            loadAlerts()
        }
    }

    // ═══════════════════════════════════════
    // Tab Selection
    // ═══════════════════════════════════════

    fun selectTab(tab: AdminTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    // ═══════════════════════════════════════
    // Overview Tab
    // ═══════════════════════════════════════

    private fun loadOverview() {
        viewModelScope.launch {
            adminRepository.observeGlobalStats()
                .catch { e ->
                    _uiState.update { it.copy(error = "Failed to load stats: ${e.message}") }
                }
                .collect { stats ->
                    _overviewState.update { it.copy(globalStats = stats, isLoading = false) }
                }
        }

        viewModelScope.launch {
            adminRepository.getTopUsersThisWeek(10)
                .onSuccess { users ->
                    _overviewState.update { it.copy(topUsersThisWeek = users) }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(error = "Failed to load top users: ${e.message}") }
                }
        }
    }

    // ═══════════════════════════════════════
    // Users Tab
    // ═══════════════════════════════════════

    private fun loadUsers() {
        viewModelScope.launch {
            _usersState.update { it.copy(isLoading = true) }
            adminRepository.getUsers(
                orderBy = _usersState.value.sortBy,
                limit = USERS_PAGE_SIZE
            ).onSuccess { users ->
                _usersState.update {
                    it.copy(
                        users = users,
                        isLoading = false,
                        hasMore = users.size >= USERS_PAGE_SIZE
                    )
                }
            }.onFailure { e ->
                _usersState.update { it.copy(isLoading = false) }
                _uiState.update { it.copy(error = "Failed to load users: ${e.message}") }
            }
        }
    }

    fun loadMoreUsers() {
        val current = _usersState.value
        if (current.isLoadingMore || !current.hasMore) return

        viewModelScope.launch {
            _usersState.update { it.copy(isLoadingMore = true) }
            val lastUser = current.users.lastOrNull()
            adminRepository.getUsers(
                orderBy = current.sortBy,
                limit = USERS_PAGE_SIZE,
                startAfterValue = lastUser?.totalPoints
            ).onSuccess { newUsers ->
                _usersState.update {
                    it.copy(
                        users = it.users + newUsers,
                        isLoadingMore = false,
                        hasMore = newUsers.size >= USERS_PAGE_SIZE
                    )
                }
            }.onFailure {
                _usersState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _usersState.update { it.copy(searchQuery = query) }
    }

    fun updateSortBy(sortBy: String) {
        _usersState.update { it.copy(sortBy = sortBy) }
        loadUsers()
    }

    fun loadUserProfile(uid: String) {
        viewModelScope.launch {
            _usersState.update { it.copy(isProfileLoading = true) }
            adminRepository.getUserProfile(uid)
                .onSuccess { profile ->
                    _usersState.update {
                        it.copy(selectedUserProfile = profile, isProfileLoading = false)
                    }
                }
                .onFailure {
                    _usersState.update { it.copy(isProfileLoading = false) }
                }
        }
    }

    fun clearUserProfile() {
        _usersState.update { it.copy(selectedUserProfile = null) }
    }

    /** Returns users filtered by search query (local filtering). */
    fun getFilteredUsers(): List<AdminUserSummary> {
        val state = _usersState.value
        return if (state.searchQuery.isBlank()) {
            state.users
        } else {
            state.users.filter {
                it.displayName.contains(state.searchQuery, ignoreCase = true) ||
                    it.uid.contains(state.searchQuery, ignoreCase = true)
            }
        }
    }

    // ═══════════════════════════════════════
    // Live Feed Tab
    // ═══════════════════════════════════════

    private fun startLiveFeed() {
        liveFeedJob?.cancel()
        liveFeedJob = viewModelScope.launch {
            adminRepository.observeRecentActivity(200)
                .catch { e ->
                    _uiState.update { it.copy(error = "Live feed error: ${e.message}") }
                }
                .collect { events ->
                    if (!_liveFeedState.value.isPaused) {
                        _liveFeedState.update {
                            it.copy(events = events, isLoading = false)
                        }
                    }
                }
        }
    }

    fun togglePauseLiveFeed() {
        _liveFeedState.update { it.copy(isPaused = !it.isPaused) }
    }

    // ═══════════════════════════════════════
    // Alerts Tab
    // ═══════════════════════════════════════

    private fun loadAlerts() {
        viewModelScope.launch {
            _alertsState.update { it.copy(isLoading = true) }

            val securityResult = adminRepository.getSecurityAlerts(100)
            val highPriorityResult = adminRepository.getHighPriorityAlerts(50)
            val bugReportsResult = adminRepository.getBugReports(50)

            _alertsState.update {
                it.copy(
                    securityAlerts = securityResult.getOrDefault(emptyList()),
                    highPriorityAlerts = highPriorityResult.getOrDefault(emptyList()),
                    bugReports = bugReportsResult.getOrDefault(emptyList()),
                    isLoading = false
                )
            }
        }
    }

    fun selectAlertSubTab(subTab: AlertSubTab) {
        _alertsState.update { it.copy(selectedSubTab = subTab) }
    }

    fun markAlertReviewed(alertId: String) {
        viewModelScope.launch {
            _alertsState.update { it.copy(actionInProgress = alertId) }
            adminRepository.markAlertReviewed(alertId)
                .onSuccess {
                    _alertsState.update { state ->
                        state.copy(
                            securityAlerts = state.securityAlerts.map {
                                if (it.id == alertId) it.copy(reviewed = true) else it
                            },
                            actionInProgress = null
                        )
                    }
                }
                .onFailure {
                    _alertsState.update { it.copy(actionInProgress = null) }
                    _uiState.update { it.copy(error = "Failed to mark reviewed") }
                }
        }
    }

    fun resetUserPoints(uid: String) {
        viewModelScope.launch {
            _alertsState.update { it.copy(actionInProgress = uid) }
            adminRepository.resetUserPoints(uid)
                .onSuccess {
                    _alertsState.update { it.copy(actionInProgress = null) }
                    // Refresh users list
                    loadUsers()
                }
                .onFailure {
                    _alertsState.update { it.copy(actionInProgress = null) }
                    _uiState.update { it.copy(error = "Failed to reset points: ${it.error}") }
                }
        }
    }

    fun refreshAlerts() {
        loadAlerts()
    }

    fun dismissError() {
        _uiState.update { it.copy(error = null) }
    }
}
