package com.hifzpath.app.navigation

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.navArgument
import com.hifzpath.app.R
import com.hifzpath.core.ui.theme.*
import com.hifzpath.feature.azkar.AzkarScreen
import com.hifzpath.feature.home.HomeScreen
import com.hifzpath.feature.progress.ProgressScreen
import com.hifzpath.feature.progress.SurahDetailScreen
import com.hifzpath.feature.quiz.QuizScreen
import com.hifzpath.feature.recitation.RecitationScreen
import com.hifzpath.feature.leaderboard.LeaderboardScreen
import com.hifzpath.feature.mushaf.MushafScreen
import com.hifzpath.feature.notifications.NotificationsScreen
import com.hifzpath.feature.settings.ProfileScreen
import com.hifzpath.feature.settings.SettingsScreen
import com.hifzpath.feature.admin.AdminDashboardScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hifzpath.core.model.User
import com.hifzpath.core.model.UserFirebaseStats
import kotlinx.coroutines.launch

/**
 * Top-level navigation routes.
 */
object Routes {
    const val HOME = "home"
    const val RECITATION = "recitation"
    const val RECITATION_WITH_ARGS = "recitation/{surah}/{ayah}"
    const val RECITATION_HIDE_MODE = "recitation/{surah}/{ayah}/hide"
    const val PROGRESS = "progress"
    const val SURAH_DETAIL = "progress/surah/{surahNumber}"
    const val QUIZ = "quiz"
    const val AZKAR = "azkar"
    const val SETTINGS = "settings"
    const val ONBOARDING = "onboarding"
    const val MUSHAF = "mushaf"
    const val MUSHAF_SURAH_AYAH = "mushaf/surah/{surahNumber}/ayah/{ayahNumber}"
    const val MUSHAF_SURAH_AYAH_HIDE = "mushaf/surah/{surahNumber}/ayah/{ayahNumber}/hide"
    const val LEADERBOARD = "leaderboard"
    const val MULTIPLAYER = "multiplayer"
    const val PROFILE = "profile"
    const val NOTIFICATIONS = "notifications"
    const val ADMIN = "admin"
}

/**
 * Navigation graph routes for multi-screen bottom bar sections.
 * Enables proper multiple back stack support — each section's state
 * is saved/restored independently, preventing cross-section contamination.
 */
object GraphRoutes {
    const val HOME_GRAPH = "home_graph"
    const val PROGRESS_GRAPH = "progress_graph"
}

/**
 * Bottom navigation bar items — the 5 primary destinations.
 */
enum class BottomNavItem(
    val route: String,
    val icon: ImageVector,
    @StringRes val labelRes: Int
) {
    HOME(GraphRoutes.HOME_GRAPH, Icons.Default.Home, R.string.nav_home),
    PROGRESS(GraphRoutes.PROGRESS_GRAPH, Icons.Default.BarChart, R.string.nav_progress),
    MUSHAF(Routes.MUSHAF, Icons.Default.Mic, R.string.nav_mushaf),
    LEADERBOARD(Routes.LEADERBOARD, Icons.Default.EmojiEvents, R.string.nav_leaderboard),
    SETTINGS(Routes.SETTINGS, Icons.Default.Settings, R.string.nav_settings)
}

/**
 * Drawer menu items — for secondary destinations accessible via hamburger.
 */
enum class DrawerMenuItem(
    val route: String,
    val icon: ImageVector,
    @StringRes val labelRes: Int,
    val section: DrawerSection = DrawerSection.NAVIGATE
) {
    HOME(GraphRoutes.HOME_GRAPH, Icons.Default.Home, R.string.nav_home, DrawerSection.NAVIGATE),
    RECITATION(Routes.MUSHAF, Icons.Default.Mic, R.string.nav_recitation, DrawerSection.NAVIGATE),
    PROGRESS(GraphRoutes.PROGRESS_GRAPH, Icons.Default.BarChart, R.string.nav_progress, DrawerSection.NAVIGATE),
    LEADERBOARD(Routes.LEADERBOARD, Icons.Default.Leaderboard, R.string.nav_leaderboard, DrawerSection.FEATURES),
    QUIZ(Routes.QUIZ, Icons.Default.Quiz, R.string.nav_quiz, DrawerSection.FEATURES),
    AZKAR(Routes.AZKAR, Icons.Default.AutoStories, R.string.nav_azkar, DrawerSection.FEATURES),
    NOTIFICATIONS(Routes.NOTIFICATIONS, Icons.Default.Notifications, R.string.nav_notifications, DrawerSection.HELP),
    SETTINGS(Routes.SETTINGS, Icons.Default.Settings, R.string.nav_settings, DrawerSection.HELP)
}

/**
 * Sections for grouping drawer items.
 */
enum class DrawerSection(
    @StringRes val labelRes: Int,
    val tintColor: Color
) {
    NAVIGATE(R.string.drawer_section_navigate, Primary),
    FEATURES(R.string.drawer_section_features, Color(0xFF3B82F6)),
    HELP(R.string.drawer_section_help, Color(0xFFD97706))
}

/** Routes where we hide the bottom bar (e.g. recitation has its own bottom action bar). */
private val HIDE_BOTTOM_BAR_ROUTES = setOf(
    Routes.RECITATION,
    Routes.RECITATION_WITH_ARGS,
    Routes.RECITATION_HIDE_MODE,
    Routes.MUSHAF,
    "${Routes.MUSHAF}/{page}",
    Routes.MUSHAF_SURAH_AYAH,
    Routes.MUSHAF_SURAH_AYAH_HIDE,
    Routes.PROFILE
)

private const val ADMIN_UID = "4O3vxnEhtcOeqQsXbbpzAfrl0W22"

/**
 * Main navigation host with drawer + persistent bottom navigation bar.
 */
@Composable
fun HifzPathNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    navDrawerViewModel: NavDrawerViewModel = hiltViewModel()
) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val user by navDrawerViewModel.user.collectAsStateWithLifecycle()
    val stats by navDrawerViewModel.stats.collectAsStateWithLifecycle()
    val lastRecitedPrefs by navDrawerViewModel.lastRecitedPrefs.collectAsStateWithLifecycle()

    val showBottomBar = currentRoute !in HIDE_BOTTOM_BAR_ROUTES

    /** Helper: perform a tab-switch navigation (saves current section, switches to target). */
    fun navigateAsTabSwitch(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    /** Helper: check if a route is currently selected (hierarchy-aware for nested graphs). */
    fun isRouteSelected(route: String): Boolean {
        return navBackStackEntry?.destination?.hierarchy?.any { it.route == route } == true
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            HifzPathDrawer(
                navBackStackEntry = navBackStackEntry,
                user = user,
                stats = stats,
                onItemClick = { route ->
                    scope.launch { drawerState.close() }
                    if (isRouteSelected(route)) {
                        // Already in this section — pop to its root
                        navController.popBackStack(route, inclusive = false)
                    } else {
                        navigateAsTabSwitch(route)
                    }
                }
            )
        }
    ) {
        Scaffold(
            bottomBar = {
                if (showBottomBar) {
                    HifzPathBottomBar(
                        navBackStackEntry = navBackStackEntry,
                        onItemClick = { route ->
                            if (route == Routes.MUSHAF) {
                                // Center button: open Mushaf at the last recited ayah
                                val surah = lastRecitedPrefs.selectedSurah
                                val ayah = lastRecitedPrefs.startAyah
                                val mushafRoute = "mushaf/surah/$surah/ayah/$ayah"
                                navigateAsTabSwitch(mushafRoute)
                            } else if (isRouteSelected(route)) {
                                // Double-tap: pop to section root
                                navController.popBackStack(route, inclusive = false)
                            } else {
                                navigateAsTabSwitch(route)
                            }
                        }
                    )
                }
            }
        ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = GraphRoutes.HOME_GRAPH,
            modifier = modifier.padding(innerPadding)
        ) {

            // ═══════════════════════════════════════
            // Home Graph — contains Home screen
            // ═══════════════════════════════════════
            navigation(
                startDestination = Routes.HOME,
                route = GraphRoutes.HOME_GRAPH
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        onMenuClick = { scope.launch { drawerState.open() } },
                        onNavigate = { route ->
                            if (route.startsWith("mushaf/")) {
                                // Cross-section: tab-switch to Mushaf
                                navigateAsTabSwitch(route)
                            } else {
                                navController.navigate(route)
                            }
                        }
                    )
                }
            }

            // ═══════════════════════════════════════
            // Recitation — top-level (cross-section destination)
            // ═══════════════════════════════════════
            composable(Routes.RECITATION) {
                RecitationScreen(
                    surahNumber = null,
                    ayahNumber = null,
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onNavigate = { route -> navController.navigate(route) }
                )
            }
            composable(
                route = Routes.RECITATION_WITH_ARGS,
                arguments = listOf(
                    navArgument("surah") { type = NavType.IntType },
                    navArgument("ayah") { type = NavType.IntType }
                )
            ) { backStackEntry ->
                val surah = backStackEntry.arguments?.getInt("surah") ?: 1
                val ayah = backStackEntry.arguments?.getInt("ayah") ?: 1
                RecitationScreen(
                    surahNumber = surah,
                    ayahNumber = ayah,
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onNavigate = { route -> navController.navigate(route) }
                )
            }
            composable(
                route = Routes.RECITATION_HIDE_MODE,
                arguments = listOf(
                    navArgument("surah") { type = NavType.IntType },
                    navArgument("ayah") { type = NavType.IntType }
                )
            ) { backStackEntry ->
                val surah = backStackEntry.arguments?.getInt("surah") ?: 1
                val ayah = backStackEntry.arguments?.getInt("ayah") ?: 1
                RecitationScreen(
                    surahNumber = surah,
                    ayahNumber = ayah,
                    hideMode = true,
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onNavigate = { route -> navController.navigate(route) }
                )
            }

            // ═══════════════════════════════════════
            // Progress Graph — contains Progress + SurahDetail
            // ═══════════════════════════════════════
            navigation(
                startDestination = Routes.PROGRESS,
                route = GraphRoutes.PROGRESS_GRAPH
            ) {
                composable(Routes.PROGRESS) {
                    ProgressScreen(
                        onMenuClick = { scope.launch { drawerState.open() } },
                        onSurahClick = { surahNumber ->
                            navController.navigate("progress/surah/$surahNumber")
                        },
                        onNavigate = { route -> navController.navigate(route) }
                    )
                }

                composable(
                    route = Routes.SURAH_DETAIL,
                    arguments = listOf(
                        navArgument("surahNumber") { type = NavType.IntType }
                    )
                ) {
                    SurahDetailScreen(
                        onBackClick = { navController.popBackStack() },
                        onStartRecitation = { surahNumber, ayahNumber ->
                            // Navigate to Mushaf from within the Progress graph.
                            // No popUpTo — pressing back returns to SurahDetail.
                            navController.navigate("mushaf/surah/$surahNumber/ayah/$ayahNumber") {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToMushaf = { surahNumber, ayahNumber ->
                            navController.navigate("mushaf/surah/$surahNumber/ayah/$ayahNumber") {
                                launchSingleTop = true
                            }
                        },
                        onStartMemorizeReview = { surahNumber, ayahNumber ->
                            // Navigate to Mushaf with hide mode enabled for memorization review.
                            navController.navigate("mushaf/surah/$surahNumber/ayah/$ayahNumber/hide") {
                                launchSingleTop = true
                            }
                        }
                    )
                }
            }

            // ═══════════════════════════════════════
            // Top-level destinations (single-screen sections)
            // ═══════════════════════════════════════

            // ── Quiz ──
            composable(Routes.QUIZ) {
                QuizScreen(
                    onNavigate = { route -> navController.navigate(route) }
                )
            }

            // ── Azkar ──
            composable(Routes.AZKAR) {
                AzkarScreen(
                    onNavigate = { route -> navController.navigate(route) }
                )
            }

            // ── Settings ──
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onNavigate = { route -> navController.navigate(route) }
                )
            }

            // ── Notifications ──
            composable(Routes.NOTIFICATIONS) {
                NotificationsScreen(
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onNavigate = { route -> navController.navigate(route) }
                )
            }

            composable(Routes.PROFILE) {
                ProfileScreen(onBack = { navController.popBackStack() })
            }

            // ── Mushaf page view ──
            composable(Routes.MUSHAF) {
                MushafScreen(
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onNavigate = { route -> navController.navigate(route) }
                )
            }
            composable(
                route = "${Routes.MUSHAF}/{page}",
                arguments = listOf(navArgument("page") { type = NavType.IntType })
            ) {
                MushafScreen(
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onNavigate = { route -> navController.navigate(route) }
                )
            }
            composable(
                route = Routes.MUSHAF_SURAH_AYAH,
                arguments = listOf(
                    navArgument("surahNumber") { type = NavType.IntType },
                    navArgument("ayahNumber") { type = NavType.IntType }
                )
            ) {
                MushafScreen(
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onNavigate = { route -> navController.navigate(route) }
                )
            }
            composable(
                route = Routes.MUSHAF_SURAH_AYAH_HIDE,
                arguments = listOf(
                    navArgument("surahNumber") { type = NavType.IntType },
                    navArgument("ayahNumber") { type = NavType.IntType },
                    navArgument("hideMode") {
                        type = NavType.BoolType
                        defaultValue = true
                    }
                )
            ) {
                MushafScreen(
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onNavigate = { route -> navController.navigate(route) }
                )
            }
            composable(Routes.LEADERBOARD) {
                LeaderboardScreen(
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onNavigate = { route -> navController.navigate(route) }
                )
            }
            composable(Routes.ONBOARDING) {
                PlaceholderScreen("Onboarding")
            }

            // ═══════════════════════════════════════
            // Admin Dashboard — admin-only
            // ═══════════════════════════════════════
            composable(Routes.ADMIN) {
                AdminDashboardScreen(
                    onMenuClick = { scope.launch { drawerState.open() } }
                )
            }
        }
        }
    }
}

// ═══════════════════════════════════════════════
// Bottom Navigation Bar — Floating / Curved Design
// ═══════════════════════════════════════════════

@Composable
private fun HifzPathBottomBar(
    navBackStackEntry: NavBackStackEntry?,
    onItemClick: (String) -> Unit
) {
    val items = BottomNavItem.entries
    val centerIndex = items.size / 2 // Recitation (mic) is the center item

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        // ── Floating bar background ──
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = RoundedCornerShape(24.dp),
                    spotColor = Primary.copy(alpha = 0.15f),
                    ambientColor = Primary.copy(alpha = 0.08f)
                ),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
            tonalElevation = 0.dp
        ) {
            Column {
                // Top gradient border
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Primary.copy(alpha = 0.4f),
                                    Primary.copy(alpha = 0.6f),
                                    Primary.copy(alpha = 0.4f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Nav items row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { index, item ->
                        if (index == centerIndex) {
                            // Reserve space for the center FAB
                            Spacer(modifier = Modifier.width(72.dp))
                        } else {
                            val isSelected = navBackStackEntry?.destination?.hierarchy?.any {
                                it.route == item.route
                            } == true
                            val label = stringResource(item.labelRes)
                            val iconColor by animateColorAsState(
                                targetValue = if (isSelected) Primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                label = "nav_icon_color"
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onItemClick(item.route) }
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = label,
                                    tint = iconColor,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = label,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 9.sp,
                                        color = iconColor
                                    )
                                )
                                // Selected indicator dot
                                if (isSelected) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .background(Primary, CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ── Center FAB (Recitation / Mic) — overlaps the bar ──
        val centerItem = items[centerIndex]
        val isCenterSelected = navBackStackEntry?.destination?.hierarchy?.any {
            it.route == centerItem.route
        } == true
        val fabColor by animateColorAsState(
            targetValue = if (isCenterSelected) Primary else PrimaryLight,
            label = "fab_color"
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-14).dp)
                .size(62.dp)
                .shadow(
                    elevation = if (isCenterSelected) 12.dp else 8.dp,
                    shape = CircleShape,
                    spotColor = Primary,
                    ambientColor = Primary
                )
                .clip(CircleShape)
                .background(
                    brush = Brush.linearGradient(
                        listOf(PrimaryLight, Primary)
                    )
                )
                .border(
                    width = 3.dp,
                    color = MaterialTheme.colorScheme.surface,
                    shape = CircleShape
                )
                .clickable { onItemClick(centerItem.route) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = centerItem.icon,
                contentDescription = stringResource(centerItem.labelRes),
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

/**
 * Styled navigation drawer with grouped sections, user info, and branding footer.
 */
@Composable
private fun HifzPathDrawer(
    navBackStackEntry: NavBackStackEntry?,
    user: User?,
    stats: UserFirebaseStats?,
    onItemClick: (String) -> Unit
) {
    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.fillMaxHeight()
        ) {
            // ── Gradient header ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(PrimaryDark, Primary, Accent)
                        )
                    )
            ) {
                // Gold accent top bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Secondary.copy(alpha = 0.5f),
                                    Secondary.copy(alpha = 0.8f),
                                    Secondary.copy(alpha = 0.5f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier.padding(
                        start = 20.dp, end = 20.dp,
                        top = 40.dp, bottom = 20.dp
                    )
                ) {
                    // Moon icon + title row
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "\uD83C\uDF19", // 🌙
                            fontSize = 22.sp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = OnPrimary,
                                    letterSpacing = 0.5.sp
                                )
                            )
                            Text(
                                text = stringResource(R.string.drawer_tagline),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = OnPrimary.copy(alpha = 0.7f),
                                    letterSpacing = 1.sp,
                                    fontWeight = FontWeight.Normal
                                )
                            )
                        }
                    }
                }
            }

            // ── User info strip ──
            DrawerUserInfo(
                user = user,
                stats = stats,
                onSignInClick = { onItemClick(Routes.PROFILE) }
            )

            // ── Grouped menu items (scrollable) ──
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                DrawerSection.entries.forEach { section ->
                    val sectionItems = DrawerMenuItem.entries.filter { it.section == section }
                    if (sectionItems.isNotEmpty()) {
                        DrawerSectionGroup(
                            section = section,
                            items = sectionItems,
                            navBackStackEntry = navBackStackEntry,
                            onItemClick = onItemClick
                        )
                    }
                }

                // ── Admin Panel (only visible to admin) ──
                if (user != null && user.uid == ADMIN_UID) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        color = Color(0xFFD32F2F).copy(alpha = 0.3f)
                    )
                    NavigationDrawerItem(
                        icon = {
                            Icon(
                                Icons.Default.AdminPanelSettings,
                                contentDescription = null,
                                tint = Color(0xFFD32F2F)
                            )
                        },
                        label = {
                            Text(
                                text = "Admin Panel",
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFD32F2F)
                            )
                        },
                        selected = navBackStackEntry?.destination?.route == Routes.ADMIN,
                        onClick = { onItemClick(Routes.ADMIN) },
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            // ── Footer ──
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "HifzPath \u2764\uFE0F ${stringResource(R.string.drawer_footer)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        letterSpacing = 0.3.sp
                    )
                )
            }
        }
    }
}

/**
 * User info strip below the header — shows name + stats or sign-in prompt.
 */
@Composable
private fun DrawerUserInfo(
    user: User?,
    stats: UserFirebaseStats?,
    onSignInClick: () -> Unit
) {
    val isSignedIn = user != null && !user.isAnonymous

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onSignInClick)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Avatar circle
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        brush = Brush.linearGradient(
                            listOf(
                                Primary.copy(alpha = if (isSignedIn) 0.25f else 0.15f),
                                Accent.copy(alpha = if (isSignedIn) 0.25f else 0.15f)
                            )
                        )
                    )
                    .border(1.5.dp, Primary.copy(alpha = if (isSignedIn) 0.7f else 0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (isSignedIn && !user!!.displayName.isNullOrBlank()) {
                    Text(
                        text = user.displayName!!.first().uppercase(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = Primary
                        )
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = Primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            if (isSignedIn) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user!!.displayName ?: (user.email ?: ""),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (stats != null) {
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (stats.currentStreak > 0) {
                                Text(
                                    text = "\uD83D\uDD25 ${stringResource(R.string.drawer_streak, stats.currentStreak)}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                            Text(
                                text = "\u2B50 ${stringResource(R.string.drawer_points, stats.totalPoints)}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.drawer_sign_in),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = Primary,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        }
    }
}

/**
 * A labeled section with grouped drawer items.
 */
@Composable
private fun DrawerSectionGroup(
    section: DrawerSection,
    items: List<DrawerMenuItem>,
    navBackStackEntry: NavBackStackEntry?,
    onItemClick: (String) -> Unit
) {
    // Section header with line
    Row(
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(section.labelRes),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                letterSpacing = 0.8.sp
            )
        )
        Spacer(Modifier.width(8.dp))
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        )
    }

    // Items
    items.forEach { item ->
        val isSelected = navBackStackEntry?.destination?.hierarchy?.any {
            it.route == item.route
        } == true
        val label = stringResource(item.labelRes)

        NavigationDrawerItem(
            icon = {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            if (isSelected) section.tintColor.copy(alpha = 0.12f)
                            else section.tintColor.copy(alpha = 0.06f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        item.icon,
                        contentDescription = label,
                        modifier = Modifier.size(20.dp),
                        tint = if (isSelected) section.tintColor
                               else section.tintColor.copy(alpha = 0.7f)
                    )
                }
            },
            label = {
                Text(
                    text = label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = 14.sp
                    )
                )
            },
            selected = isSelected,
            onClick = { onItemClick(item.route) },
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
            colors = NavigationDrawerItemDefaults.colors(
                selectedContainerColor = section.tintColor.copy(alpha = 0.08f),
                selectedIconColor = section.tintColor,
                selectedTextColor = section.tintColor,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedTextColor = MaterialTheme.colorScheme.onSurface
            ),
            shape = RoundedCornerShape(12.dp)
        )
    }
}

@Composable
private fun PlaceholderScreen(name: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(text = stringResource(R.string.coming_soon, name))
    }
}
