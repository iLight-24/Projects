package com.hifzpath.feature.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hifzpath.feature.admin.ui.*
import kotlinx.coroutines.launch

private val tabIcons: Map<AdminTab, ImageVector> = mapOf(
    AdminTab.OVERVIEW to Icons.Default.Dashboard,
    AdminTab.USERS to Icons.Default.People,
    AdminTab.LIVE_FEED to Icons.Default.RssFeed,
    AdminTab.ALERTS to Icons.Default.Security
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    onMenuClick: () -> Unit,
    viewModel: AdminDashboardViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val overviewState by viewModel.overviewState.collectAsStateWithLifecycle()
    val usersState by viewModel.usersState.collectAsStateWithLifecycle()
    val liveFeedState by viewModel.liveFeedState.collectAsStateWithLifecycle()
    val alertsState by viewModel.alertsState.collectAsStateWithLifecycle()

    // Access denied screen
    if (!uiState.isLoading && !uiState.isAuthorized) {
        AccessDeniedScreen(onMenuClick)
        return
    }

    // Loading screen
    if (uiState.isLoading) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    val pagerState = rememberPagerState(
        initialPage = AdminTab.entries.indexOf(uiState.selectedTab),
        pageCount = { AdminTab.entries.size }
    )
    val scope = rememberCoroutineScope()

    // Sync tab selection with pager
    LaunchedEffect(pagerState.currentPage) {
        viewModel.selectTab(AdminTab.entries[pagerState.currentPage])
    }

    // Error snackbar
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.error) {
        uiState.error?.let { error ->
            snackbarHostState.showSnackbar(error)
            viewModel.dismissError()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Admin Dashboard",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "HifzPath Control Center",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onMenuClick) {
                        Icon(Icons.Default.Menu, contentDescription = "Menu")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(modifier = Modifier
            .fillMaxSize()
            .padding(padding)
        ) {
            // Tab row
            ScrollableTabRow(
                selectedTabIndex = pagerState.currentPage,
                edgePadding = 16.dp
            ) {
                AdminTab.entries.forEachIndexed { index, tab ->
                    Tab(
                        selected = pagerState.currentPage == index,
                        onClick = {
                            scope.launch { pagerState.animateScrollToPage(index) }
                        },
                        text = { Text(tab.label) },
                        icon = {
                            tabIcons[tab]?.let {
                                Icon(it, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    )
                }
            }

            // Pager content
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                when (AdminTab.entries[page]) {
                    AdminTab.OVERVIEW -> OverviewTab(
                        state = overviewState,
                        onUserClick = { uid -> viewModel.loadUserProfile(uid) }
                    )
                    AdminTab.USERS -> UsersTab(
                        state = usersState,
                        filteredUsers = viewModel.getFilteredUsers(),
                        onSearchQueryChange = viewModel::updateSearchQuery,
                        onSortChange = viewModel::updateSortBy,
                        onUserClick = viewModel::loadUserProfile,
                        onLoadMore = viewModel::loadMoreUsers,
                        onDismissProfile = viewModel::clearUserProfile,
                        onResetPoints = viewModel::resetUserPoints
                    )
                    AdminTab.LIVE_FEED -> LiveFeedTab(
                        state = liveFeedState,
                        onTogglePause = viewModel::togglePauseLiveFeed
                    )
                    AdminTab.ALERTS -> AlertsTab(
                        state = alertsState,
                        onSubTabChange = viewModel::selectAlertSubTab,
                        onMarkReviewed = viewModel::markAlertReviewed,
                        onResetPoints = viewModel::resetUserPoints,
                        onRefresh = viewModel::refreshAlerts
                    )
                }
            }
        }
    }
}

@Composable
private fun AccessDeniedScreen(onMenuClick: () -> Unit) {
    Scaffold(
        topBar = {
            @OptIn(ExperimentalMaterial3Api::class)
            TopAppBar(
                title = { Text("Access Denied") },
                navigationIcon = {
                    IconButton(onClick = onMenuClick) {
                        Icon(Icons.Default.Menu, contentDescription = "Menu")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Default.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Access Denied",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "You do not have permission to access the admin dashboard.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
