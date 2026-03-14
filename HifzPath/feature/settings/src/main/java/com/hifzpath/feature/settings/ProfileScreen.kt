package com.hifzpath.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.hifzpath.core.ui.components.HifzPathTopAppBar
import com.hifzpath.core.ui.components.HifzPathTopBar
import com.hifzpath.core.ui.components.PageBackground
import com.hifzpath.core.ui.components.formatPoints
import com.hifzpath.core.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    PageBackground {
        Scaffold(
            topBar = {
                val topBarState by viewModel.topBarStateProvider.state.collectAsStateWithLifecycle()
                HifzPathTopBar(
                    topBarState = topBarState,
                    title = stringResource(R.string.profile_title),
                    subtitle = uiState.email.ifEmpty { null },
                    onBackClick = onBack,
                    onProfileClick = {}
                )
            },
            containerColor = Color.Transparent
        ) { padding ->
            if (uiState.isLoading && uiState.totalPoints == 0) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (!uiState.isSignedIn || uiState.isAnonymous) {
                SignedOutContent(
                    uiState = uiState,
                    onSignIn = { context -> viewModel.signInWithGoogle(context) },
                    modifier = Modifier.padding(padding)
                )
            } else {
                SignedInContent(
                    uiState = uiState,
                    viewModel = viewModel,
                    modifier = Modifier.padding(padding)
                )
            }
        }

        // Edit Profile Dialog
        if (uiState.showEditDialog) {
            EditLeaderboardProfileDialog(
                displayName = uiState.editDisplayName,
                countryCode = uiState.editCountryCode,
                isSaving = uiState.isSavingProfile,
                onDisplayNameChange = viewModel::onEditDisplayNameChange,
                onCountryCodeChange = viewModel::onEditCountryCodeChange,
                onSave = viewModel::saveProfile,
                onDismiss = viewModel::dismissEditProfile
            )
        }
    }
}

// ═══════════════════════════════════════════════
// Signed-Out Content — benefits + prominent sign-in
// ═══════════════════════════════════════════════

@Composable
private fun SignedOutContent(
    uiState: ProfileUiState,
    onSignIn: (android.content.Context) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(8.dp))

        // Hero icon
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(
                    brush = Brush.linearGradient(listOf(Primary, Accent)),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = null,
                tint = OnPrimary,
                modifier = Modifier.size(44.dp)
            )
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.sign_in_hero_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.sign_in_hero_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        Spacer(Modifier.height(20.dp))

        // ── Prominent Sign-In Button ──
        Button(
            onClick = { onSignIn(context) },
            enabled = !uiState.isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Primary)
        ) {
            if (uiState.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = OnPrimary
                )
                Spacer(Modifier.width(10.dp))
            }
            Icon(
                imageVector = Icons.Default.AccountCircle,
                contentDescription = null,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.connect_with_google),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        uiState.errorMessage?.let { msg ->
            Spacer(Modifier.height(8.dp))
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(Modifier.height(28.dp))

        // ── Benefits Section ──
        Text(
            text = stringResource(R.string.sign_in_benefits_header),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp)
        )

        BenefitCard(
            icon = Icons.Default.Sync,
            title = stringResource(R.string.benefit_sync_title),
            description = stringResource(R.string.benefit_sync_desc),
            accentColor = Primary
        )
        Spacer(Modifier.height(10.dp))
        BenefitCard(
            icon = Icons.Default.EmojiEvents,
            title = stringResource(R.string.benefit_leaderboard_title),
            description = stringResource(R.string.benefit_leaderboard_desc),
            accentColor = GoldFirst
        )
        Spacer(Modifier.height(10.dp))
        BenefitCard(
            icon = Icons.Default.CloudDone,
            title = stringResource(R.string.benefit_backup_title),
            description = stringResource(R.string.benefit_backup_desc),
            accentColor = Accent
        )
        Spacer(Modifier.height(10.dp))
        BenefitCard(
            icon = Icons.Default.BarChart,
            title = stringResource(R.string.benefit_stats_title),
            description = stringResource(R.string.benefit_stats_desc),
            accentColor = PrimaryDark
        )
        Spacer(Modifier.height(10.dp))
        BenefitCard(
            icon = Icons.Default.LocalFireDepartment,
            title = stringResource(R.string.benefit_streaks_title),
            description = stringResource(R.string.benefit_streaks_desc),
            accentColor = Color(0xFFE57C23)
        )

        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun BenefitCard(
    icon: ImageVector,
    title: String,
    description: String,
    accentColor: Color
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ═══════════════════════════════════════════════
// Signed-In Content — existing profile view
// ═══════════════════════════════════════════════

@Composable
private fun SignedInContent(
    uiState: ProfileUiState,
    viewModel: ProfileViewModel,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ProfileHeader(uiState)

        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = { viewModel.openEditProfile() },
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(
                Icons.Default.Edit,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text("Edit Leaderboard Profile")
        }

        Spacer(Modifier.height(20.dp))

        LevelCard(uiState)

        Spacer(Modifier.height(20.dp))

        Text(
            text = stringResource(R.string.stats),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        )

        StatsGrid(uiState)

        Spacer(Modifier.height(20.dp))

        if (uiState.joinDate > 0L) {
            val dateFormat = java.text.SimpleDateFormat("MMM yyyy", java.util.Locale.getDefault())
            val dateStr = dateFormat.format(java.util.Date(uiState.joinDate))
            Text(
                text = stringResource(R.string.member_since, dateStr),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
        }

        OutlinedButton(
            onClick = { viewModel.signOut() },
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error
            ),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(stringResource(R.string.sign_out))
        }

        uiState.errorMessage?.let { msg ->
            Spacer(Modifier.height(8.dp))
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ProfileHeader(uiState: ProfileUiState) {
    // Avatar
    Box(
        modifier = Modifier
            .size(96.dp)
            .clip(CircleShape)
            .background(
                brush = Brush.linearGradient(listOf(Primary, Accent)),
                shape = CircleShape
            )
            .border(3.dp, MaterialTheme.colorScheme.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (!uiState.photoUrl.isNullOrEmpty()) {
            AsyncImage(
                model = uiState.photoUrl,
                contentDescription = "Profile photo",
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
                contentScale = ContentScale.Crop
            )
        } else {
            val initial = uiState.displayName.firstOrNull()?.uppercase()
                ?: if (uiState.isAnonymous) "G" else "?"
            Text(
                text = initial,
                style = MaterialTheme.typography.headlineLarge,
                color = OnPrimary,
                fontWeight = FontWeight.Bold
            )
        }
    }

    Spacer(Modifier.height(12.dp))

    // Name
    Text(
        text = if (uiState.displayName.isNotEmpty()) uiState.displayName
               else if (uiState.isAnonymous) "Guest"
               else "HifzPath User",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold
    )

    // Email
    if (uiState.email.isNotEmpty()) {
        Text(
            text = uiState.email,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LevelCard(uiState: ProfileUiState) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Points
            Text(
                text = formatPoints(uiState.totalPoints.toLong()),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = stringResource(R.string.total_points),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
            )

            Spacer(Modifier.height(16.dp))

            // Level + progress
            Text(
                text = stringResource(R.string.level, uiState.level),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )

            Spacer(Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { uiState.levelProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = Primary,
                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f)
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = stringResource(R.string.progress_to_next, uiState.levelProgressPercent),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
private fun StatsGrid(uiState: ProfileUiState) {
    val sessionMinutes = (uiState.totalSessionTimeMs / 60_000).toInt()
    val sessionDisplay = if (sessionMinutes >= 60) {
        "${sessionMinutes / 60}h ${sessionMinutes % 60}m"
    } else {
        "${sessionMinutes}m"
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatCard(
                icon = Icons.Default.CheckCircle,
                value = uiState.totalAyahsCompleted.toString(),
                label = stringResource(R.string.ayahs_completed),
                modifier = Modifier.weight(1f)
            )
            StatCard(
                icon = Icons.Default.TextFields,
                value = uiState.totalWordsRecited.toString(),
                label = stringResource(R.string.words_recited),
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatCard(
                icon = Icons.Default.LocalFireDepartment,
                value = stringResource(R.string.days, uiState.currentStreak),
                label = stringResource(R.string.current_streak),
                modifier = Modifier.weight(1f)
            )
            StatCard(
                icon = Icons.Default.EmojiEvents,
                value = stringResource(R.string.days, uiState.longestStreak),
                label = stringResource(R.string.longest_streak),
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatCard(
                icon = Icons.Default.Timer,
                value = sessionDisplay,
                label = stringResource(R.string.session_time),
                modifier = Modifier.weight(1f)
            )
            StatCard(
                icon = Icons.Default.Star,
                value = stringResource(R.string.level, uiState.level),
                label = stringResource(R.string.rank),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StatCard(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ═══════════════════════════════════════════════
// Edit Leaderboard Profile Dialog
// ═══════════════════════════════════════════════

@Composable
private fun EditLeaderboardProfileDialog(
    displayName: String,
    countryCode: String,
    isSaving: Boolean,
    onDisplayNameChange: (String) -> Unit,
    onCountryCodeChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Edit Leaderboard Profile",
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Customize how you appear on the leaderboard.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = onDisplayNameChange,
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = countryCode,
                    onValueChange = onCountryCodeChange,
                    label = { Text("Country Code (e.g. US, SA, EG)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onSave,
                enabled = displayName.isNotBlank() && !isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = OnPrimary
                    )
                } else {
                    Text("Save")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
